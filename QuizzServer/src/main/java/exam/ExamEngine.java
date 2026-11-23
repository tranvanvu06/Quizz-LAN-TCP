package exam;

import static exam.ExamStore.*;
import static quizz.protocol.Protocol.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.security.*;
import java.math.BigDecimal;
import java.util.concurrent.*;
import javax.sql.DataSource;
import model.HostExam;
import quizz.protocol.Protocol;

/** Application-owned authority. A DB runtime lock prevents simultaneous server processes using one catalog.
 * In this first implementation mutations are serialized in-process; DB row locks also cover deadline/save/finalize.
 * No network method accepts administrator commands, grade, duration or answer keys from a Client.
 */
public final class ExamEngine implements AutoCloseable {
    public interface Transport {void event(ObjectNode data);void close();}
    public static final class Peer {
        public final String connectionId=UUID.randomUUID().toString(),ip;
        public final int hostId;public final Transport transport;
        private String token;private long attemptId,seen;private int uid,failures;
        public Peer(int hostId,String ip,Transport transport){this.hostId=hostId;this.ip=ip;this.transport=transport;}
        @Override public String toString(){return "Peer[connection="+connectionId+", credentials redacted]";}
    }
    private final ExamStore store;private final Clock clock;private final long timeoutMillis;
    private final Map<String,Peer> peers=new HashMap<>();private final SecureRandom random=new SecureRandom();
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"quizz-deadlines");t.setDaemon(true);return t;});
    private Connection runtimeLock;private String lockName;private boolean closed;
    public ExamEngine(DataSource source){this(source,Clock.systemUTC(),Duration.ofSeconds(Math.max(10,Math.min(300,Integer.getInteger("quizz.heartbeat.timeoutSeconds",20)))));}
    public ExamEngine(DataSource source,Clock clock,Duration timeout) {
        this.store=new ExamStore(source);this.clock=clock;this.timeoutMillis=timeout.toMillis();store.requireMigration();
        try {
            runtimeLock=source.getConnection();lockName="quizz.v2."+runtimeLock.getCatalog();
            try(var p=runtimeLock.prepareStatement("SELECT GET_LOCK(?,0)")){p.setString(1,lockName);try(var r=p.executeQuery()){if(!r.next() || r.getInt(1)!=1)throw new Fault("SERVER_ALREADY_RUNNING");}}
            store.tx(c->{long now=now();
                for(var row:rows(c,"SELECT c.*,a.HostExamID,a.UID FROM ExamConnections c JOIN ExamAttempts a ON a.AttemptID=c.AttemptID WHERE c.DisconnectedAt IS NULL"))
                    audit(c,row.path("HostExamID").asInt(),row.path("AttemptID").asLong(),row.path("UID").asInt(),row.path("ConnectionID").asText(),"SERVER","DISCONNECT",null,null,now,"SERVER_RESTART; nguyên nhân trước đó không xác định");
                update(c,"UPDATE ExamConnections SET DisconnectedAt=?,DisconnectReason='SERVER_RESTART' WHERE DisconnectedAt IS NULL",now);
                update(c,"UPDATE ExamAttempts SET ActiveConnectionID=NULL WHERE ActiveConnectionID IS NOT NULL");return null;});
            tick();timer.scheduleWithFixedDelay(()->{try{tick();}catch(Exception failure){System.err.println("Exam scheduler: database/runtime unavailable.");}},1,1,TimeUnit.SECONDS);
        }catch(Exception failure){try{if(runtimeLock!=null)runtimeLock.close();}catch(Exception ignored){}timer.shutdownNow();if(failure instanceof Fault f)throw f;throw new Fault("DB_UNAVAILABLE");}
    }
    public long now(){return clock.millis();}
    public long timeoutMillis(){return timeoutMillis;}
    public ExamStore store(){return store;}
    public synchronized int createSession(WorkspaceAuthority.Admin admin,HostExam host,int port) {
        var snapshot=Snapshot.create(host.getExamQuestions(),host.isShuffle());
        return store.tx(c->{
            var exam=one(c,"SELECT s.WorkspaceID,e.SubjectID FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE e.ExamID=? AND e.Archived=0 AND s.Archived=0 FOR SHARE",host.getExamId());
            int workspace=exam.path("WorkspaceID").asInt();WorkspaceAuthority.require(admin,workspace);
            one(c,"SELECT GroupID FROM SGroups WHERE GroupID=? AND WorkspaceID=? AND Archived=0 FOR SHARE",host.getGroupId(),workspace);
            try{data.CatalogArchive.examQuestions(c,exam.path("SubjectID").asInt(),host.getExamQuestions().stream().map(model.Question::getQuestionId).toList());}catch(SQLException archived){throw new Fault("INVALID_EXAM");}
            if(host.getTimeLimit()<1 || host.getTimeLimit()>1440)throw new Fault("BAD_SCHEMA");
            // Keep existing submission/detail UI compatible with exactly the snapshot order delivered to Clients.
            ArrayList<model.Question> legacy=new com.google.gson.Gson().fromJson(new com.google.gson.Gson().toJson(host.getExamQuestions()),new com.google.gson.reflect.TypeToken<ArrayList<model.Question>>(){}.getType());
            var byId=new HashMap<Integer,model.Question>();legacy.forEach(q->byId.put(q.getQuestionId(),q));var sorted=new ArrayList<model.Question>();
            for(JsonNode q:snapshot){var question=byId.get(q.path("questionId").asInt());var byAnswer=new HashMap<Integer,model.Answer>();question.getAnswers().forEach(a->byAnswer.put(a.getAnswerId(),a));var answers=new ArrayList<model.Answer>();for(JsonNode a:q.path("choices"))answers.add(byAnswer.get(a.path("answerId").asInt()));question.setAnswers(answers);sorted.add(question);}
            int id=(int)insert(c,"INSERT INTO HostExams(TimeLimit,MaxScore,isShuffled,ExamQuestions,ExamID,GroupID) VALUES(?,10,?,?,?,?)",host.getTimeLimit(),host.isShuffle(),new com.google.gson.Gson().toJson(sorted),host.getExamId(),host.getGroupId());
            update(c,"INSERT INTO ExamSessions(HostExamID,WorkspaceID,Port,DurationSeconds,State,Snapshot) VALUES(?,?,?,?,'WAITING',?)",id,workspace,port,host.getTimeLimit()*60,snapshot.toString());
            audit(c,id,null,null,null,admin.actor(),"SESSION_OPEN",null,null,now(),"Cổng "+port+"; chưa bắt đầu tính giờ");return id;
        });
    }
    public synchronized ObjectNode sessionInfo(int host) {
        return store.tx(c->{var s=session(c,host);return sessionPublic(s);});
    }
    public List<ObjectNode> listeners(){return store.tx(c->rows(c,"SELECT HostExamID,WorkspaceID,Port FROM ExamSessions WHERE ListenerEnabled=1 ORDER BY HostExamID"));}
    public synchronized ObjectNode startSession(WorkspaceAuthority.Admin admin,int host) {
        ObjectNode result=store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());
            if(s.path("State").asText().equals("RUNNING"))return sessionPublic(s);
            if(!s.path("State").asText().equals("WAITING"))throw new Fault("SESSION_ENDED");
            long now=now(),deadline=now+s.path("DurationSeconds").asLong()*1000;
            update(c,"UPDATE ExamSessions SET State='RUNNING',StartedAt=?,DeadlineAt=? WHERE HostExamID=?",now,deadline,host);
            audit(c,host,null,null,null,admin.actor(),"SESSION_START",null,null,now,"Bắt đầu thời gian chung");return sessionPublic(session(c,host));});
        broadcast(host);return result;
    }
    public ObjectNode handle(Peer peer,Message request) {
        if(!REQUESTS.contains(request.type()))throw new Fault("UNKNOWN_TYPE");
        if(request.type().equals("HELLO")) {
            exact(request.payload());if(request.sessionToken()!=null)throw new Fault("BAD_TOKEN");
            var data=sessionInfo(peer.hostId);data.put("heartbeatSeconds",5).put("timeoutSeconds",timeoutMillis/1000);return data;
        }
        if(request.type().equals("AUTH"))return authenticate(peer,request);
        synchronized(this) {
            if(closed)throw new Fault("SERVER_CLOSED");
            requirePeer(peer,request.sessionToken());
            // Commit an overdue finalization even when the following mutation is rejected.
            store.tx(c->{var s=session(c,peer.hostId);var a=attempt(c,peer.attemptId);
                if(isDue(s,now()) && a.path("State").asText().equals("ACTIVE"))finish(c,s,a,"DEADLINE",now());return null;});
            return store.tx(c->{var s=session(c,peer.hostId);var a=attempt(c,peer.attemptId);
                if(!Objects.equals(a.path("ActiveConnectionID").asText(),peer.connectionId) || a.path("UID").asInt()!=peer.uid || a.path("HostExamID").asInt()!=peer.hostId)throw new Fault("BAD_TOKEN");
                if(a.path("State").asText().equals("SUSPENDED"))throw new Fault("SUSPENDED");
                ObjectNode p=request.payload();long claimed=number(p,"attemptId",1,Long.MAX_VALUE);if(claimed!=peer.attemptId)throw new Fault("NOT_OWNER");
                long now=now();update(c,"UPDATE ExamConnections SET LastSeen=? WHERE ConnectionID=? AND DisconnectedAt IS NULL",now,peer.connectionId);peer.seen=now;
                if(isDue(s,now) && a.path("State").asText().equals("ACTIVE")){finish(c,s,a,"DEADLINE",now);a=attempt(c,peer.attemptId);}
                switch(request.type()) {
                    case "STATE","HEARTBEAT","GOODBYE" -> {exact(p,"attemptId");return view(s,a);}
                    case "SAVE_ANSWER" -> {
                        exact(p,"attemptId","revision","questionId","answerId");
                        long revision=number(p,"revision",1,Long.MAX_VALUE);int question=(int)number(p,"questionId",1,Integer.MAX_VALUE);
                        int answer=p.get("answerId").isNull()?0:(int)number(p,"answerId",1,Integer.MAX_VALUE);
                        String hash=sha(peer.attemptId+":"+revision+":"+question+":"+answer);var receipt=rows(c,"SELECT PayloadHash,AcceptedRevision,AcceptedAt FROM AttemptRequests WHERE AttemptID=? AND RequestID=?",peer.attemptId,request.requestId());
                        if(!receipt.isEmpty()) {
                            if(!receipt.get(0).path("PayloadHash").asText().equals(hash))throw new Fault("REQUEST_ID_REUSED");
                            return object().put("acceptedRevision",receipt.get(0).path("AcceptedRevision").asLong()).put("acceptedAt",receipt.get(0).path("AcceptedAt").asLong()).put("replayed",true).set("state",view(s,a));
                        }
                        requireEditable(s,a,now);if(revision!=a.path("Revision").asLong()+1)throw new Fault("REVISION_CONFLICT");
                        JsonNode snapshot=JSON.readTree(s.path("Snapshot").asText());Snapshot.validateChoice(snapshot,question,answer);
                        ObjectNode answers=(ObjectNode)JSON.readTree(a.path("Answers").asText());if(answer==0)answers.remove(Integer.toString(question));else answers.put(Integer.toString(question),answer);
                        update(c,"UPDATE ExamAttempts SET Answers=?,Revision=? WHERE AttemptID=?",answers.toString(),revision,peer.attemptId);
                        update(c,"INSERT INTO AttemptRequests(AttemptID,RequestID,PayloadHash,AcceptedRevision,AcceptedAt) VALUES(?,?,?,?,?)",peer.attemptId,request.requestId(),hash,revision,now);
                        return object().put("acceptedRevision",revision).put("acceptedAt",now).put("replayed",false).set("state",view(s,attempt(c,peer.attemptId)));
                    }
                    case "SUBMIT" -> {
                        exact(p,"attemptId");
                        if(a.path("State").asText().equals("ACTIVE")){if(s.path("State").asText().equals("WAITING"))throw new Fault("NOT_STARTED");finish(c,s,a,isDue(s,now)?"DEADLINE":"MANUAL",now);}
                        return view(s,attempt(c,peer.attemptId));
                    }
                    case "WINDOW_EVENT" -> {
                        exact(p,"attemptId","eventId","clientAt","observations");String eventId=uuid(p,"eventId");long clientAt=number(p,"clientAt",0,Long.MAX_VALUE);
                        if(!p.path("observations").isArray() || p.path("observations").isEmpty() || p.path("observations").size()>8)throw new Fault("BAD_SCHEMA");
                        Set<String> seen=new HashSet<>();boolean leave=false;
                        for(JsonNode observation:p.path("observations")){if(!observation.isTextual() || !Set.of("FOCUS_LOST","FOCUS_GAINED","MINIMIZED","RESTORED","FULLSCREEN_EXIT","FULLSCREEN_ENTER","CLOSE_REQUEST").contains(observation.asText()) || !seen.add(observation.asText()))throw new Fault("BAD_SCHEMA");
                            if(Set.of("FOCUS_LOST","MINIMIZED","FULLSCREEN_EXIT","CLOSE_REQUEST").contains(observation.asText()))leave=true;}
                        var existing=rows(c,"SELECT ClientAt,Detail FROM ExamAudit WHERE AttemptID=? AND EventKey=?",peer.attemptId,eventId);String detail=p.path("observations").toString();
                        if(existing.isEmpty())audit(c,peer.hostId,peer.attemptId,peer.uid,peer.connectionId,"CLIENT",leave?"WINDOW_LEAVE":"WINDOW_RETURN",eventId,clientAt,now,detail);
                        else if(existing.get(0).path("ClientAt").asLong()!=clientAt || !existing.get(0).path("Detail").asText().equals(detail))throw new Fault("REQUEST_ID_REUSED");
                        return object().put("eventId",eventId).put("received",true);
                    }
                    default -> throw new Fault("UNKNOWN_TYPE");
                }
            });
        }
    }
    private ObjectNode authenticate(Peer peer,Message request) {
        var p=request.payload();exact(p,"hostExamId","studentId","password");
        if(request.sessionToken()!=null || peer.token!=null)throw new Fault("BAD_TOKEN");
        if(number(p,"hostExamId",1,Integer.MAX_VALUE)!=peer.hostId)throw new Fault("HOST_MISMATCH");
        String studentId=text(p,"studentId",10),password=text(p,"password",128);
        var found=store.tx(c->rows(c,"SELECT st.UID,cr.PasswordHash FROM Students st JOIN SGroups g ON g.GroupID=st.GroupID JOIN HostExams h ON h.GroupID=g.GroupID LEFT JOIN StudentCredentials cr ON cr.UID=st.UID WHERE h.HostExamID=? AND st.StudentID=?",peer.hostId,studentId));
        String hash=found.size()==1 && !found.get(0).path("PasswordHash").isNull()?found.get(0).path("PasswordHash").asText():null;
        if(!Passwords.verify(password,hash)){if(++peer.failures>=5)peer.transport.close();throw new Fault("AUTH_FAILED");}
        int uid=found.get(0).path("UID").asInt();
        synchronized(this) {
            if(closed)throw new Fault("SERVER_CLOSED");
            ObjectNode result=store.tx(c->{var s=session(c,peer.hostId);long now=now();
                var attempts=rows(c,"SELECT * FROM ExamAttempts WHERE HostExamID=? AND UID=? FOR UPDATE",peer.hostId,uid);ObjectNode a;
                if(attempts.isEmpty()) {
                    try{data.CatalogArchive.activeExam(c,s.path("ExamID").asInt());data.CatalogArchive.activeGroup(c,s.path("GroupID").asInt());}catch(SQLException archived){throw new Fault("SESSION_ENDED");}
                    if(!Set.of("WAITING","RUNNING").contains(s.path("State").asText()) || isDue(s,now))throw new Fault("SESSION_ENDED");
                    long id=insert(c,"INSERT INTO ExamAttempts(HostExamID,UID,Answers,JoinedAt) VALUES(?,?,'{}',?)",peer.hostId,uid,now);a=attempt(c,id);
                } else a=attempts.get(0);
                if(a.path("State").asText().equals("SUSPENDED"))throw new Fault("SUSPENDED");
                if(!a.path("ActiveConnectionID").isNull())throw new Fault("ALREADY_ONLINE");
                if(isDue(s,now) && a.path("State").asText().equals("ACTIVE")){finish(c,s,a,"DEADLINE",now);a=attempt(c,a.path("AttemptID").asLong());}
                long id=a.path("AttemptID").asLong();
                update(c,"UPDATE ExamAttempts SET ActiveConnectionID=? WHERE AttemptID=?",peer.connectionId,id);
                update(c,"INSERT INTO ExamConnections(ConnectionID,AttemptID,SourceIP,ConnectedAt,LastSeen) VALUES(?,?,?,?,?)",peer.connectionId,id,peer.ip,now,now);
                audit(c,peer.hostId,id,uid,peer.connectionId,"CLIENT",attempts.isEmpty()?"CONNECT":"RECONNECT",null,null,now,"Xác thực thành công");
                return view(s,a).put("connectionId",peer.connectionId);
            });
            peer.uid=uid;peer.attemptId=result.path("attemptId").asLong();peer.seen=now();
            byte[] bytes=new byte[32];random.nextBytes(bytes);peer.token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);peers.put(peer.connectionId,peer);
            result.put("sessionToken",peer.token);return result;
        }
    }
    private void requirePeer(Peer peer,String token) {
        if(peer.token==null || token==null || peers.get(peer.connectionId)!=peer
                || !MessageDigest.isEqual(peer.token.getBytes(java.nio.charset.StandardCharsets.US_ASCII),token.getBytes(java.nio.charset.StandardCharsets.US_ASCII)))throw new Fault("BAD_TOKEN");
    }
    private static ObjectNode session(Connection c,int host)throws SQLException{return one(c,"SELECT s.*,h.GroupID,h.ExamID,e.Name AS ExamName,g.GroupName FROM ExamSessions s JOIN HostExams h ON h.HostExamID=s.HostExamID JOIN Exams e ON e.ExamID=h.ExamID JOIN SGroups g ON g.GroupID=h.GroupID WHERE s.HostExamID=? FOR UPDATE",host);}
    private static ObjectNode attempt(Connection c,long id)throws SQLException{return one(c,"SELECT * FROM ExamAttempts WHERE AttemptID=? FOR UPDATE",id);}
    private ObjectNode sessionPublic(ObjectNode s) {
        ObjectNode result=object().put("hostExamId",s.path("HostExamID").asInt()).put("sessionState",s.path("State").asText())
            .put("examName",s.path("ExamName").asText()).put("groupName",s.path("GroupName").asText()).put("port",s.path("Port").asInt()).put("serverNow",now());
        result.set("startedAt",s.get("StartedAt"));result.set("deadlineAt",s.get("DeadlineAt"));return result;
    }
    private ObjectNode view(ObjectNode s,ObjectNode a)throws Exception {
        ObjectNode result=sessionPublic(s);result.put("attemptId",a.path("AttemptID").asLong()).put("attemptState",a.path("State").asText()).put("revision",a.path("Revision").asLong());
        result.set("answers",JSON.readTree(a.path("Answers").asText()));result.set("score",a.get("Score"));result.set("finalReason",a.get("FinalReason"));result.set("finalizedAt",a.get("FinalizedAt"));
        result.set("questions",s.path("State").asText().equals("WAITING")?JSON.createArrayNode():Snapshot.publicView(JSON.readTree(s.path("Snapshot").asText())));return result;
    }
    private static boolean isDue(ObjectNode s,long now){return !s.path("DeadlineAt").isNull() && s.path("DeadlineAt").asLong()<=now;}
    private static void requireEditable(ObjectNode s,ObjectNode a,long now){if(!a.path("State").asText().equals("ACTIVE"))throw new Fault("ATTEMPT_FINAL");if(s.path("State").asText().equals("WAITING"))throw new Fault("NOT_STARTED");if(!s.path("State").asText().equals("RUNNING") || isDue(s,now))throw new Fault("DEADLINE_PASSED");}
    private void finish(Connection c,ObjectNode s,ObjectNode a,String reason,long now)throws Exception {
        if(!a.path("State").asText().equals("ACTIVE"))return;
        JsonNode snapshot=JSON.readTree(s.path("Snapshot").asText()),answers=JSON.readTree(a.path("Answers").asText());BigDecimal score=Snapshot.score(snapshot,answers);
        long effective=Math.min(now,s.path("DeadlineAt").asLong(now));long began=Math.max(a.path("JoinedAt").asLong(),s.path("StartedAt").asLong(a.path("JoinedAt").asLong()));int minutes=(int)Math.max(0,(effective-began)/60000);
        long submission=insert(c,"INSERT INTO Submissions(HostExamID,UID,TimeTaken,Score,AnswerSelecteds) VALUES(?,?,?,?,?)",s.path("HostExamID").asInt(),a.path("UID").asInt(),minutes,score,Snapshot.legacyAnswers(snapshot,answers).toString());
        update(c,"UPDATE ExamAttempts SET State=?,Score=?,FinalReason=?,FinalizedAt=?,SubmissionID=? WHERE AttemptID=?",reason.equals("DEADLINE")?"EXPIRED":"SUBMITTED",score,reason,now,submission,a.path("AttemptID").asLong());
        audit(c,s.path("HostExamID").asInt(),a.path("AttemptID").asLong(),a.path("UID").asInt(),null,"SERVER","FINALIZE",null,null,now,reason);
    }
    public synchronized void tick() {
        if(closed)return;
        // Loss of the runtime lease is fatal: never keep accepting mutations as a second authority.
        try{if(runtimeLock==null || !runtimeLock.isValid(2))throw new SQLException();}catch(Exception failure){for(Peer p:List.copyOf(peers.values()))p.transport.close();throw new Fault("DB_UNAVAILABLE");}
        List<Integer> changed=store.tx(c->{List<Integer> ids=new ArrayList<>();for(var candidate:rows(c,"SELECT HostExamID FROM ExamSessions WHERE State='RUNNING' AND DeadlineAt<=?",now())) {
            int id=candidate.path("HostExamID").asInt();var s=session(c,id);long now=now();if(!isDue(s,now))continue;
            for(var a:rows(c,"SELECT * FROM ExamAttempts WHERE HostExamID=? AND State='ACTIVE' FOR UPDATE",id))finish(c,s,a,"DEADLINE",now);
            update(c,"UPDATE ExamSessions SET State='FINISHED' WHERE HostExamID=?",id);audit(c,id,null,null,null,"SERVER","SESSION_DEADLINE",null,null,now,"Đã chốt các lượt đang làm; lượt đình chỉ được giữ nguyên");ids.add(id);
        }return ids;});
        for(int id:changed)broadcast(id);
        for(Peer p:List.copyOf(peers.values()))if(now()-p.seen>=timeoutMillis){disconnect(p,"HEARTBEAT_TIMEOUT");p.transport.close();}
    }
    public synchronized void disconnect(Peer peer,String reason) {
        if(peer.token==null || peers.remove(peer.connectionId)!=peer)return;
        peer.token=null;
        store.tx(c->{var s=session(c,peer.hostId);var a=attempt(c,peer.attemptId);long now=now();
            update(c,"UPDATE ExamAttempts SET ActiveConnectionID=NULL WHERE AttemptID=? AND ActiveConnectionID=?",peer.attemptId,peer.connectionId);
            update(c,"UPDATE ExamConnections SET DisconnectedAt=?,DisconnectReason=? WHERE ConnectionID=? AND DisconnectedAt IS NULL",now,reason,peer.connectionId);
            audit(c,peer.hostId,peer.attemptId,peer.uid,peer.connectionId,"SERVER","DISCONNECT",null,null,now,reason+"; không kết luận cố tình thoát");return null;});
    }
    public synchronized void suspend(WorkspaceAuthority.Admin admin,int host,long id,String reason) {
        if(reason==null || reason.isBlank() || reason.length()>500)throw new Fault("REASON_REQUIRED");
        tick(); // Deadline finalization takes priority over a late suspension.
        store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());var a=attempt(c,id);if(a.path("HostExamID").asInt()!=host)throw new Fault("NOT_OWNER");
            if(!a.path("State").asText().equals("ACTIVE"))throw new Fault("ATTEMPT_FINAL");
            update(c,"UPDATE ExamAttempts SET State='SUSPENDED',SuspensionReason=? WHERE AttemptID=?",reason,id);
            audit(c,host,id,a.path("UID").asInt(),null,admin.actor(),"SUSPEND",null,null,now(),reason);return null;});
        for(Peer p:List.copyOf(peers.values()))if(p.attemptId==id){p.transport.event(object().put("event","SUSPENDED").put("reason",reason));disconnect(p,"SUSPENDED");CompletableFuture.delayedExecutor(500,TimeUnit.MILLISECONDS).execute(p.transport::close);}
    }
    public synchronized void allowResume(WorkspaceAuthority.Admin admin,int host,long id,String reason) {
        if(reason==null || reason.isBlank() || reason.length()>500)throw new Fault("REASON_REQUIRED");
        store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());var a=attempt(c,id);
            if(a.path("HostExamID").asInt()!=host)throw new Fault("NOT_OWNER");
            if(isDue(s,now()) || !Set.of("WAITING","RUNNING").contains(s.path("State").asText()))throw new Fault("DEADLINE_PASSED");
            if(!a.path("State").asText().equals("SUSPENDED"))throw new Fault("BAD_STATE");
            update(c,"UPDATE ExamAttempts SET State='ACTIVE',SuspensionReason=NULL WHERE AttemptID=?",id);
            audit(c,host,id,a.path("UID").asInt(),null,admin.actor(),"ALLOW_RESUME",null,null,now(),reason);return null;});
    }
    public synchronized void closeSession(WorkspaceAuthority.Admin admin,int host) {
        store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());
            if(s.path("State").asText().equals("CLOSED"))return null;long now=now();
            for(var a:rows(c,"SELECT * FROM ExamAttempts WHERE HostExamID=? AND State='ACTIVE' FOR UPDATE",host))finish(c,s,a,isDue(s,now)?"DEADLINE":"SESSION_CLOSED",now);
            update(c,"UPDATE ExamSessions SET State='CLOSED' WHERE HostExamID=?",host);audit(c,host,null,null,null,admin.actor(),"SESSION_CLOSE",null,null,now,"Chốt lượt đang làm bằng đáp án đã lưu");return null;});broadcast(host);
    }
    public synchronized void disableListener(WorkspaceAuthority.Admin admin,int host){store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());if(Set.of("WAITING","RUNNING").contains(s.path("State").asText()))throw new Fault("BAD_STATE");update(c,"UPDATE ExamSessions SET ListenerEnabled=0 WHERE HostExamID=?",host);return null;});}
    private void broadcast(int host) {for(Peer p:List.copyOf(peers.values()))if(p.hostId==host){try{ObjectNode state=store.tx(c->view(session(c,host),attempt(c,p.attemptId)));p.transport.event(object().put("event","STATE").set("state",state));}catch(Exception failure){p.transport.close();}}}
    public List<ObjectNode> monitor(WorkspaceAuthority.Admin admin,int host) {
        return store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());
            var result=rows(c,"SELECT a.AttemptID,a.State,a.Answers,a.Score,a.Revision,st.StudentID,CONCAT(st.FirstName,' ',st.LastName) AS FullName,c.ConnectionID,c.SourceIP,c.ConnectedAt,c.LastSeen,c.DisconnectedAt,(SELECT COUNT(*) FROM ExamAudit e WHERE e.AttemptID=a.AttemptID AND e.EventType='WINDOW_LEAVE') AS LeaveCount FROM ExamAttempts a JOIN Students st ON st.UID=a.UID LEFT JOIN ExamConnections c ON c.ConnectionID=(SELECT c2.ConnectionID FROM ExamConnections c2 WHERE c2.AttemptID=a.AttemptID ORDER BY c2.ConnectionSeq DESC LIMIT 1) WHERE a.HostExamID=? ORDER BY a.AttemptID",host);
            for(var row:result){row.put("SessionState",s.path("State").asText());row.put("DeadlinePassed",isDue(s,now()));row.put("SavedCount",JSON.readTree(row.path("Answers").asText()).size());row.put("Online",!row.path("ConnectionID").isNull() && row.path("DisconnectedAt").isNull());row.put("RemainingSeconds",s.path("DeadlineAt").isNull()?0:Math.max(0,(s.path("DeadlineAt").asLong()-now()+999)/1000));row.remove("Answers");}return result;});
    }
    public List<ObjectNode> auditLog(WorkspaceAuthority.Admin admin,int host){return store.tx(c->{var s=session(c,host);WorkspaceAuthority.require(admin,s.path("WorkspaceID").asInt());return rows(c,"SELECT AuditID,AttemptID,UID,ConnectionID,Actor,EventType,ClientAt,ReceivedAt,Detail FROM ExamAudit WHERE HostExamID=? ORDER BY AuditID DESC LIMIT 300",host);});}
    private static void audit(Connection c,int host,Long attempt,Integer uid,String connection,String actor,String type,String key,Long client,long received,String detail)throws SQLException {
        update(c,"INSERT INTO ExamAudit(HostExamID,AttemptID,UID,ConnectionID,Actor,EventType,EventKey,ClientAt,ReceivedAt,Detail) VALUES(?,?,?,?,?,?,?,?,?,?)",host,attempt,uid,connection,actor,type,key,client,received,detail);
    }
    private static String sha(String value)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
    public synchronized void close() {
        if(closed)return;timer.shutdownNow();
        for(Peer p:List.copyOf(peers.values())){try{disconnect(p,"SERVER_SHUTDOWN");}catch(Exception ignored){}p.transport.close();}
        closed=true;try{if(runtimeLock!=null)runtimeLock.close();}catch(Exception ignored){}
    }
}

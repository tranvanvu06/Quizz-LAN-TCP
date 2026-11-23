package integration;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static quizz.protocol.Protocol.*;
import exam.*;import quizz.protocol.*;import com.fasterxml.jackson.databind.node.*;
import java.time.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;

@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
class EngineIntegrationTest {
 static final class TestClock extends Clock {
  final AtomicLong time=new AtomicLong(System.currentTimeMillis());public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}public Instant instant(){return Instant.ofEpochMilli(time.get());}public long millis(){return time.get();}
 }
 static final class Transport implements ExamEngine.Transport {
  List<ObjectNode> events=new CopyOnWriteArrayList<>();boolean closed;
  public void event(ObjectNode event){events.add(event);}public void close(){closed=true;}
 }
 record Login(ExamEngine.Peer peer,String token,long attempt){}
 Phase2Fixture fixture;TestClock clock;ExamEngine engine;int host;
 @BeforeEach void prepare()throws Exception {fixture=Phase2Fixture.create();clock=new TestClock();engine=new ExamEngine(utils.SQLUtils.getDataSource(),clock,Duration.ofSeconds(20));host=fixture.session(engine,2000);}
 @AfterEach void cleanup(){if(engine!=null){engine.store().tx(c->{ExamStore.update(c,"UPDATE ExamSessions SET ListenerEnabled=0 WHERE WorkspaceID=?",fixture.workspace.getWorkspaceId());return null;});engine.close();}}
 Login login(int id,String ip){var peer=new ExamEngine.Peer(id,ip,new Transport());var auth=engine.handle(peer,request("AUTH",UUID.randomUUID().toString(),null,fixture.auth(id)));return new Login(peer,auth.path("sessionToken").asText(),auth.path("attemptId").asLong());}
 ObjectNode call(Login login,String type,ObjectNode payload){return engine.handle(login.peer,request(type,UUID.randomUUID().toString(),login.token,payload));}
 ObjectNode identity(Login l){return object().put("attemptId",l.attempt);}
 ObjectNode choice(Login l,long revision,int q,Integer answer){var p=identity(l).put("revision",revision).put("questionId",q);if(answer==null)p.putNull("answerId");else p.put("answerId",answer);return p;}
 void fault(String code,Runnable action){assertEquals(code,assertThrows(Protocol.Fault.class,action::run).code);}
 long count(String table,String where,Object...args){return engine.store().tx(c->ExamStore.one(c,"SELECT COUNT(*) AS n FROM "+table+" WHERE "+where,args).path("n").asLong());}
 @Test void authenticationOwnershipSingleConnectionAndAdminBoundaries()throws Exception {
  var peer=new ExamEngine.Peer(host,"127.0.0.1",new Transport());
  fault("AUTH_FAILED",()->engine.handle(peer,request("AUTH",UUID.randomUUID().toString(),null,fixture.auth(host).put("password",UUID.randomUUID().toString()))));
  fault("AUTH_FAILED",()->engine.handle(peer,request("AUTH",UUID.randomUUID().toString(),null,fixture.auth(host).put("studentId",fixture.other.getStudentId()))));
  Login first=login(host,"127.0.0.1");fault("ALREADY_ONLINE",()->login(host,"192.168.1.88"));
  fault("BAD_TOKEN",()->engine.handle(first.peer,request("STATE",UUID.randomUUID().toString(),Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]),identity(first))));
  fault("NOT_OWNER",()->call(first,"STATE",object().put("attemptId",first.attempt+999)));
  fault("UNKNOWN_TYPE",()->call(first,"ADMIN_KICK",identity(first)));
  var other=Phase2Fixture.create();fault("FORBIDDEN",()->engine.suspend(other.admin,host,first.attempt,"Sai workspace"));
  engine.disconnect(first.peer,"SOCKET_CLOSED");var executor=Executors.newFixedThreadPool(2);
  try {
   CountDownLatch go=new CountDownLatch(1);List<Future<String>> outcomes=new ArrayList<>();
   for(int i=0;i<2;i++)outcomes.add(executor.submit(()->{go.await();try{login(host,"127.0.0.1");return "OK";}catch(Protocol.Fault e){return e.code;}}));go.countDown();
   var result=List.of(outcomes.get(0).get(),outcomes.get(1).get());assertEquals(1,result.stream().filter("OK"::equals).count());assertEquals(1,result.stream().filter("ALREADY_ONLINE"::equals).count());assertTrue(engine.monitor(fixture.admin,host).get(0).path("Online").asBoolean());
  }finally{executor.shutdownNow();}
 }
 @Test void savesAreRevisionedIdempotentAndGradingUsesImmutablePrivateSnapshot()throws Exception {
  Login l=login(host,"127.0.0.1");assertTrue(call(l,"STATE",identity(l)).path("questions").isEmpty());
  int q=fixture.questions.get(0).getQuestionId();fault("NOT_STARTED",()->call(l,"SAVE_ANSWER",choice(l,1,q,11)));
  engine.startSession(fixture.admin,host);var initial=call(l,"STATE",identity(l));String dto=initial.toString();assertFalse(dto.contains("isCorrect"));assertFalse(dto.contains("correctAnswerId"));assertEquals(4,initial.path("questions").get(0).path("choices").size());
  var p=choice(l,1,q,11);String id=UUID.randomUUID().toString();var accepted=engine.handle(l.peer,request("SAVE_ANSWER",id,l.token,p));assertEquals(1,accepted.path("acceptedRevision").asLong());
  assertTrue(engine.handle(l.peer,request("SAVE_ANSWER",id,l.token,p.deepCopy())).path("replayed").asBoolean());
  fault("REQUEST_ID_REUSED",()->engine.handle(l.peer,request("SAVE_ANSWER",id,l.token,choice(l,1,q,22))));
  fault("REVISION_CONFLICT",()->call(l,"SAVE_ANSWER",choice(l,1,q,22)));fault("INVALID_CHOICE",()->call(l,"SAVE_ANSWER",choice(l,2,q,12345)));
  fault("BAD_SCHEMA",()->call(l,"SAVE_ANSWER",choice(l,2,q,22).put("score",10)));
  call(l,"SAVE_ANSWER",choice(l,2,q,22));call(l,"SAVE_ANSWER",choice(l,3,q,null));assertFalse(call(l,"STATE",identity(l)).path("answers").has(Integer.toString(q)));call(l,"SAVE_ANSWER",choice(l,4,q,11));
  fixture.questions.get(0).setContent("Ngân hàng đã sửa");fixture.questions.get(0).getAnswers().forEach(a->a.setCorrect(a.getAnswerId()==44));assertTrue(new data.QuestionDAO().update(fixture.questions.get(0)));
  var snapshot=call(l,"STATE",identity(l));assertFalse(snapshot.path("questions").get(0).path("content").asText().contains("đã sửa"));
  fault("BAD_SCHEMA",()->call(l,"SUBMIT",identity(l).put("score",10).put("timeTaken",0)));
  ObjectNode finalized=call(l,"SUBMIT",identity(l));assertEquals("3.33",finalized.path("score").asText());assertEquals("MANUAL",finalized.path("finalReason").asText());
  assertEquals(finalized.path("finalizedAt"),call(l,"SUBMIT",identity(l)).path("finalizedAt"));assertEquals(1,count("Submissions","HostExamID=?",host));
  assertEquals("SUBMITTED",engine.handle(l.peer,request("SAVE_ANSWER",id,l.token,p)).path("state").path("attemptState").asText());
  fault("ATTEMPT_FINAL",()->call(l,"SAVE_ANSWER",choice(l,5,q,44)));
  assertEquals(3,new data.SubmissionDAO().getByHostExamID(host).get(0).getAnswerSelectedMap().size());
 }
 @Test void lostAckDisconnectAndRestartRestoreSameAttemptDeadlineAndAcceptedAnswer()throws Exception {
  engine.startSession(fixture.admin,host);Login first=login(host,"127.0.0.1");long deadline=call(first,"STATE",identity(first)).path("deadlineAt").asLong();
  var p=choice(first,1,fixture.questions.get(0).getQuestionId(),11);String id=UUID.randomUUID().toString();engine.handle(first.peer,request("SAVE_ANSWER",id,first.token,p)); // intentionally discard ACK
  engine.disconnect(first.peer,"SOCKET_CLOSED");clock.time.addAndGet(5000);Login next=login(host,"192.168.1.99");assertEquals(first.attempt,next.attempt);
  var restored=call(next,"STATE",identity(next));assertEquals(deadline,restored.path("deadlineAt").asLong());assertEquals(1,restored.path("answers").size());
  assertTrue(engine.handle(next.peer,request("SAVE_ANSWER",id,next.token,p)).path("replayed").asBoolean());assertEquals(1,count("ExamAttempts","HostExamID=?",host));
  engine.close();clock.time.addAndGet(5000);engine=new ExamEngine(utils.SQLUtils.getDataSource(),clock,Duration.ofSeconds(20));Login afterRestart=login(host,"127.0.0.1");assertEquals(first.attempt,afterRestart.attempt);assertEquals(deadline,call(afterRestart,"STATE",identity(afterRestart)).path("deadlineAt").asLong());
  engine.close();clock.time.set(deadline+1);engine=new ExamEngine(utils.SQLUtils.getDataSource(),clock,Duration.ofSeconds(20));Login expired=login(host,"127.0.0.1");var result=call(expired,"STATE",identity(expired));assertEquals("EXPIRED",result.path("attemptState").asText());assertEquals("3.33",result.path("score").asText());assertEquals(1,count("Submissions","HostExamID=?",host));
 }
 @Test void exactDeadlineRejectsEditsAndOfflineAttemptsFinalizeWithoutClient() {
  engine.startSession(fixture.admin,host);Login l=login(host,"127.0.0.1");long deadline=call(l,"STATE",identity(l)).path("deadlineAt").asLong();
  call(l,"SAVE_ANSWER",choice(l,1,fixture.questions.get(0).getQuestionId(),11));clock.time.set(deadline);
  fault("ATTEMPT_FINAL",()->call(l,"SAVE_ANSWER",choice(l,2,fixture.questions.get(1).getQuestionId(),22)));
  assertEquals(1,count("Submissions","HostExamID=?",host));assertEquals(1,call(l,"STATE",identity(l)).path("revision").asLong());
  engine.tick();assertEquals("EXPIRED",call(l,"STATE",identity(l)).path("attemptState").asText());
  int next=fixture.session(engine,2001);engine.startSession(fixture.admin,next);Login offline=login(next,"127.0.0.1");call(offline,"SAVE_ANSWER",choice(offline,1,fixture.questions.get(1).getQuestionId(),22));engine.disconnect(offline.peer,"SOCKET_CLOSED");
  clock.time.addAndGet(60001);engine.tick();assertEquals(1,count("Submissions","HostExamID=?",next));assertEquals("3.33",call(login(next,"127.0.0.1"),"STATE",object().put("attemptId",offline.attempt)).path("score").asText());
 }
 @Test void submitAndDeadlineRaceCreateOneImmutableResult()throws Exception {
  engine.startSession(fixture.admin,host);Login l=login(host,"127.0.0.1");long deadline=call(l,"STATE",identity(l)).path("deadlineAt").asLong();call(l,"SAVE_ANSWER",choice(l,1,fixture.questions.get(0).getQuestionId(),11));
  clock.time.set(deadline-1);call(l,"HEARTBEAT",identity(l));var threads=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
  try{var manual=threads.submit(()->{start.await();return call(l,"SUBMIT",identity(l));});var timer=threads.submit(()->{start.await();clock.time.set(deadline);engine.tick();return true;});start.countDown();manual.get();timer.get();assertEquals(1,count("Submissions","HostExamID=?",host));var finalState=call(l,"STATE",identity(l));assertEquals("3.33",finalState.path("score").asText());assertEquals(finalState.path("finalizedAt"),call(l,"SUBMIT",identity(l)).path("finalizedAt"));}finally{threads.shutdownNow();}
 }
 @Test void heartbeatWindowAuditSuspensionResumeAndManualCloseHaveSeparateSemantics() {
  engine.startSession(fixture.admin,host);Login first=login(host,"127.0.0.1");call(first,"SAVE_ANSWER",choice(first,1,fixture.questions.get(0).getQuestionId(),11));
  String event=UUID.randomUUID().toString();ObjectNode observation=identity(first).put("eventId",event).put("clientAt",1);observation.putArray("observations").add("FOCUS_LOST").add("MINIMIZED");call(first,"WINDOW_EVENT",observation);call(first,"WINDOW_EVENT",observation);
  var monitor=engine.monitor(fixture.admin,host).get(0);assertTrue(monitor.path("Online").asBoolean());assertEquals(1,monitor.path("LeaveCount").asLong());assertEquals("127.0.0.1",monitor.path("SourceIP").asText());assertTrue(monitor.path("Score").isNull());
  var audit=engine.auditLog(fixture.admin,host).stream().filter(a->a.path("EventType").asText().equals("WINDOW_LEAVE")).findFirst().orElseThrow();assertEquals(1,audit.path("ClientAt").asLong());assertEquals(clock.millis(),audit.path("ReceivedAt").asLong());
  clock.time.addAndGet(20001);engine.tick();assertFalse(engine.monitor(fixture.admin,host).get(0).path("Online").asBoolean());fault("BAD_TOKEN",()->call(first,"STATE",identity(first)));
  Login next=login(host,"192.168.1.20");engine.suspend(fixture.admin,host,next.attempt,"DEMO: giám thị xác minh");fault("BAD_TOKEN",()->call(next,"STATE",identity(next)));fault("SUSPENDED",()->login(host,"127.0.0.1"));assertEquals(0,count("Submissions","HostExamID=?",host));
  engine.allowResume(fixture.admin,host,next.attempt,"DEMO: cho phép tiếp tục");Login resumed=login(host,"127.0.0.1");assertEquals(first.attempt,resumed.attempt);assertEquals(1,call(resumed,"STATE",identity(resumed)).path("answers").size());
  engine.closeSession(fixture.admin,host);assertEquals("SESSION_CLOSED",call(resumed,"STATE",identity(resumed)).path("finalReason").asText());assertEquals(1,count("Submissions","HostExamID=?",host));
  int second=fixture.session(engine,2001);engine.startSession(fixture.admin,second);Login suspended=login(second,"127.0.0.1");engine.suspend(fixture.admin,second,suspended.attempt,"DEMO: đình chỉ");clock.time.addAndGet(60001);engine.tick();fault("DEADLINE_PASSED",()->engine.allowResume(fixture.admin,second,suspended.attempt,"DEMO: quá hạn"));assertEquals(0,count("Submissions","HostExamID=?",second));
 }
}

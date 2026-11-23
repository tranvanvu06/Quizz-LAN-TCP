package data;

import java.sql.*;import java.util.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.Protocol;import exam.ExamStore;

/** Counts physical and application JSON references. Does not export row content or infer identity from names. */
public final class CatalogReferences {
 public record Report(Map<String,Integer> counts,List<Integer> activeHosts,List<String> unknownJson) {
  public boolean hasDependencies(){return counts.values().stream().anyMatch(n->n>0) || !unknownJson.isEmpty();}
 }
 private final Map<String,List<ObjectNode>> data=new LinkedHashMap<>();
 private final List<String> unknown=new ArrayList<>();
 private final Map<Integer,Set<Integer>> examQuestions=new HashMap<>(),hostQuestions=new HashMap<>(),hostSubjects=new HashMap<>(),sessionQuestions=new HashMap<>(),sessionSubjects=new HashMap<>(),attemptQuestions=new HashMap<>(),submissionQuestions=new HashMap<>();
 public CatalogReferences(Connection c)throws Exception {this(c,false);}
 public CatalogReferences(Connection c,boolean currentRead)throws Exception {
  String lock=currentRead?" FOR SHARE":"";
  data.put("Students",ExamStore.rows(c,"SELECT UID,GroupID FROM Students"+lock));data.put("StudentCredentials",ExamStore.rows(c,"SELECT UID FROM StudentCredentials"+lock));
  data.put("Questions",ExamStore.rows(c,"SELECT QuestionID,SubjectID FROM Questions"+lock));data.put("Exams",ExamStore.rows(c,"SELECT ExamID,SubjectID,QuestionIDs FROM Exams"+lock));
  data.put("HostExams",ExamStore.rows(c,"SELECT HostExamID,ExamID,GroupID,ExamQuestions FROM HostExams"+lock));data.put("ExamSessions",ExamStore.rows(c,"SELECT HostExamID,State,Snapshot FROM ExamSessions"+lock));
  data.put("ExamAttempts",ExamStore.rows(c,"SELECT AttemptID,HostExamID,UID,Answers FROM ExamAttempts"+lock));data.put("Submissions",ExamStore.rows(c,"SELECT SubmissionsID,HostExamID,UID,AnswerSelecteds FROM Submissions"+lock));
  data.put("ExamConnections",ExamStore.rows(c,"SELECT ConnectionID,AttemptID FROM ExamConnections"+lock));data.put("AttemptRequests",ExamStore.rows(c,"SELECT AttemptID,RequestID FROM AttemptRequests"+lock));data.put("ExamAudit",ExamStore.rows(c,"SELECT AuditID,HostExamID,AttemptID,UID FROM ExamAudit"+lock));
  for(var r:data.get("Exams"))examQuestions.put(r.path("ExamID").asInt(),arrayIds(r.path("QuestionIDs").asText(),"Exams.QuestionIDs"));
  for(var r:data.get("HostExams")){int id=r.path("HostExamID").asInt();JsonNode json=json(r.path("ExamQuestions").asText(),"HostExams.ExamQuestions");hostQuestions.put(id,fields(json,"questionid"));hostSubjects.put(id,fields(json,"subjectid"));if(!json.isArray())unknown.add("HostExams.ExamQuestions shape");}
  for(var r:data.get("ExamSessions")){int id=r.path("HostExamID").asInt();JsonNode json=json(r.path("Snapshot").asText(),"ExamSessions.Snapshot");sessionQuestions.put(id,fields(json,"questionid"));sessionSubjects.put(id,fields(json,"subjectid"));if(!json.isArray())unknown.add("ExamSessions.Snapshot shape");}
  for(var r:data.get("ExamAttempts"))attemptQuestions.put(r.path("AttemptID").asInt(),objectKeys(r.path("Answers").asText(),"ExamAttempts.Answers"));
  for(var r:data.get("Submissions"))submissionQuestions.put(r.path("SubmissionsID").asInt(),objectKeys(r.path("AnswerSelecteds").asText(),"Submissions.AnswerSelecteds"));
  // Unknown foreign keys are counted dynamically too; never assume the only physical references are the known DAOs.
  for(var fk:ExamStore.rows(c,"SELECT TABLE_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND REFERENCED_TABLE_NAME IN ('Subjects','SGroups')")) {
   String table=fk.path("TABLE_NAME").asText(),column=fk.path("COLUMN_NAME").asText(),parent=fk.path("REFERENCED_TABLE_NAME").asText();
   if(!Set.of("Questions.SubjectID.Subjects","Exams.SubjectID.Subjects","Students.GroupID.SGroups","HostExams.GroupID.SGroups").contains(table+"."+column+"."+parent))extraForeignKeys.add(new String[]{table,column,parent});
  }
  this.connection=c;
 }
 private final List<String[]> extraForeignKeys=new ArrayList<>();private final Connection connection;
 private JsonNode json(String value,String label){try{return Protocol.JSON.readTree(value);}catch(Exception failure){unknown.add(label+" invalid");return Protocol.object();}}
 private Set<Integer> arrayIds(String value,String label){Set<Integer> out=new HashSet<>();JsonNode json=json(value,label);if(!json.isArray()){unknown.add(label+" shape");return out;}for(JsonNode n:json){if(!n.isIntegralNumber() || !n.canConvertToInt() || n.asInt()<1)unknown.add(label+" invalid id");else out.add(n.asInt());}return out;}
 private Set<Integer> objectKeys(String value,String label){Set<Integer> out=new HashSet<>();JsonNode json=json(value,label);if(!json.isObject()){unknown.add(label+" shape");return out;}json.fieldNames().forEachRemaining(k->{try{int id=Integer.parseInt(k);if(id<1)throw new NumberFormatException();out.add(id);}catch(NumberFormatException e){unknown.add(label+" invalid key");}});return out;}
 private static Set<Integer> fields(JsonNode node,String key){Set<Integer> out=new HashSet<>();walk(node,key,out);return out;}
 private static void walk(JsonNode node,String key,Set<Integer> out){if(node.isObject())node.fields().forEachRemaining(e->{if(e.getKey().equalsIgnoreCase(key) && e.getValue().isIntegralNumber() && e.getValue().canConvertToInt() && e.getValue().asInt()>0)out.add(e.getValue().asInt());walk(e.getValue(),key,out);});else if(node.isArray())node.forEach(n->walk(n,key,out));}
 private static boolean overlaps(Set<Integer> a,Set<Integer> b){return a.stream().anyMatch(b::contains);}
 public Report subject(int subject)throws Exception {
  Set<Integer> questions=new HashSet<>(),exams=new HashSet<>(),hosts=new HashSet<>(),sessions=new HashSet<>(),attempts=new HashSet<>(),submissions=new HashSet<>();
  for(var r:data.get("Questions"))if(r.path("SubjectID").asInt()==subject)questions.add(r.path("QuestionID").asInt());
  for(var e:hostSubjects.entrySet())if(e.getValue().contains(subject))questions.addAll(hostQuestions.get(e.getKey()));
  for(var e:sessionSubjects.entrySet())if(e.getValue().contains(subject))questions.addAll(sessionQuestions.get(e.getKey()));
  for(var r:data.get("Exams"))if(r.path("SubjectID").asInt()==subject || overlaps(examQuestions.get(r.path("ExamID").asInt()),questions))exams.add(r.path("ExamID").asInt());
  for(var r:data.get("HostExams")){int id=r.path("HostExamID").asInt();if(exams.contains(r.path("ExamID").asInt()) || hostSubjects.get(id).contains(subject) || overlaps(hostQuestions.get(id),questions))hosts.add(id);}
  for(var r:data.get("ExamSessions")){int id=r.path("HostExamID").asInt();if(hosts.contains(id) || sessionSubjects.get(id).contains(subject) || overlaps(sessionQuestions.get(id),questions)){sessions.add(id);hosts.add(id);}}
  for(var r:data.get("ExamAttempts")){int id=r.path("AttemptID").asInt();if(hosts.contains(r.path("HostExamID").asInt()) || overlaps(attemptQuestions.get(id),questions))attempts.add(id);}
  for(var r:data.get("Submissions")){int id=r.path("SubmissionsID").asInt();if(hosts.contains(r.path("HostExamID").asInt()) || overlaps(submissionQuestions.get(id),questions))submissions.add(id);}
  Map<String,Integer> counts=history(hosts,attempts);counts.put("Questions",(int)data.get("Questions").stream().filter(r->r.path("SubjectID").asInt()==subject).count());counts.put("Exams",exams.size());counts.put("HostExams",hosts.size());counts.put("ExamSessions",sessions.size());counts.put("Submissions",submissions.size());
  extra(counts,"Subjects",subject);return new Report(counts,active(hosts),List.copyOf(new LinkedHashSet<>(unknown)));
 }
 public Report group(int group)throws Exception {
  Set<Integer> students=new HashSet<>(),hosts=new HashSet<>(),attempts=new HashSet<>();for(var r:data.get("Students"))if(r.path("GroupID").asInt()==group)students.add(r.path("UID").asInt());
  for(var r:data.get("HostExams"))if(r.path("GroupID").asInt()==group)hosts.add(r.path("HostExamID").asInt());
  for(var r:data.get("ExamAttempts"))if(hosts.contains(r.path("HostExamID").asInt()) || students.contains(r.path("UID").asInt()))attempts.add(r.path("AttemptID").asInt());
  Map<String,Integer> counts=history(hosts,attempts);counts.put("Students",students.size());counts.put("StudentCredentials",(int)data.get("StudentCredentials").stream().filter(r->students.contains(r.path("UID").asInt())).count());counts.put("HostExams",hosts.size());counts.put("ExamSessions",(int)data.get("ExamSessions").stream().filter(r->hosts.contains(r.path("HostExamID").asInt())).count());counts.put("Submissions",(int)data.get("Submissions").stream().filter(r->hosts.contains(r.path("HostExamID").asInt()) || students.contains(r.path("UID").asInt())).count());
  extra(counts,"SGroups",group);return new Report(counts,active(hosts),List.copyOf(new LinkedHashSet<>(unknown)));
 }
 private Map<String,Integer> history(Set<Integer> hosts,Set<Integer> attempts){Map<String,Integer> out=new LinkedHashMap<>();out.put("ExamAttempts",attempts.size());out.put("ExamConnections",(int)data.get("ExamConnections").stream().filter(r->attempts.contains(r.path("AttemptID").asInt())).count());out.put("AttemptRequests",(int)data.get("AttemptRequests").stream().filter(r->attempts.contains(r.path("AttemptID").asInt())).count());out.put("ExamAudit",(int)data.get("ExamAudit").stream().filter(r->hosts.contains(r.path("HostExamID").asInt()) || attempts.contains(r.path("AttemptID").asInt())).count());return out;}
 private List<Integer> active(Set<Integer> hosts){return data.get("ExamSessions").stream().filter(r->hosts.contains(r.path("HostExamID").asInt()) && Set.of("WAITING","RUNNING").contains(r.path("State").asText())).map(r->r.path("HostExamID").asInt()).sorted().toList();}
 private void extra(Map<String,Integer> out,String parent,int id)throws Exception {for(String[] fk:extraForeignKeys)if(fk[2].equals(parent)){String table=fk[0].replace("`","``"),col=fk[1].replace("`","``");out.put("FK:"+fk[0]+"."+fk[1],ExamStore.one(connection,"SELECT COUNT(*) AS n FROM `"+table+"` WHERE `"+col+"`=?",id).path("n").asInt());}}
}

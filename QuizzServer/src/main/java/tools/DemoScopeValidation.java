package tools;
import java.sql.*;import java.util.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import exam.*;import quizz.protocol.Protocol;
/** Shared identity validation. Each caller must enforce its own destination guard before invoking. */
final class DemoScopeValidation {
 private DemoScopeValidation(){}
 static java.util.List<ObjectNode> validate(Connection c,JsonNode scope,boolean lock)throws Exception {
  String catalog=c.getCatalog();
  Protocol.exact(scope,"kind","targetCatalog","workspaceId","workspaceName","groups","students","exam");
  if(!scope.path("kind").asText().equals("QUIZZ_DEMO_SCOPE_V1") || !scope.path("targetCatalog").asText().equals(catalog))throw new IllegalStateException("SCOPE_CATALOG_MISMATCH");
  int workspace=(int)Protocol.number(scope,"workspaceId",1,Integer.MAX_VALUE);
  var ws=ExamStore.one(c,"SELECT Name FROM Workspaces WHERE WorkspaceID=? AND Archived=0",workspace);
  if(!ws.path("Name").asText().equals(scope.path("workspaceName").asText()))throw new IllegalStateException("SCOPE_WORKSPACE_MISMATCH");
  if(!scope.path("groups").isArray() || !scope.path("students").isArray() || scope.path("students").isEmpty() || scope.path("students").size()>30)throw new IllegalStateException("INVALID_SCOPE");
  Set<Integer> groups=new HashSet<>();for(JsonNode group:scope.path("groups")) {
   Protocol.exact(group,"groupId","groupName");int id=(int)Protocol.number(group,"groupId",1,Integer.MAX_VALUE);if(!groups.add(id))throw new IllegalStateException("DUPLICATE_SCOPE_GROUP");
   var actual=ExamStore.one(c,"SELECT GroupName FROM SGroups WHERE GroupID=? AND WorkspaceID=? AND Archived=0",id,workspace);
   if(!actual.path("GroupName").asText().equals(group.path("groupName").asText()))throw new IllegalStateException("SCOPE_GROUP_CHANGED");
  }
  Set<Integer> uids=new HashSet<>();Set<String> codes=new HashSet<>();List<ObjectNode> result=new ArrayList<>();
  for(JsonNode entry:scope.path("students")) {
   Protocol.exact(entry,"uid","studentId","workspaceId","groupId","identityHash");
   int uid=(int)Protocol.number(entry,"uid",1,Integer.MAX_VALUE),group=(int)Protocol.number(entry,"groupId",1,Integer.MAX_VALUE);
   if(!uids.add(uid) || !codes.add(entry.path("studentId").asText()) || !groups.contains(group) || entry.path("workspaceId").asInt()!=workspace)throw new IllegalStateException("DUPLICATE_OR_WRONG_SCOPE");
   var student=ExamStore.one(c,"SELECT s.*,g.WorkspaceID FROM Students s JOIN SGroups g ON g.GroupID=s.GroupID WHERE s.UID=?"+(lock?" FOR UPDATE":""),uid);ScopedDemoProvisioner.requireFake(student);
   if(student.path("GroupID").asInt()!=group || student.path("WorkspaceID").asInt()!=workspace || !student.path("StudentID").asText().equals(entry.path("studentId").asText()) || !ScopedDemoProvisioner.identityHash(student).equals(entry.path("identityHash").asText()))throw new IllegalStateException("SCOPE_IDENTITY_CHANGED");
   var count=ExamStore.one(c,"SELECT COUNT(*) AS n FROM Students WHERE StudentID=?",student.path("StudentID").asText());if(count.path("n").asInt()!=1)throw new IllegalStateException("AMBIGUOUS_STUDENT_CODE");
   result.add(student);
  }
  return result;
 }
 static ObjectNode build(Connection c)throws Exception {
    var candidates=ExamStore.rows(c,"SELECT s.*,g.WorkspaceID FROM Students s JOIN SGroups g ON g.GroupID=s.GroupID WHERE s.StudentID REGEXP '^DEMO[0-9]{6}$' ORDER BY s.UID");
    if(candidates.size()!=30)throw new IllegalStateException("EXPECTED_30_VERIFIED_IDENTITIES");Set<Integer> workspaces=new HashSet<>(),groupIds=new TreeSet<>();
    for(var student:candidates){ScopedDemoProvisioner.requireFake(student);workspaces.add(student.path("WorkspaceID").asInt());groupIds.add(student.path("GroupID").asInt());}
    if(workspaces.size()!=1 || groupIds.size()!=3)throw new IllegalStateException("UNEXPECTED_SCOPE_RELATIONSHIPS");int workspace=workspaces.iterator().next();
    var ws=ExamStore.one(c,"SELECT Name FROM Workspaces WHERE WorkspaceID=? AND Archived=0",workspace);
    ObjectNode scope=Protocol.object().put("kind","QUIZZ_DEMO_SCOPE_V1").put("targetCatalog",c.getCatalog()).put("workspaceId",workspace).put("workspaceName",ws.path("Name").asText());ArrayNode groups=scope.putArray("groups");
    for(int id:groupIds){var group=ExamStore.one(c,"SELECT GroupName FROM SGroups WHERE GroupID=? AND WorkspaceID=? AND Archived=0",id,workspace);groups.add(Protocol.object().put("groupId",id).put("groupName",group.path("GroupName").asText()));}
    ArrayNode students=scope.putArray("students");for(var student:candidates)students.add(Protocol.object().put("uid",student.path("UID").asInt()).put("studentId",student.path("StudentID").asText()).put("workspaceId",workspace).put("groupId",student.path("GroupID").asInt()).put("identityHash",ScopedDemoProvisioner.identityHash(student)));
    ObjectNode selected=null;int valid=0;
    for(var exam:ExamStore.rows(c,"SELECT e.ExamID,e.SubjectID,e.Name,e.QuestionIDs FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE s.WorkspaceID=? AND e.Archived=0 AND s.Archived=0 AND e.Name LIKE 'DEMO%' ORDER BY e.ExamID",workspace)) {
     JsonNode ids=Protocol.JSON.readTree(exam.path("QuestionIDs").asText());boolean ok=ids.isArray() && ids.size()==10;Set<Integer> unique=new HashSet<>();
     for(JsonNode id:ids){if(!id.isIntegralNumber() || !unique.add(id.asInt())){ok=false;continue;}var rows=ExamStore.rows(c,"SELECT Answers FROM Questions WHERE QuestionID=? AND SubjectID=? AND Archived=0",id.asInt(),exam.path("SubjectID").asInt());if(rows.size()!=1){ok=false;continue;}JsonNode answers=Protocol.JSON.readTree(rows.get(0).path("Answers").asText());int correct=0;Set<Integer> choices=new HashSet<>();if(!answers.isArray() || answers.size()!=4)ok=false;for(JsonNode a:answers){if(a.path("isCorrect").asBoolean())correct++;if(a.path("answerId").asInt()<1 || !choices.add(a.path("answerId").asInt()))ok=false;}if(correct!=1)ok=false;}
     if(ok){valid++;if(selected==null)selected=Protocol.object().put("examId",exam.path("ExamID").asInt()).put("subjectId",exam.path("SubjectID").asInt()).put("name",exam.path("Name").asText());}
    }
    if(selected==null)throw new IllegalStateException("NO_VALID_EXISTING_DEMO_EXAM");scope.set("exam",selected);validate(c,scope,false);return scope;
 }
}

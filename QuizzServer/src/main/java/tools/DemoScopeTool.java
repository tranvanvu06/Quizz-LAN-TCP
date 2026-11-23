package tools;

import java.nio.file.*;import java.util.*;import java.sql.*;
import exam.ExamStore;import quizz.protocol.Protocol;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import utils.SQLUtils;

/** Builds a private allowlist from verified original DEMO identities, not renamed group/subject labels. */
public final class DemoScopeTool {
 public static void main(String[] args) {
  try {
   if(args.length!=2 || !args[0].equals("--output"))throw new IllegalArgumentException();Path path=PrivateFiles.outsideRepository(args[1]);
   try(var c=SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);if(!c.getCatalog().matches("QuizzCopy_[A-Za-z0-9_]+"))throw new IllegalStateException("COPY_REQUIRED");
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
    if(selected==null)throw new IllegalStateException("NO_VALID_EXISTING_DEMO_EXAM");scope.set("exam",selected);ScopedDemoProvisioner.validate(c,scope,false);
    PrivateFiles.create(path);Files.write(path,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(scope));System.out.println("Verified COPY DEMO scope: workspaces=1 groups=3 students=30 validExistingExams="+valid+"; private UID/GroupID/StudentID allowlist="+path);
   }
  }catch(Exception failure){System.err.println("DEMO scope refused: "+failure.getClass().getSimpleName()+". No identities, names or credentials are printed.");System.exit(1);}
 }
}

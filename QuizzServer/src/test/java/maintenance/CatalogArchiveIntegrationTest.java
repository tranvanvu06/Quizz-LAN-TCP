package maintenance;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;import java.util.*;import java.time.*;import data.*;import model.*;import exam.*;import tools.CatalogWitness;import quizz.protocol.Protocol;import com.fasterxml.jackson.databind.node.*;
@EnabledIfEnvironmentVariable(named="QUIZZ_CATALOG_TEST",matches="true")
class CatalogArchiveIntegrationTest {
 record Fixture(Workspace workspace,model.Group group,Student student,Subject subject,Question question,Exam exam){}
 @BeforeEach void guard()throws Exception{try(var c=utils.SQLUtils.getDataSource().getConnection()){assertTrue(c.getCatalog().matches("QuizzTest_[A-Za-z0-9_]+"));new ExamStore(utils.SQLUtils.getDataSource()).requireMigration();}}
 Fixture fixture()throws Exception {
  String suffix=UUID.randomUUID().toString().substring(0,7);var w=new Workspace(0,String.format("%06d",new java.security.SecureRandom().nextInt(1000000)),"TEST catalog "+suffix,false);assertTrue(new WorkspaceDAO().create(w));
  var g=new model.Group(0,w.getWorkspaceId(),"TEST group "+suffix,LocalDateTime.now(),false);assertTrue(new GroupDAO().create(g));
  var st=new Student(0,g.getGroupId(),"T"+suffix,"TEST","Archive",null,"0000000000");assertTrue(new StudentDAO().create(st));
  var s=new Subject(0,w.getWorkspaceId(),"TEST subject "+suffix,LocalDateTime.now(),false);assertTrue(new SubjectDAO().create(s));
  var choices=new ArrayList<Answer>();for(int i=1;i<=4;i++)choices.add(new Answer(i,0,"Option "+i,i==1));var q=new Question(0,s.getSubjectId(),"TEST",1,"TEST archive policy",choices,false);assertTrue(new QuestionDAO().create(q));
  var e=new Exam(0,s.getSubjectId(),"TEST exam "+suffix,"TEST",List.of(q.getQuestionId()),false);assertTrue(new ExamDAO().create(e));return new Fixture(w,g,st,s,q,e);
 }
 HostExam host(Fixture f){return new HostExam(0,f.exam.getExamId(),f.group.getGroupId(),5,10,false,new ArrayList<>(List.of(f.question)));}
 ObjectNode witness()throws Exception{try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);c.setAutoCommit(false);return CatalogWitness.capture(c);}}
 @Test void archivalChangesOnlyFlagsIsIdempotentAndKeepsHistoryAndNames()throws Exception {
  var f=fixture();var h=host(f);assertTrue(new HostExamDAO().create(h));ObjectNode before=witness();Map<String,String> expected=new LinkedHashMap<>();
  try(var c=utils.SQLUtils.getDataSource().getConnection()){expected.put("SGroups/"+CatalogWitness.key(f.group.getGroupId()),CatalogWitness.archiveHash(c,"SGroups","GroupID",f.group.getGroupId()));expected.put("Subjects/"+CatalogWitness.key(f.subject.getSubjectId()),CatalogWitness.archiveHash(c,"Subjects","SubjectID",f.subject.getSubjectId()));}
  assertTrue(new GroupDAO().delete(f.group.getGroupId()));assertTrue(new SubjectDAO().delete(f.subject.getSubjectId()));CatalogWitness.requireOnlyExpected(before,witness(),expected);
  var stable=witness();assertTrue(new GroupDAO().delete(f.group.getGroupId()));assertTrue(new SubjectDAO().delete(f.subject.getSubjectId()));CatalogWitness.requireOnlyExpected(stable,witness(),Map.of());
  assertFalse(new GroupDAO().update(f.group));assertFalse(new SubjectDAO().update(f.subject));
  assertEquals(f.group.getGroupName(),new GroupDAO().getByID(f.group.getGroupId()).getGroupName());assertEquals(f.subject.getSubjectName(),new SubjectDAO().getByID(f.subject.getSubjectId()).getSubjectName());assertNotNull(new HostExamDAO().getByID(h.getHostExamId()));assertNotNull(new StudentDAO().getByID(f.student.getUid()));
  assertTrue(new GroupDAO().getAllGroupInWorkSpace(f.workspace.getWorkspaceId()).isEmpty());assertTrue(new SubjectDAO().getAllSubjectInWorkSpace(f.workspace.getWorkspaceId()).isEmpty());assertTrue(new ExamDAO().getForWorkspace(f.workspace.getWorkspaceId()).isEmpty());assertTrue(new QuestionDAO().getAllBySubject(f.subject.getSubjectId()).isEmpty());assertNotNull(new QuestionDAO().getByID(f.question.getQuestionId()));
  assertFalse(new StudentDAO().create(new Student(0,f.group.getGroupId(),"A"+UUID.randomUUID().toString().substring(0,7),"TEST","Blocked",null,"0000000000")));
  assertFalse(new QuestionDAO().create(new Question(0,f.subject.getSubjectId(),"T",1,"Blocked",f.question.getAnswers(),false)));assertFalse(new ExamDAO().create(new Exam(0,f.subject.getSubjectId(),"Blocked","",List.of(f.question.getQuestionId()),false)));assertFalse(new HostExamDAO().create(host(f)));
 }
 @Test void activeSessionsRefuseArchiveButExistingAttemptCanResumeAfterExternalFlagChange()throws Exception {
  var f=fixture();String password=UUID.randomUUID().toString();var store=new ExamStore(utils.SQLUtils.getDataSource());store.tx(c->{ExamStore.update(c,"INSERT INTO StudentCredentials(UID,PasswordHash,CreatedAt) VALUES(?,?,?)",f.student.getUid(),Passwords.hash(password),System.currentTimeMillis());return null;});
  var admin=WorkspaceAuthority.unlock(f.workspace.getWorkspaceId(),f.workspace.getPin(),"TEST archive");
  try(var engine=new ExamEngine(utils.SQLUtils.getDataSource())) {
   int id=engine.createSession(admin,host(f),24001);assertFalse(new GroupDAO().delete(f.group.getGroupId()));assertFalse(new SubjectDAO().delete(f.subject.getSubjectId()));engine.startSession(admin,id);
   var transport=new ExamEngine.Transport(){public void event(ObjectNode e){}public void close(){}};var peer=new ExamEngine.Peer(id,"127.0.0.1",transport);var payload=Protocol.object().put("hostExamId",id).put("studentId",f.student.getStudentId()).put("password",password);var first=engine.handle(peer,Protocol.request("AUTH",UUID.randomUUID().toString(),null,payload));
   engine.handle(peer,Protocol.request("SAVE_ANSWER",UUID.randomUUID().toString(),first.path("sessionToken").asText(),Protocol.object().put("attemptId",first.path("attemptId").asLong()).put("revision",1).put("questionId",f.question.getQuestionId()).put("answerId",1)));engine.disconnect(peer,"SOCKET_CLOSED");
   // Only on the disposable test DB: simulate a stale/external archive while a valid attempt already exists.
   store.tx(c->{ExamStore.update(c,"UPDATE SGroups SET Archived=1 WHERE GroupID=?",f.group.getGroupId());ExamStore.update(c,"UPDATE Subjects SET Archived=1 WHERE SubjectID=?",f.subject.getSubjectId());return null;});
   var resumed=engine.handle(new ExamEngine.Peer(id,"127.0.0.1",transport),Protocol.request("AUTH",UUID.randomUUID().toString(),null,payload));assertEquals(first.path("attemptId"),resumed.path("attemptId"));assertEquals(first.path("deadlineAt"),resumed.path("deadlineAt"));assertEquals(1,resumed.path("answers").size());assertThrows(Protocol.Fault.class,()->engine.createSession(admin,host(f),24002));engine.closeSession(admin,id);
  }
 }
 @Test void permanentDeletionRequiresExactIdentityAndRefusesPhysicalAndSnapshotReferences()throws Exception {
  var f=fixture();var empty=new Subject(0,f.workspace.getWorkspaceId(),"TEST empty "+UUID.randomUUID(),LocalDateTime.now(),false);assertTrue(new SubjectDAO().create(empty));var dao=new SubjectDAO();
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setAutoCommit(false);assertEquals(SubjectDAO.DeleteOutcome.IDENTITY_MISMATCH,dao.permanentlyDeleteEmptyExpected(c,empty.getSubjectId(),empty.getWorkspaceId(),"wrong"));assertEquals(SubjectDAO.DeleteOutcome.DEPENDENCIES,dao.permanentlyDeleteEmptyExpected(c,f.subject.getSubjectId(),f.subject.getWorkspaceId(),f.subject.getSubjectName()));c.rollback();}
  // A historical subjectId in a snapshot blocks deletion even when its Questions/Exams FK counts are zero.
  var q=new Question(f.question.getQuestionId(),empty.getSubjectId(),"T",1,"Historic",f.question.getAnswers(),false);var h=host(f);h.setExamQuestions(new ArrayList<>(List.of(q)));assertTrue(new HostExamDAO().create(h));
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setAutoCommit(false);assertEquals(0,ExamStore.one(c,"SELECT COUNT(*) AS n FROM Questions WHERE SubjectID=?",empty.getSubjectId()).path("n").asInt());assertEquals(SubjectDAO.DeleteOutcome.DEPENDENCIES,dao.permanentlyDeleteEmptyExpected(c,empty.getSubjectId(),empty.getWorkspaceId(),empty.getSubjectName()));c.rollback();}
  var unused=new Subject(0,f.workspace.getWorkspaceId(),"TEST unused "+UUID.randomUUID(),LocalDateTime.now(),false);assertTrue(dao.create(unused));var before=witness();Map<String,String> expected=new LinkedHashMap<>();expected.put("Subjects/"+CatalogWitness.key(unused.getSubjectId()),null);
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setAutoCommit(false);assertEquals(SubjectDAO.DeleteOutcome.DELETED,dao.permanentlyDeleteEmptyExpected(c,unused.getSubjectId(),unused.getWorkspaceId(),unused.getSubjectName()));c.commit();}
  assertNull(dao.getByID(unused.getSubjectId()));CatalogWitness.requireOnlyExpected(before,witness(),expected);
 }
}

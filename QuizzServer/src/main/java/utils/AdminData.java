package utils;

import java.util.*;import java.util.function.Predicate;import java.time.LocalDateTime;
import javafx.application.Platform;import com.google.gson.*;import com.google.gson.reflect.TypeToken;
import model.*;import exam.ExamStore;import com.fasterxml.jackson.databind.JsonNode;

/** A read-only view snapshot, refreshed on I/O workers before navigation/after mutations.
 * Legacy cell factories use detached models, never a JDBC connection on the FX thread.
 * Exam runtime/auth/ACK/deadline always use the live database, not this view snapshot.
 */
public final class AdminData {
 private static volatile Map<Class<?>,List<?>> current;
 private static final Gson JSON=new Gson();
 private AdminData(){}
 public static boolean onFx(){return Platform.isFxApplicationThread();}
 public static synchronized Void refresh() throws Exception {
  if(onFx())throw new IllegalStateException("Database refresh must run off JavaFX");
  Map<Class<?>,List<?>> next=new HashMap<>();
  try(var c=SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);c.setAutoCommit(false);c.setTransactionIsolation(java.sql.Connection.TRANSACTION_REPEATABLE_READ);
   try {
    var workspaces=new ArrayList<Workspace>();for(var r:ExamStore.rows(c,"SELECT * FROM Workspaces ORDER BY WorkspaceID"))workspaces.add(new Workspace(n(r,"WorkspaceID"),s(r,"Pin"),s(r,"Name"),flag(r,"Archived")));next.put(Workspace.class,workspaces);
    var groups=new ArrayList<model.Group>();for(var r:ExamStore.rows(c,"SELECT * FROM SGroups ORDER BY GroupID"))groups.add(new model.Group(n(r,"GroupID"),n(r,"WorkspaceID"),s(r,"GroupName"),date(r,"DateCreated"),flag(r,"Archived")));next.put(model.Group.class,groups);
    var students=new ArrayList<Student>();for(var r:ExamStore.rows(c,"SELECT * FROM Students ORDER BY UID"))students.add(new Student(n(r,"UID"),n(r,"GroupID"),s(r,"StudentID"),s(r,"FirstName"),s(r,"LastName"),s(r,"Email"),s(r,"Phone")));next.put(Student.class,students);
    var subjects=new ArrayList<Subject>();for(var r:ExamStore.rows(c,"SELECT * FROM Subjects ORDER BY SubjectID"))subjects.add(new Subject(n(r,"SubjectID"),n(r,"WorkspaceID"),s(r,"SubjectName"),date(r,"DateCreated"),flag(r,"Archived")));next.put(Subject.class,subjects);
    var questions=new ArrayList<Question>();for(var r:ExamStore.rows(c,"SELECT * FROM Questions ORDER BY QuestionID"))questions.add(new Question(n(r,"QuestionID"),n(r,"SubjectID"),s(r,"Chapter"),n(r,"Difficulty"),s(r,"Content"),JSON.fromJson(s(r,"Answers"),new TypeToken<ArrayList<Answer>>(){}.getType()),flag(r,"Archived")));next.put(Question.class,questions);
    var exams=new ArrayList<Exam>();for(var r:ExamStore.rows(c,"SELECT * FROM Exams ORDER BY ExamID"))exams.add(new Exam(n(r,"ExamID"),n(r,"SubjectID"),s(r,"Name"),s(r,"Description"),JSON.fromJson(s(r,"QuestionIDs"),new TypeToken<ArrayList<Integer>>(){}.getType()),flag(r,"Archived")));next.put(Exam.class,exams);
    var hosts=new ArrayList<HostExam>();for(var r:ExamStore.rows(c,"SELECT * FROM HostExams ORDER BY HostExamID"))hosts.add(new HostExam(n(r,"HostExamID"),n(r,"ExamID"),n(r,"GroupID"),n(r,"TimeLimit"),n(r,"MaxScore"),flag(r,"isShuffled"),JSON.fromJson(s(r,"ExamQuestions"),new TypeToken<ArrayList<Question>>(){}.getType())));next.put(HostExam.class,hosts);
    var submissions=new ArrayList<Submission>();for(var r:ExamStore.rows(c,"SELECT * FROM Submissions ORDER BY SubmissionsID"))submissions.add(new Submission(n(r,"SubmissionsID"),n(r,"HostExamID"),n(r,"UID"),n(r,"TimeTaken"),(float)r.path("Score").asDouble(),JSON.fromJson(s(r,"AnswerSelecteds"),new TypeToken<Map<Integer,List<Integer>>>(){}.getType())));next.put(Submission.class,submissions);
    c.commit();current=Map.copyOf(next);return null;
   }catch(Exception failure){c.rollback();throw failure;}
  }
 }
 private static int n(JsonNode r,String k){return r.path(k).asInt();}private static String s(JsonNode r,String k){return r.path(k).isNull()?null:r.path(k).asText();}
 private static boolean flag(JsonNode r,String k){JsonNode v=r.path(k);return v.isBoolean()?v.asBoolean():v.asInt()!=0;}
 private static LocalDateTime date(JsonNode r,String k){String value=s(r,k);return value==null?null:LocalDateTime.parse(value.replace(' ','T'));}
 @SuppressWarnings("unchecked") public static <T> ArrayList<T> select(Class<T> type,Predicate<T> keep) {
  var data=current;if(data==null)throw new IllegalStateException("Dữ liệu đang tải; chưa có snapshot quản trị được xác nhận.");
  ArrayList<T> result=new ArrayList<>();for(Object v:data.get(type)){T detached=(T)copy(v);if(keep.test(detached))result.add(detached);}return result;
 }
 public static <T>T find(Class<T> type,Predicate<T> keep){return select(type,keep).stream().findFirst().orElse(null);}
 public static boolean examInWorkspace(int id,int workspace){Exam e=find(Exam.class,v->v.getExamId()==id);if(e==null)return false;Subject s=find(Subject.class,v->v.getSubjectId()==e.getSubjectId());return s!=null && s.getWorkspaceId()==workspace;}
 public static boolean activeExamSubject(int exam){Exam e=find(Exam.class,v->v.getExamId()==exam);Subject s=e==null?null:find(Subject.class,v->v.getSubjectId()==e.getSubjectId());return s!=null && !s.isArchive();}
 public static Set<Integer> hosted(int workspace){Set<Integer> ids=new HashSet<>();for(HostExam h:select(HostExam.class,v->true))if(workspace==0 || examInWorkspace(h.getExamId(),workspace))ids.add(h.getExamId());return ids;}
 public static ArrayList<Submission> submissionsForExam(int exam){Set<Integer> hosts=new HashSet<>();for(HostExam h:select(HostExam.class,v->v.getExamId()==exam))hosts.add(h.getHostExamId());return select(Submission.class,v->hosts.contains(v.getHostExamId()));}
 private static Object copy(Object v) {
  if(v instanceof Workspace x)return new Workspace(x.getWorkspaceId(),x.getPin(),x.getWorkspaceName(),x.isArchive());
  if(v instanceof model.Group x)return new model.Group(x.getGroupId(),x.getWorkspaceId(),x.getGroupName(),x.getCreateDate(),x.isArchive());
  if(v instanceof Student x)return new Student(x.getUid(),x.getGroupId(),x.getStudentId(),x.getFirstName(),x.getLastName(),x.getEmail(),x.getPhone());
  if(v instanceof Subject x)return new Subject(x.getSubjectId(),x.getWorkspaceId(),x.getSubjectName(),x.getCreateDate(),x.isArchive());
  if(v instanceof Question x){var answers=new ArrayList<Answer>();if(x.getAnswers()!=null)for(Answer a:x.getAnswers())answers.add(new Answer(a.getAnswerId(),a.getQuestionId(),a.getContent(),a.isCorrect()));return new Question(x.getQuestionId(),x.getSubjectId(),x.getChapter(),x.getDifficulty(),x.getContent(),answers,x.isArchive());}
  if(v instanceof Exam x)return new Exam(x.getExamId(),x.getSubjectId(),x.getName(),x.getDesc(),x.getQuestionsIds()==null?new ArrayList<>():new ArrayList<>(x.getQuestionsIds()),x.isArchive());
  if(v instanceof HostExam x){var questions=new ArrayList<Question>();if(x.getExamQuestions()!=null)for(Question q:x.getExamQuestions())questions.add((Question)copy(q));return new HostExam(x.getHostExamId(),x.getExamId(),x.getGroupId(),x.getTimeLimit(),x.getMaxScore(),x.isShuffle(),questions);}
  if(v instanceof Submission x){Map<Integer,List<Integer>> answers=new HashMap<>();if(x.getAnswerSelectedMap()!=null)x.getAnswerSelectedMap().forEach((k,a)->answers.put(k,new ArrayList<>(a)));return new Submission(x.getSubmissionId(),x.getHostExamId(),x.getStudentId(),x.getTimeTaken(),x.getScore(),answers);}
  throw new IllegalArgumentException("Unsupported view model");
 }
}

package integration;

import static org.junit.jupiter.api.Assertions.*;
import data.*;import model.*;import exam.*;import java.util.*;import java.time.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
public final class Phase2Fixture {
 private static final java.util.concurrent.atomic.AtomicInteger IDS=new java.util.concurrent.atomic.AtomicInteger();
 public Workspace workspace;public Group group;public Student student,other;public Subject subject;public Exam exam;public ArrayList<Question> questions=new ArrayList<>();
 public String password=UUID.randomUUID().toString(),pin=String.format("%06d",new java.security.SecureRandom().nextInt(1000000));public WorkspaceAuthority.Admin admin;
 public static Phase2Fixture create()throws Exception {
  TestDatabase.prepare();var f=new Phase2Fixture();
  f.workspace=new Workspace(0,f.pin,"DEMO v2 "+UUID.randomUUID().toString().substring(0,6),false);assertTrue(new WorkspaceDAO().create(f.workspace));
  f.group=new Group(0,f.workspace.getWorkspaceId(),"DEMO - Nhóm v2",LocalDateTime.now(),false);assertTrue(new GroupDAO().create(f.group));
  f.student=new Student(0,f.group.getGroupId(),String.format("D2%08d",IDS.incrementAndGet()),"DEMO","Sinh viên",null,"0000000000");assertTrue(new StudentDAO().create(f.student));
  var g2=new Group(0,f.workspace.getWorkspaceId(),"DEMO - Nhóm khác",LocalDateTime.now(),false);assertTrue(new GroupDAO().create(g2));
  f.other=new Student(0,g2.getGroupId(),String.format("D2%08d",IDS.incrementAndGet()),"DEMO","Ngoài nhóm",null,"0000000000");assertTrue(new StudentDAO().create(f.other));
  f.subject=new Subject(0,f.workspace.getWorkspaceId(),"DEMO - Lập trình mạng v2",LocalDateTime.now(),false);assertTrue(new SubjectDAO().create(f.subject));
  for(int i=0;i<3;i++) {
   var answers=new ArrayList<Answer>();for(int j=0;j<4;j++)answers.add(new Answer((j+1)*11,0,"Lựa chọn "+j,j==i));
   Question q=new Question(0,f.subject.getSubjectId(),"TCP",1,"DEMO — Câu "+i+" tiếng Việt",answers,false);assertTrue(new QuestionDAO().create(q));f.questions.add(q);
  }
  f.exam=new Exam(0,f.subject.getSubjectId(),"DEMO - Đề v2","3 câu / thang 10",f.questions.stream().map(Question::getQuestionId).toList(),false);assertTrue(new ExamDAO().create(f.exam));
  var store=new ExamStore(utils.SQLUtils.getDataSource());store.tx(c->{for(Student student:List.of(f.student,f.other))ExamStore.update(c,"INSERT INTO StudentCredentials(UID,PasswordHash,CreatedAt) VALUES(?,?,?)",student.getUid(),Passwords.hash(f.password),System.currentTimeMillis());return null;});
  f.admin=WorkspaceAuthority.unlock(f.workspace.getWorkspaceId(),f.pin,"DEMO kiểm thử");return f;
 }
 public HostExam host(){return new HostExam(0,exam.getExamId(),group.getGroupId(),1,10,false,questions);}
 public int session(ExamEngine engine,int port){return engine.createSession(admin,host(),port);}
 public ObjectNode auth(int host){return quizz.protocol.Protocol.object().put("hostExamId",host).put("studentId",student.getStudentId()).put("password",password);}
}

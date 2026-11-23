package maintenance;
import java.nio.file.*;import java.util.*;import java.util.concurrent.*;import java.net.URI;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.Protocol;import tools.CatalogWitness;
import javafx.application.*;import javafx.scene.*;import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.stage.Stage;import javafx.fxml.*;import javafx.event.ActionEvent;
import model.*;import data.*;
/** Reload actual FXML from the built JAR, read production data, and never start an exam runtime/listener. */
class CatalogGuiReadback {
 static Path directory;static ObjectNode before;static Submission old;static HostExam oldHost;
 public static void main(String[] args)throws Exception{
  directory=Path.of(args[0]);URI uri=URI.create(utils.DatabaseConfig.load().url().substring(5));if(!uri.getHost().equals("127.0.0.1") || uri.getPort()!=3306 || !uri.getPath().equals("/QuizzDB"))throw new IllegalStateException("SOURCE_REQUIRED");
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);c.setAutoCommit(false);before=CatalogWitness.capture(c);}
  utils.AdminData.refresh();old=new SubmissionDAO().getAll().stream().findFirst().orElseThrow();oldHost=new HostExamDAO().getByID(old.getHostExamId());Application.launch(Fx.class,args);
 }
 static <T>T fx(Callable<T> work)throws Exception{FutureTask<T> task=new FutureTask<>(work);Platform.runLater(task);return task.get(15,TimeUnit.SECONDS);}
 static void await(Callable<Boolean> condition)throws Exception{long end=System.nanoTime()+15_000_000_000L;while(System.nanoTime()<end){if(condition.call())return;Thread.sleep(80);}throw new AssertionError("READBACK_TIMEOUT");}
 static void check(boolean test,String code){if(!test)throw new AssertionError(code);}
 public static class Fx extends Application {
  Stage stage;FXMLLoader loader;Object controller;ObjectNode proof=Protocol.object().put("passed",true).put("catalog","QuizzDB");
  public void start(Stage stage){this.stage=stage;stage.setTitle("Quizz — kiểm tra danh mục chỉ đọc");new Thread(()->{try{verify();}catch(Throwable error){System.err.println("GUI readback failed: "+error.getClass().getSimpleName()+" at "+error.getStackTrace()[0].getLineNumber());System.exit(1);}},"catalog-gui-readback").start();}
  void load(String resource,int workspace)throws Exception{fx(()->{controllers.Workspace_controller.current_WorkSpaceID=workspace;loader=new FXMLLoader(getClass().getResource(resource));Parent root=loader.load();controller=loader.getController();root.setDisable(true);stage.setScene(new Scene(root,1300,850));stage.show();root.applyCss();root.layout();return null;});}
  Set<Integer> cardIds(String prefix){Set<Integer> ids=new TreeSet<>();FlowPane cards=(FlowPane)loader.getNamespace().get("flowpane_mainbody");for(Node card:cards.getChildren())for(Node n:card.lookupAll(".label"))if(n instanceof Label l && l.getText().startsWith(prefix))ids.add(Integer.parseInt(l.getText().substring(prefix.length()).trim()));return ids;}
  void verify()throws Exception{
   load("/ui/student-management.fxml",1);Set<Integer> groups=fx(()->cardIds("Mã nhóm: "));check(!groups.contains(1) && !groups.contains(4),"ARCHIVED_GROUP_VISIBLE");proof.set("workspace1VisibleGroupIds",Protocol.JSON.valueToTree(groups));
   for(int workspace=1;workspace<=3;workspace++){load("/ui/subject-management.fxml",workspace);Set<Integer> subjects=fx(()->cardIds("Mã môn: "));check(!subjects.contains(2) && !subjects.contains(3) && !subjects.contains(4),"DELETED_OR_ARCHIVED_SUBJECT_VISIBLE");if(workspace==1)check(subjects.contains(1) && subjects.containsAll(Set.of(5,6,7)),"OUT_OF_SCOPE_SUBJECT_HIDDEN");proof.set("workspace"+workspace+"VisibleSubjectIds",Protocol.JSON.valueToTree(subjects));}
   load("/ui/exam-management.fxml",1);
   fx(()->{var g1=services.GroupManager.getInstance().getGroupByID(1);var g4=services.GroupManager.getInstance().getGroupByID(4);var s4=services.SubjectManager.getInstance().getSubject(4);check(g1.isArchive() && g1.getGroupName().equals("Nhom 1 - DSTT") && g4.isArchive() && g4.getGroupName().equals("Nhom 7 - XSTK") && s4.isArchive() && s4.getSubjectName().equals("anh van"),"HISTORY_NAME_LOST");
    @SuppressWarnings("unchecked")ComboBox<Subject> filter=(ComboBox<Subject>)loader.getNamespace().get("ComboBox_Subject_AllExam");check(filter.getItems().stream().noneMatch(s->Set.of(2,3,4).contains(s.getSubjectId())),"ARCHIVED_SUBJECT_IN_FILTER");
    var f=controller.getClass().getDeclaredField("exam_Current_SubjectManagement");f.setAccessible(true);f.set(controller,services.ExamManager.getInstance().getExam(oldHost.getExamId()));call("btn_details_Exam");call("btn_hostExam_detailExam_ExamManagement");
    @SuppressWarnings("unchecked")ComboBox<model.Group> picker=(ComboBox<model.Group>)loader.getNamespace().get("ComboBox_Group_HostExam");check(picker.getItems().stream().noneMatch(g->g.getGroupId()==1 || g.getGroupId()==4),"ARCHIVED_GROUP_IN_NEW_SESSION");call("btn_viewAllSubmission_detailExam_ExamManagement");return null;});
   await(()->fx(()->{ComboBox<?> cb=(ComboBox<?>)loader.getNamespace().get("ComboBox_HostExam_Submissions");return cb.getItems().stream().anyMatch(h->((HostExam)h).getHostExamId()==old.getHostExamId());}));
   fx(()->{@SuppressWarnings("unchecked")ComboBox<HostExam> cb=(ComboBox<HostExam>)loader.getNamespace().get("ComboBox_HostExam_Submissions");cb.setValue(cb.getItems().stream().filter(h->h.getHostExamId()==old.getHostExamId()).findFirst().orElseThrow());return null;});
   await(()->fx(()->!table().isDisable() && table().getItems().stream().anyMatch(s->s.getSubmissionId()==old.getSubmissionId())));
   fx(()->{table().getSelectionModel().select(table().getItems().stream().filter(s->s.getSubmissionId()==old.getSubmissionId()).findFirst().orElseThrow());call("btn_SubmissDetail_All");check(((TableView<?>)loader.getNamespace().get("tableView_SubDetail")).getItems().size()==oldHost.getExamQuestions().size(),"OLD_SNAPSHOT_NOT_VISIBLE");return null;});
   check(!exam.ExamRuntime.exists(),"READBACK_STARTED_RUNTIME");try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);c.setAutoCommit(false);CatalogWitness.requireOnlyExpected(before,CatalogWitness.capture(c),Map.of());}
   proof.put("archivedNamesAvailableForHistory",true).put("oldSubmissionDetailsVisible",true).put("newSessionGroupFilterVerified",true).put("noDatabaseRowsChanged",true);CatalogWitness.save(directory.resolve("gui-readback.json"),proof);System.out.println("GUI readback PASS: active lists/filters, archived history names, old result details; no database mutation or exam runtime.");fx(()->{stage.hide();Platform.exit();return null;});
  }
  @SuppressWarnings("unchecked")TableView<Submission> table(){return (TableView<Submission>)loader.getNamespace().get("tableView_AllSubmiss_All");}
  void call(String name)throws Exception{var method=controller.getClass().getDeclaredMethod(name,ActionEvent.class);method.setAccessible(true);method.invoke(controller,new ActionEvent(stage.getScene().getRoot(),stage.getScene().getRoot()));}
  public void stop(){utils.UiJobs.shutdown();}
 }
}

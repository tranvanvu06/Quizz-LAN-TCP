package integration;

import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;import static org.junit.jupiter.api.Assertions.*;
import javafx.application.Platform;import javafx.animation.*;import javafx.util.Duration;import javafx.stage.*;import javafx.scene.*;import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.fxml.*;import javafx.event.ActionEvent;
import java.util.*;import java.util.concurrent.*;import java.nio.file.*;import java.io.*;import exam.*;import controllers.*;import model.*;

@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="QUIZZ_GUI_TEST",matches="true")
class ServerV2GuiTest {
 Stage stage;Timeline dialogs;Phase2Fixture fixture;Path clientDirectory;
 static <T>T fx(Callable<T> action)throws Exception{FutureTask<T> task=new FutureTask<>(action);Platform.runLater(task);return task.get(15,TimeUnit.SECONDS);}
 static void untilIo(Callable<Boolean> condition)throws Exception{long end=System.nanoTime()+15_000_000_000L;while(System.nanoTime()<end){if(condition.call())return;Thread.sleep(40);}throw new AssertionError("I/O condition timed out");}
 static void until(Callable<Boolean> condition)throws Exception{long deadline=System.nanoTime()+15_000_000_000L;while(System.nanoTime()<deadline){if(fx(condition))return;Thread.sleep(30);}throw new AssertionError("GUI condition timed out");}
 @Test void wholeGuiRoundTripResumesAfterWindowCloseAndTabNavigationKeepsListener()throws Exception {
  clientDirectory=Files.createTempDirectory("quizz-v2-gui-client-data-");fixture=Phase2Fixture.create();Platform.startup(()->Platform.setImplicitExit(false));Path result=Files.createTempFile("quizz-v2-gui-restore-",".txt");
  try {
   fx(()->{
    dialogs=new Timeline(new KeyFrame(Duration.millis(40),e->{for(Window window:List.copyOf(Window.getWindows()))if(window.getScene()!=null && window.getScene().getRoot() instanceof DialogPane pane){if(pane.lookup(".text-field") instanceof TextField reason)reason.setText("DEMO: xác minh rồi cho tiếp tục");var type=pane.getButtonTypes().contains(ButtonType.YES)?ButtonType.YES:ButtonType.OK;if(pane.lookupButton(type) instanceof Button b)b.fire();}}));dialogs.setCycleCount(Timeline.INDEFINITE);dialogs.play();
    stage=new Stage();new app.Main().start(stage);
    return null;
   });
   until(()->node("ComboBox_WorkSpace_StackPane") instanceof ComboBox<?> cb && !cb.getItems().isEmpty());
   fx(()->{
    @SuppressWarnings("unchecked")var picker=(ComboBox<Workspace>)node("ComboBox_WorkSpace_StackPane");picker.setValue(picker.getItems().stream().filter(w->w.getWorkspaceId()==fixture.workspace.getWorkspaceId()).findFirst().orElseThrow());text("tf_PIN_StackPane",fixture.pin);text("tf_ProctorName","DEMO giám thị");button("Vào workspace đã chọn").fire();return null;});
   until(()->node("mainbody")!=null && node("flowpane_mainbody")!=null);
   // Use the normal create form for guardrails and preserve subject-change behavior.
   FXMLLoader loader=new FXMLLoader(getClass().getResource("/ui/exam-management.fxml"));
   Object controller=fx(()->{AnchorPane view=loader.load();((AnchorPane)node("mainbody")).getChildren().setAll(view);new Screencontainer_controller().setAnchor(view);return loader.getController();});
   int before=new data.ExamDAO().getForWorkspace(fixture.workspace.getWorkspaceId()).size();
   fx(()->{call(controller,"btn_newExam_Hidden_ExamManagement");field(loader,"tf_ExamName_newExam_ExamManagement",TextField.class).setText("DEMO - Đề rỗng không lưu");combo(loader,"ComboBox_SubejctName_newExam_ExamManagement").getSelectionModel().selectFirst();call(controller,"btn_CreateExam_newExam_ExamManagement");return null;});assertEquals(before,new data.ExamDAO().getForWorkspace(fixture.workspace.getWorkspaceId()).size());
   fx(()->{call(controller,"btn_back_newExam_ExamManagement");var cards=field(loader,"flowpane_mainbody",FlowPane.class);
    cards.getChildren().get(0).lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals("Chi tiết")).map(n->(Button)n).findFirst().orElseThrow().fire();call(controller,"btn_hostExam_detailExam_ExamManagement");combo(loader,"ComboBox_Group_HostExam").getSelectionModel().selectFirst();field(loader,"tf_TimeLimit_HostExam",TextField.class).setText("3");return null;});
   int port;try(var socket=new java.net.ServerSocket(0)){port=socket.getLocalPort();}int actualPort=port;
   fx(()->{field(loader,"tf_Port_HostExam",TextField.class).setText(Integer.toString(actualPort));call(controller,"btn_StartTest_HostExam");return null;});
   until(()->node("startSession")!=null);until(()->((ComboBox<?>)node("sessionPicker")).getValue()!=null);
   int host=fx(()->(Integer)((ComboBox<?>)node("sessionPicker")).getValue());fx(()->{((Button)node("startSession")).fire();return null;});
   untilIo(()->ExamRuntime.get().engine.sessionInfo(host).path("sessionState").asText().equals("RUNNING"));
   runClient(port,host,"save-exit",result.toString());var saved=Files.readAllLines(result);long attempt=Long.parseLong(saved.get(0)),deadline=Long.parseLong(saved.get(1));
   until(()->{TableView<?> table=(TableView<?>)node("liveClients");return table!=null && table.getItems().size()==1;});
   var observed=ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host).get(0);assertEquals("127.0.0.1",observed.path("SourceIP").asText());assertTrue(observed.path("Score").isNull());
   // Move away and back through actual sidebar buttons; listener stays alive and same host is selected.
   Node previous=fx(()->((AnchorPane)node("mainbody")).getChildren().get(0));
   fx(()->{((Button)node("subject_screen_id")).fire();((Button)node("exam_screen_id")).fire();return null;});
   until(()->!node("mainbody").isDisabled() && ((AnchorPane)node("mainbody")).getChildren().get(0)!=previous);
   until(()->buttonOrNull("Ca thi / khôi phục")!=null);fx(()->{button("Ca thi / khôi phục").fire();return null;});
   until(()->node("liveClients")!=null && ((ComboBox<?>)node("sessionPicker")).getValue()!=null);
   Path ready=Files.createTempFile("quizz-v2-kick-ready-",".txt");Process kick=startClient(port,host,"kick",ready.toString());
   try {
    until(()->Files.size(ready)>0);untilIo(()->{var r=ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host);return !r.isEmpty() && r.get(0).path("Online").asBoolean();});
    fx(()->{((TableView<?>)node("liveClients")).getSelectionModel().selectFirst();((Button)node("suspendAttempt")).fire();return null;});
    assertTrue(kick.waitFor(30,TimeUnit.SECONDS));assertEquals(0,kick.exitValue(),new String(kick.getInputStream().readAllBytes()));
   }finally{kick.destroyForcibly();}
   untilIo(()->ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host).get(0).path("State").asText().equals("SUSPENDED"));
   long leaveBeforeResume=ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host).get(0).path("LeaveCount").asLong();assertTrue(leaveBeforeResume>0);
   fx(()->{((TableView<?>)node("liveClients")).getSelectionModel().selectFirst();((Button)node("allowResume")).fire();return null;});
   untilIo(()->ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host).get(0).path("State").asText().equals("ACTIVE"));
   runClient(port,host,"resume-submit",Long.toString(attempt),Long.toString(deadline));
   assertEquals(leaveBeforeResume,ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host).get(0).path("LeaveCount").asLong(),"Internal submit dialog must not create a leave warning");
   untilIo(()->{var rows=ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host);return rows.size()==1 && rows.get(0).path("State").asText().equals("SUBMITTED");});
   var rows=ExamRuntime.get().engine.monitor(Workspace_controller.unlockedAdmin,host);assertEquals(10,rows.get(0).path("Score").asDouble());assertEquals(1,new data.SubmissionDAO().getByHostExamID(host).size());
   var events=ExamRuntime.get().engine.auditLog(Workspace_controller.unlockedAdmin,host);
   assertTrue(events.stream().anyMatch(r->r.path("Detail").asText().contains("CLOSE_REQUEST")));
   assertTrue(events.stream().anyMatch(r->r.path("Detail").asText().contains("FULLSCREEN_EXIT")));
   for(String observation:List.of("FOCUS_LOST","FOCUS_GAINED","MINIMIZED","RESTORED","FULLSCREEN_ENTER","CLOSE_REQUEST"))
    assertTrue(events.stream().anyMatch(r->r.path("Detail").asText().contains(observation)),"Missing observed Stage event: "+observation);
   assertTrue(events.stream().filter(r->r.path("EventType").asText().equals("SUSPEND")).allMatch(r->r.path("Actor").asText().contains("DEMO giám thị")));
   ExamRuntime.get().engine.closeSession(Workspace_controller.unlockedAdmin,host);ExamRuntime.get().stopListener(Workspace_controller.unlockedAdmin,host);
   java.util.concurrent.atomic.AtomicReference<FXMLLoader> submissionsHolder=new java.util.concurrent.atomic.AtomicReference<>();
   fx(()->{FXMLLoader submissions=new FXMLLoader(getClass().getResource("/ui/exam-management.fxml"));Parent view=submissions.load();submissionsHolder.set(submissions);((AnchorPane)node("mainbody")).getChildren().setAll(view);Object c=submissions.getController();
    var cards=field(submissions,"flowpane_mainbody",FlowPane.class);cards.getChildren().get(0).lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals("Chi tiết")).map(n->(Button)n).findFirst().orElseThrow().fire();call(c,"btn_viewAllSubmission_detailExam_ExamManagement");return null;});
   until(()->((ComboBox<?>)submissionsHolder.get().getNamespace().get("ComboBox_HostExam_Submissions")).getItems().size()>1);
   fx(()->{FXMLLoader submissions=submissionsHolder.get();Object c=submissions.getController();
    @SuppressWarnings("unchecked")ComboBox<HostExam> picker=(ComboBox<HostExam>)submissions.getNamespace().get("ComboBox_HostExam_Submissions");picker.setValue(picker.getItems().stream().filter(h->h.getHostExamId()==host).findFirst().orElseThrow());
    return null;});
   until(()->!field(submissionsHolder.get(),"tableView_AllSubmiss_All",TableView.class).isDisabled() && field(submissionsHolder.get(),"tableView_AllSubmiss_All",TableView.class).getItems().size()==1);
   fx(()->{FXMLLoader submissions=submissionsHolder.get();Object c=submissions.getController();
    var table=field(submissions,"tableView_AllSubmiss_All",TableView.class);assertEquals(1,table.getItems().size());table.getSelectionModel().selectFirst();call(c,"btn_SubmissDetail_All");assertEquals(3,field(submissions,"tableView_SubDetail",TableView.class).getItems().size());return null;
   });
   System.out.println("GUI v2 verified: actual fullscreen/window events, durable resume, live socket IP, tab navigation, final result and correct session details.");
  }finally{ExamRuntime.shutdown();fx(()->{if(dialogs!=null)dialogs.stop();if(stage!=null)stage.hide();return null;});Platform.exit();}
 }
 void runClient(int port,int host,String mode,String...extra)throws Exception {
  Process child=startClient(port,host,mode,extra);try{assertTrue(child.waitFor(45,TimeUnit.SECONDS));assertEquals(0,child.exitValue(),new String(child.getInputStream().readAllBytes()));}finally{child.destroyForcibly();}
 }
 Process startClient(int port,int host,String mode,String...extra)throws Exception {
  Path client=Path.of("../QuizzClient").toAbsolutePath().normalize();List<String> args=new ArrayList<>(List.of("java","-Dquizz.client.dataDir="+clientDirectory,"-cp",client.resolve("target/test-classes")+File.pathSeparator+client.resolve("bin/QuizzClient.jar"),"integration.ClientV2GuiProbe",Integer.toString(port),Integer.toString(host),mode));args.addAll(List.of(extra));
  var builder=new ProcessBuilder(args).redirectErrorStream(true);builder.environment().put("QUIZZ_PROBE_PASSWORD",fixture.password);builder.environment().put("QUIZZ_PROBE_STUDENT",fixture.student.getStudentId());return builder.start();
 }
 Node node(String id){return stage.getScene().lookup("#"+id);}void text(String id,String text){((TextField)node(id)).setText(text);}
 Button buttonOrNull(String text){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(text)).map(n->(Button)n).findFirst().orElse(null);}
 Button button(String text){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(text)).map(n->(Button)n).findFirst().orElseThrow();}
 static <T>T field(FXMLLoader loader,String id,Class<T> type){return type.cast(loader.getNamespace().get(id));}
 static ComboBox<?> combo(FXMLLoader loader,String id){return field(loader,id,ComboBox.class);}
 void call(Object controller,String method)throws Exception{var m=controller.getClass().getDeclaredMethod(method,ActionEvent.class);m.setAccessible(true);m.invoke(controller,new ActionEvent(stage.getScene().getRoot(),stage.getScene().getRoot()));}
}

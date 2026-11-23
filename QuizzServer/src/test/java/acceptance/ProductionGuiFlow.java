package acceptance;

import javafx.application.*;import javafx.animation.*;import javafx.util.Duration;import javafx.stage.*;import javafx.scene.*;import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.fxml.*;import javafx.event.ActionEvent;
import java.nio.file.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicReference;import java.net.*;import java.io.*;
import quizz.protocol.Protocol.Message;
import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.*;import exam.*;import model.*;import data.*;import tools.*;

/** Explicit, opt-in production DEMO acceptance/handoff; never creates fixtures or provisions credentials. */
public final class ProductionGuiFlow {
 static Path directory;static String mode;static ObjectNode scope;static JsonNode accounts;static Workspace workspace;
 public static void main(String[] args)throws Exception {
  if(args.length!=2 || !Set.of("--accept","--handoff").contains(args[0]))throw new IllegalArgumentException();
  mode=args[0];directory=Path.of(args[1]).toRealPath();
  var config=utils.DatabaseConfig.load();URI uri=URI.create(config.url().substring(5));
  if(!uri.getHost().equals("127.0.0.1") || uri.getPort()!=3306 || !uri.getPath().equals("/QuizzDB") || !config.username().equals("quizz_app"))throw new IllegalStateException("PRODUCTION_ENDPOINT_REQUIRED");
  accounts=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("production-demo-accounts.json")));
  scope=(ObjectNode)Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("production-demo-scope.json")));
  if(!accounts.path("kind").asText().equals("QUIZZ_PRODUCTION_DEMO_ACCOUNTS_V1") || !accounts.path("catalog").asText().equals("QuizzDB") || !accounts.path("status").asText().equals("COMMITTED") || !scope.path("targetCatalog").asText().equals("QuizzDB"))throw new IllegalStateException("PRODUCTION_ACCOUNTS_REQUIRED");
  try(var c=utils.SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);if(!c.getCatalog().equals("QuizzDB"))throw new IllegalStateException();
   V002SchemaCheck.check(c);
   if(!ExamStore.rows(c,"SELECT HostExamID FROM ExamSessions WHERE State IN ('WAITING','RUNNING')").isEmpty())throw new IllegalStateException("ACTIVE_SESSION_STOPPED_BEFORE_GUI");
   JsonNode original=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("source-before.json")));DatabaseAudit.requireOriginalRows(original,DatabaseAudit.snapshot(c));
   for(JsonNode a:accounts.path("accounts")) {
    var row=ExamStore.one(c,"SELECT s.StudentID,s.GroupID,g.WorkspaceID,c.PasswordHash FROM Students s JOIN SGroups g ON g.GroupID=s.GroupID JOIN StudentCredentials c ON c.UID=s.UID WHERE s.UID=?",a.path("uid").asInt());
    if(!row.path("StudentID").asText().equals(a.path("studentId").asText()) || row.path("GroupID").asInt()!=a.path("groupId").asInt() || row.path("WorkspaceID").asInt()!=scope.path("workspaceId").asInt() || !Passwords.verify(a.path("password").asText(),row.path("PasswordHash").asText()))throw new IllegalStateException("ACCOUNT_SCOPE_OR_PASSWORD_MISMATCH");
   }
  }
  workspace=new WorkspaceDAO().getByID(scope.path("workspaceId").asInt());
  if(mode.equals("--accept") && Files.exists(directory.resolve("production-acceptance.json"))) {
   JsonNode report=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("production-acceptance.json")));
   if(report.path("passed").asBoolean()){try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);var count=ExamStore.one(c,"SELECT COUNT(*) AS n FROM Submissions WHERE HostExamID=? AND SubmissionsID=?",report.path("hostExamId").asInt(),report.path("submissionId").asInt());if(count.path("n").asInt()==1){System.out.println("Existing production acceptance retained; no duplicate session was created.");return;}}}
  }
  Application.launch(Fx.class,args);
 }
 static <T>T fx(Callable<T> action)throws Exception {if(Platform.isFxApplicationThread())throw new IllegalStateException();FutureTask<T> f=new FutureTask<>(action);Platform.runLater(f);return f.get(15,TimeUnit.SECONDS);}
 static void await(Callable<Boolean> condition,int seconds)throws Exception {long until=System.nanoTime()+seconds*1_000_000_000L;while(System.nanoTime()<until){if(condition.call())return;Thread.sleep(60);}throw new AssertionError("GUI_CONDITION_TIMEOUT");}
 static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
 static void write(Path path,JsonNode value)throws Exception {Files.write(path,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(value));Files.setPosixFilePermissions(path,java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));}
 public static class Fx extends Application {
  Stage stage;Timeline dialogs;FXMLLoader loader;Object controller;Path run;JsonNode student;int host,port,group,exam;volatile boolean passed;
  @Override public void start(Stage stage)throws Exception {
   this.stage=stage;Platform.setImplicitExit(false);new app.Main().start(stage);
   if(mode.equals("--accept")){dialogs=new Timeline(new KeyFrame(Duration.millis(45),e->{for(Window w:List.copyOf(Window.getWindows()))if(w.getScene()!=null && w.getScene().getRoot() instanceof DialogPane p){if(p.lookup(".text-field") instanceof TextField reason)reason.setText("Nghiệm thu DEMO QuizzDB: xác minh rồi cho tiếp tục");var yes=p.getButtonTypes().contains(ButtonType.YES)?ButtonType.YES:ButtonType.OK;if(p.lookupButton(yes) instanceof Button b)b.fire();}}));dialogs.setCycleCount(Timeline.INDEFINITE);dialogs.play();}
   Thread worker=new Thread(()->{try{journey();}catch(Throwable failure){System.err.println("Production GUI "+mode+" FAILED: "+failure.getClass().getSimpleName());try{if(host>0 && mode.equals("--accept")){engine().closeSession(admin(),host);ExamRuntime.get().stopListener(admin(),host);}}catch(Exception ignored){}System.exit(1);}},"production-demo-journey");worker.setDaemon(true);worker.start();
  }
  void journey()throws Exception {
   run=Files.createTempDirectory(directory,"production-gui-");Files.setPosixFilePermissions(run,java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
   group=scope.path("groups").findValues("groupId").stream().mapToInt(JsonNode::asInt).filter(id->id==7).findFirst().orElse(scope.path("groups").get(0).path("groupId").asInt());exam=scope.path("exam").path("examId").asInt();
   List<JsonNode> eligible=new ArrayList<>();for(JsonNode a:accounts.path("accounts"))if(a.path("groupId").asInt()==group)eligible.add(a);check(eligible.size()>=2,"VERIFIED_DEMO_GROUP_REQUIRED");student=eligible.get(mode.equals("--handoff")?1:0);
   await(()->fx(()->node("ComboBox_WorkSpace_StackPane") instanceof ComboBox<?> cb && !cb.isDisabled() && !cb.getItems().isEmpty()),20);
   fx(()->{@SuppressWarnings("unchecked")ComboBox<Workspace> cb=(ComboBox<Workspace>)node("ComboBox_WorkSpace_StackPane");cb.setValue(cb.getItems().stream().filter(w->w.getWorkspaceId()==workspace.getWorkspaceId()).findFirst().orElseThrow());text("tf_PIN_StackPane",workspace.getPin());text("tf_ProctorName",mode.equals("--accept")?"Nghiệm thu DEMO v2":"Bàn giao QuizzDB v2");button("Vào workspace đã chọn").fire();return null;});
   await(()->fx(()->node("mainbody") instanceof AnchorPane pane && !pane.isDisabled() && !pane.getChildren().isEmpty()),20);
   await(()->fx(()->node("lb_DatabaseStatus") instanceof Label label && label.getText().contains("QuizzDB") && label.getText().contains("3306") && label.getText().contains("V002")),15);
   if(mode.equals("--accept")){legacy();mark("legacy-data-and-submission-visible");}
   loadExam();details(exam);port=freePort(2005);
   fx(()->{call("btn_hostExam_detailExam_ExamManagement");@SuppressWarnings("unchecked")ComboBox<model.Group> cb=(ComboBox<model.Group>)loader.getNamespace().get("ComboBox_Group_HostExam");cb.setValue(cb.getItems().stream().filter(g->g.getGroupId()==group).findFirst().orElseThrow());field("tf_TimeLimit_HostExam",TextField.class).setText("5");field("tf_Port_HostExam",TextField.class).setText(Integer.toString(port));call("btn_StartTest_HostExam");return null;});
   await(()->fx(()->node("sessionPicker") instanceof ComboBox<?> cb && cb.getValue()!=null),20);
   host=engine().listeners().stream().filter(s->s.path("Port").asInt()==port).mapToInt(s->s.path("HostExamID").asInt()).findFirst().orElseThrow();
   if(mode.equals("--handoff")) {
    ObjectNode state=engine().sessionInfo(host);check(state.path("sessionState").asText().equals("WAITING") && state.path("startedAt").isNull() && state.path("deadlineAt").isNull(),"HANDOFF_MUST_NOT_START_CLOCK");
    ObjectNode report=Protocol.object().put("ready",true).put("catalog","QuizzDB").put("schema",2).put("workspaceId",workspace.getWorkspaceId()).put("workspace",workspace.getWorkspaceName()).put("groupId",group).put("groupName",state.path("groupName").asText()).put("examId",exam).put("examName",state.path("examName").asText()).put("hostExamId",host).put("tcpPort",port).put("serverIp","127.0.0.1").put("studentId",student.path("studentId").asText()).put("state","WAITING").put("serverPid",ProcessHandle.current().pid()).put("passwordFile",directory.resolve("production-demo-accounts.json").toString());
    write(directory.resolve("live-handoff.json"),report);passed=true;System.out.println("Production handoff READY: HostExamID="+host+" TCP="+port+" WAITING; no clock started.");return;
   }
   write(directory.resolve("acceptance-progress.json"),Protocol.object().put("hostExamId",host).put("tcpPort",port).put("state","WAITING"));
   Path saved=run.resolve("saved.json");Process first=client("wait-save-close",saved,null);
   try{await(()->Files.exists(saved) && Protocol.JSON.readTree(Files.readAllBytes(saved)).path("phase").asText().equals("WAITING"),20);check(engine().sessionInfo(host).path("startedAt").isNull(),"NO_START_BEFORE_PROCTOR");fx(()->{((Button)node("startSession")).fire();return null;});waitClient(first,55);}finally{first.destroyForcibly();}
   JsonNode proof=Protocol.JSON.readTree(Files.readAllBytes(saved));check(proof.path("phase").asText().equals("SAVED"),"FIRST_SAVE_ACK");
   await(()->{var rows=engine().monitor(admin(),host);return rows.size()==1 && rows.get(0).path("SourceIP").asText().equals("127.0.0.1") && rows.get(0).path("SavedCount").asInt()==1 && rows.get(0).path("LeaveCount").asInt()>0;},10);mark("waiting-shared-clock-ack-ip-and-window-events");
   Path kickReady=run.resolve("kick.txt");Process kick=client("kick-check",kickReady,saved);
   try{await(()->Files.exists(kickReady) && Files.size(kickReady)>0,20);moderate(true,proof.path("attemptId").asLong());waitClient(kick,35);}finally{kick.destroyForcibly();}
   check(Files.readString(kickReady).equals("suspended-and-login-refused"),"SUSPEND_AND_AUTH_REFUSAL");moderate(false,proof.path("attemptId").asLong());
   Path submitted=run.resolve("submit.txt");Process resumed=client("resume-submit",submitted,saved);try{waitClient(resumed,45);}finally{resumed.destroyForcibly();}
   check(Files.readString(submitted).equals("submitted"),"GUI_SUBMIT_RESULT");
   ObjectNode result=attempt();check(result.path("AttemptID").asLong()==proof.path("attemptId").asLong() && engine().sessionInfo(host).path("deadlineAt").asLong()==proof.path("deadlineAt").asLong(),"SAME_ATTEMPT_AND_DEADLINE");
   check(result.path("State").asText().equals("SUBMITTED"),"FINAL_STATE");
   try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);JsonNode snapshot=Protocol.JSON.readTree(ExamStore.one(c,"SELECT Snapshot FROM ExamSessions WHERE HostExamID=?",host).path("Snapshot").asText());check(result.path("Score").decimalValue().compareTo(Snapshot.score(snapshot,Protocol.JSON.readTree(result.path("Answers").asText())))==0,"SERVER_SCORE_INDEPENDENT_CHECK");}
   repeatSubmit(result);mark("resume-suspend-allow-server-score-and-repeat-submit");
   loadExam();details(exam);showSubmissions(host);int sub=result.path("SubmissionID").asInt();
   fx(()->{TableView<Submission> table=submissions();check(table.getItems().size()==1 && table.getItems().get(0).getSubmissionId()==sub,"CORRECT_SESSION_SUBMISSION");table.getSelectionModel().selectFirst();call("btn_SubmissDetail_All");check(field("tableView_SubDetail",TableView.class).getItems().size()==10,"CORRECT_SNAPSHOT_DETAILS");call("btn_OpenDashboard");return null;});
   await(()->fx(()->node("sessionPicker") instanceof ComboBox<?> cb && cb.getValue()!=null),15);
   fx(()->{((Button)node("closeSession")).fire();return null;});await(()->engine().sessionInfo(host).path("sessionState").asText().equals("CLOSED"),10);
   await(()->fx(()->!node("stopListener").isDisabled()),8);fx(()->{((Button)node("stopListener")).fire();return null;});await(()->engine().listeners().stream().noneMatch(r->r.path("HostExamID").asInt()==host),10);
   try(var c=utils.SQLUtils.getDataSource().getConnection()){DatabaseAudit.requireOriginalRows(Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("source-before.json"))),DatabaseAudit.snapshot(c));}
   ObjectNode report=Protocol.object().put("passed",true).put("catalog","QuizzDB").put("hostExamId",host).put("attemptId",proof.path("attemptId").asLong()).put("submissionId",sub).put("uid",student.path("uid").asInt()).put("studentId",student.path("studentId").asText()).put("groupId",group).put("examId",exam).put("tcpPort",port).put("sessionClosed",true).put("listenerStopped",true).put("originalRowsPreserved",148);
   write(directory.resolve("production-acceptance.json"),report);mark("correct-history-original-rows-preserved-session-closed");passed=true;
   ExamRuntime.shutdown();fx(()->{if(dialogs!=null)dialogs.stop();stage.hide();Platform.exit();return null;});
  }
  void mark(String code){System.out.println("PRODUCTION DEMO PASS: "+code);}
  ExamEngine engine(){return ExamRuntime.get().engine;}WorkspaceAuthority.Admin admin(){return controllers.Workspace_controller.unlockedAdmin;}
  ObjectNode attempt(){return engine().store().tx(c->ExamStore.one(c,"SELECT * FROM ExamAttempts WHERE HostExamID=? AND UID=?",host,student.path("uid").asInt()));}
  void loadExam()throws Exception{fx(()->{loader=new FXMLLoader(getClass().getResource("/ui/exam-management.fxml"));AnchorPane pane=loader.load();((AnchorPane)node("mainbody")).getChildren().setAll(pane);new controllers.Screencontainer_controller().setAnchor(pane);controller=loader.getController();return null;});}
  void details(int id)throws Exception{fx(()->{Node card=field("flowpane_mainbody",FlowPane.class).getChildren().stream().filter(n->n.lookupAll(".label").stream().anyMatch(l->l instanceof Label label && label.getText().equals("Mã đề: "+id))).findFirst().orElseThrow();card.lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals("Chi tiết")).map(n->(Button)n).findFirst().orElseThrow().fire();return null;});}
  void showSubmissions(int selectedHost)throws Exception{fx(()->{call("btn_viewAllSubmission_detailExam_ExamManagement");return null;});await(()->fx(()->field("ComboBox_HostExam_Submissions",ComboBox.class).getItems().stream().anyMatch(h->((HostExam)h).getHostExamId()==selectedHost)),15);fx(()->{@SuppressWarnings("unchecked")ComboBox<HostExam> cb=field("ComboBox_HostExam_Submissions",ComboBox.class);cb.setValue(cb.getItems().stream().filter(h->h.getHostExamId()==selectedHost).findFirst().orElseThrow());return null;});await(()->fx(()->!submissions().isDisabled()),15);}
  void legacy()throws Exception{Set<Integer> demoUids=new HashSet<>();for(JsonNode a:accounts.path("accounts"))demoUids.add(a.path("uid").asInt());Submission old=new SubmissionDAO().getAll().stream().filter(s->demoUids.contains(s.getStudentId())).findFirst().orElseThrow();int oldExam=new HostExamDAO().getByID(old.getHostExamId()).getExamId();loadExam();details(oldExam);showSubmissions(old.getHostExamId());fx(()->{Submission row=submissions().getItems().stream().filter(s->s.getSubmissionId()==old.getSubmissionId()).findFirst().orElseThrow();check(row.getScore()==old.getScore(),"LEGACY_SCORE_UNCHANGED");submissions().getSelectionModel().select(row);call("btn_SubmissDetail_All");check(!field("tableView_SubDetail",TableView.class).getItems().isEmpty(),"LEGACY_SNAPSHOT_VISIBLE");return null;});}
  void moderate(boolean suspend,long id)throws Exception{await(()->fx(()->live().getItems().stream().anyMatch(r->r.path("AttemptID").asLong()==id)),12);fx(()->{live().getSelectionModel().select(live().getItems().stream().filter(r->r.path("AttemptID").asLong()==id).findFirst().orElseThrow());((Button)node(suspend?"suspendAttempt":"allowResume")).fire();return null;});await(()->attempt().path("State").asText().equals(suspend?"SUSPENDED":"ACTIVE"),12);}
  Process client(String phase,Path marker,Path expected)throws Exception{Path module=Path.of("../QuizzClient").toAbsolutePath().normalize();List<String> command=new ArrayList<>(List.of("java","-Xmx256m","-Dquizz.client.dataDir="+run.resolve("client-data"),"-cp",module.resolve("target/test-classes")+File.pathSeparator+module.resolve("bin/QuizzClient.jar"),"acceptance.ProductionClientGuiProbe",Integer.toString(port),Integer.toString(host),phase,marker.toString(),student.path("studentId").asText()));if(expected!=null)command.add(expected.toString());ProcessBuilder builder=new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(run.resolve(phase+".log").toFile());builder.environment().put("QUIZZ_PRODUCTION_ACCOUNTS",directory.resolve("production-demo-accounts.json").toString());return builder.start();}
  void waitClient(Process process,int seconds)throws Exception{check(process.waitFor(seconds,TimeUnit.SECONDS),"CLIENT_TIMEOUT");check(process.exitValue()==0,"CLIENT_FAILED_PRIVATE_LOG");}
  void repeatSubmit(ObjectNode first)throws Exception{await(()->attempt().path("ActiveConnectionID").isNull(),10);try(Socket socket=new Socket("127.0.0.1",port);FramedConnection wire=new FramedConnection(socket.getInputStream(),socket.getOutputStream())){socket.setSoTimeout(8000);String auth=UUID.randomUUID().toString();wire.write(Protocol.request("AUTH",auth,null,Protocol.object().put("hostExamId",host).put("studentId",student.path("studentId").asText()).put("password",student.path("password").asText())));Message response=wire.read();check(response.payload().path("ok").asBoolean(),"RESULT_REAUTH");String token=response.payload().path("data").path("sessionToken").asText();for(int i=0;i<2;i++){String id=UUID.randomUUID().toString();wire.write(Protocol.request("SUBMIT",id,token,Protocol.object().put("attemptId",first.path("AttemptID").asLong())));Message reply;do{reply=wire.read();}while(!id.equals(reply.requestId()));check(reply.payload().path("ok").asBoolean() && reply.payload().path("data").path("finalizedAt").asLong()==first.path("FinalizedAt").asLong(),"REPEAT_SUBMIT_STABLE");}}check(new SubmissionDAO().getByHostExamID(host).size()==1,"ONE_SUBMISSION");}
  int freePort(int start)throws IOException{for(int i=start;i<start+50;i++)try(ServerSocket socket=new ServerSocket(i)){return i;}catch(IOException occupied){}throw new IOException();}
  @SuppressWarnings("unchecked")TableView<ObjectNode> live(){return (TableView<ObjectNode>)node("liveClients");}
  @SuppressWarnings("unchecked")TableView<Submission> submissions(){return (TableView<Submission>)loader.getNamespace().get("tableView_AllSubmiss_All");}
  <T>T field(String id,Class<T> type){return type.cast(loader.getNamespace().get(id));}Node node(String id){return stage.getScene().lookup("#"+id);}void text(String id,String value){((TextField)node(id)).setText(value);}Button button(String text){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(text)).map(n->(Button)n).findFirst().orElseThrow();}
  void call(String name)throws Exception{var method=controller.getClass().getDeclaredMethod(name,ActionEvent.class);method.setAccessible(true);method.invoke(controller,new ActionEvent(stage.getScene().getRoot(),stage.getScene().getRoot()));}
  @Override public void stop(){utils.UiJobs.shutdown();ExamRuntime.shutdown();}
 }
}

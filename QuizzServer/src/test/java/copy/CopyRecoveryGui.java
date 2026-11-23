package copy;
import javafx.application.*;import javafx.stage.*;import javafx.scene.*;import javafx.scene.control.*;import javafx.scene.layout.*;
import java.nio.file.*;import java.util.*;import java.net.*;import java.util.concurrent.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.*;import exam.*;import data.*;import model.*;
/** A separate COPY JVM verifies recovery; SQL/socket work stays on its worker, UI on FX. */
public class CopyRecoveryGui {
 public static void main(String[] args)throws Exception{
  JsonNode scope=Protocol.JSON.readTree(Files.readAllBytes(Path.of(args[0]).resolve("demo-scope.json")));
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);if(!c.getCatalog().startsWith("QuizzCopy_") || !c.getCatalog().equals(scope.path("targetCatalog").asText()))throw new IllegalStateException("COPY_REQUIRED_BEFORE_GUI");}
  Application.launch(Fx.class,args);
 }
 static <T>T fx(Callable<T> work)throws Exception{FutureTask<T> task=new FutureTask<>(work);Platform.runLater(task);return task.get(10,TimeUnit.SECONDS);}
 static void until(Callable<Boolean> work)throws Exception{long end=System.nanoTime()+15_000_000_000L;while(System.nanoTime()<end){if(work.call())return;Thread.sleep(70);}throw new AssertionError();}
 public static class Fx extends Application {
  Stage stage;
  public void start(Stage stage)throws Exception{this.stage=stage;new app.Main().start(stage);new Thread(()->{try{verify();}catch(Throwable e){System.err.println("COPY restart GUI failed: "+e.getClass().getSimpleName());System.exit(1);}},"copy-recovery-proof").start();}
  void verify()throws Exception {
   var args=getParameters().getRaw();Path dir=Path.of(args.get(0)),output=Path.of(args.get(2));JsonNode expected=Protocol.JSON.readTree(Files.readAllBytes(Path.of(args.get(1)))),scope=Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("demo-scope.json")));
   try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);if(!c.getCatalog().equals(scope.path("targetCatalog").asText()) || !c.getCatalog().startsWith("QuizzCopy_"))throw new IllegalStateException();}
   Workspace workspace=new WorkspaceDAO().getByID(scope.path("workspaceId").asInt());
   until(()->fx(()->node("ComboBox_WorkSpace_StackPane") instanceof ComboBox<?> cb && !cb.isDisabled() && !cb.getItems().isEmpty()));
   fx(()->{@SuppressWarnings("unchecked")ComboBox<Workspace> cb=(ComboBox<Workspace>)node("ComboBox_WorkSpace_StackPane");cb.setValue(cb.getItems().stream().filter(w->w.getWorkspaceId()==workspace.getWorkspaceId()).findFirst().orElseThrow());((TextField)node("tf_PIN_StackPane")).setText(workspace.getPin());((TextField)node("tf_ProctorName")).setText("Kiểm chứng khôi phục bản sao");button("Vào workspace đã chọn").fire();return null;});
   until(()->fx(()->node("mainbody") instanceof AnchorPane pane && !pane.isDisabled() && !pane.getChildren().isEmpty()));fx(()->{button("Ca thi / khôi phục").fire();return null;});until(()->fx(()->node("sessionPicker") instanceof ComboBox<?> cb && cb.getValue()!=null));
   var engine=ExamRuntime.get().engine;
   for(JsonNode proof:expected){ObjectNode actual=engine.store().tx(c->ExamStore.one(c,"SELECT AttemptID,State,Score,SubmissionID FROM ExamAttempts WHERE HostExamID=? AND UID=?",proof.path("hostExamId").asInt(),proof.path("uid").asInt()));if(actual.path("AttemptID").asLong()!=proof.path("attemptId").asLong() || !actual.path("State").asText().equals(proof.path("state").asText()) || actual.path("Score").isNull()!=proof.path("score").isNull() || (!actual.path("Score").isNull() && actual.path("Score").decimalValue().compareTo(proof.path("score").decimalValue())!=0))throw new AssertionError();long count=new SubmissionDAO().getByHostExamID(proof.path("hostExamId").asInt()).stream().filter(s->s.getStudentId()==proof.path("uid").asInt()).count();if(count!=(proof.path("state").asText().equals("SUSPENDED")?0:1))throw new AssertionError();}
   int last=expected.get(expected.size()-1).path("hostExamId").asInt();long id=expected.get(expected.size()-1).path("attemptId").asLong();
   fx(()->{@SuppressWarnings("unchecked")ComboBox<Integer> cb=(ComboBox<Integer>)node("sessionPicker");cb.setValue(last);return null;});until(()->fx(()->{@SuppressWarnings("unchecked")TableView<ObjectNode> table=(TableView<ObjectNode>)node("liveClients");for(ObjectNode row:table.getItems())if(row.path("AttemptID").asLong()==id){String state="",score="";for(var col:table.getColumns()){if(col.getText().equals("Trạng thái bài"))state=String.valueOf(col.getCellData(row));if(col.getText().equals("Điểm /10"))score=String.valueOf(col.getCellData(row));}return state.contains("quá hạn") && score.equals("Chưa chấm");}return false;}));
   JsonNode first=expected.get(0),account=null;for(JsonNode a:Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("copy-demo-accounts.json"))).path("accounts"))if(a.path("uid").asInt()==first.path("uid").asInt())account=a;if(account==null)throw new AssertionError();
   int port=engine.sessionInfo(first.path("hostExamId").asInt()).path("port").asInt();try(Socket socket=new Socket("127.0.0.1",port);var frame=new FramedConnection(socket.getInputStream(),socket.getOutputStream())){socket.setSoTimeout(5000);frame.write(Protocol.request("AUTH",UUID.randomUUID().toString(),null,Protocol.object().put("hostExamId",first.path("hostExamId").asInt()).put("studentId",account.path("studentId").asText()).put("password",account.path("password").asText())));var response=frame.read();if(!response.payload().path("ok").asBoolean() || response.payload().path("data").path("attemptId").asLong()!=first.path("attemptId").asLong() || !response.payload().path("data").path("attemptState").asText().equals(first.path("state").asText()))throw new AssertionError();}
   Files.writeString(output,Protocol.object().put("passed",true).put("results",expected.size()).put("overdueSuspendedUngraded",true).put("actualListenerReauthentication",true).toString());Files.setPosixFilePermissions(output,java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));System.out.println("COPY Server GUI/runtime restarted: results unchanged, no duplicate, overdue suspension stays ungraded.");
  }
  Node node(String id){return stage.getScene().lookup("#"+id);}Button button(String label){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(label)).map(n->(Button)n).findFirst().orElseThrow();}
 }
}

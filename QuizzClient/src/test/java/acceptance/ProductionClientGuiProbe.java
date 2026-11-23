package acceptance;

import javafx.application.*;import javafx.animation.*;import javafx.stage.*;import javafx.scene.*;import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.util.Duration;
import controller.Connect_Server;import services.*;import quizz.protocol.Protocol;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import java.nio.file.*;import java.util.*;

/** Uses only a verified PRODUCTION account file. Never prints credentials, answer keys or domain rows. */
public class ProductionClientGuiProbe {
 public static void main(String[] args){Application.launch(Fx.class,args);}
 public static class Fx extends Application {
  Stage stage;Timeline timer;String mode,password,student;Path marker;JsonNode expected;int step;long limit;
  @Override public void start(Stage stage){try{
   this.stage=stage;var a=getParameters().getRaw();mode=a.get(2);marker=Path.of(a.get(3));student=a.get(4);
   JsonNode secrets=Protocol.JSON.readTree(Files.readAllBytes(Path.of(System.getenv("QUIZZ_PRODUCTION_ACCOUNTS"))));if(!secrets.path("status").asText().equals("COMMITTED") || !secrets.path("catalog").asText().equals("QuizzDB") || !secrets.path("kind").asText().equals("QUIZZ_PRODUCTION_DEMO_ACCOUNTS_V1"))throw new IllegalStateException();
   for(JsonNode account:secrets.path("accounts"))if(account.path("studentId").asText().equals(student))password=account.path("password").asText();if(password==null)throw new IllegalStateException();
   if(!mode.equals("wait-save-close"))expected=Protocol.JSON.readTree(Files.readAllBytes(Path.of(a.get(5))));
   new application.Main().start(stage);stage.getScene().getRoot().applyCss();stage.getScene().getRoot().layout();
   text("tf_StudentID_Connect",student);text("tf_IPAdresss_Connect","127.0.0.1");text("tf_Port_Connect",a.get(0));text("tf_HostExamID_Connect",a.get(1));login();
   limit=System.nanoTime()+50_000_000_000L;timer=new Timeline(new KeyFrame(Duration.millis(60),e->{try{tick();}catch(Throwable failure){fail(failure);}}));timer.setCycleCount(Timeline.INDEFINITE);timer.play();
  }catch(Throwable failure){fail(failure);}}
  void login(){text("pf_Password_Connect",password);((CheckBox)node("cb_ObservationConsent")).setSelected(true);button("Xác thực / tiếp tục bài").fire();}
  void tick()throws Exception {
   if(System.nanoTime()>limit)throw new AssertionError();
   for(Window w:List.copyOf(Window.getWindows()))if(w.getScene()!=null && w.getScene().getRoot() instanceof DialogPane p){var t=p.getButtonTypes().contains(ButtonType.YES)?ButtonType.YES:ButtonType.OK;if(p.lookupButton(t) instanceof Button b)b.fire();}
   if(step==0 && mode.equals("wait-save-close") && Connect_Server.client!=null && Connect_Server.client.state()!=null && Connect_Server.client.state().path("sessionState").asText().equals("WAITING") && node("FlowPane_Question")!=null){
    if(((FlowPane)node("FlowPane_Question")).getChildren().size()!=0 || stage.isFullScreen())throw new AssertionError();
    Files.writeString(marker,Protocol.object().put("phase","WAITING").put("attemptId",Connect_Server.client.state().path("attemptId").asLong()).toString());step=1;
   }
   if((step==0 || step==1) && node("VBox_Answer") instanceof VBox answers && answers.getChildren().size()==5 && stage.isFullScreen()) {
    JsonNode state=Connect_Server.client.state();if(state.path("questions").size()!=10)throw new AssertionError();
    if(mode.equals("wait-save-close")){((RadioButton)answers.getChildren().get(0)).fire();step=2;}
    else {
     if(state.path("attemptId").asLong()!=expected.path("attemptId").asLong() || state.path("deadlineAt").asLong()!=expected.path("deadlineAt").asLong() || !state.path("answers").equals(expected.path("answers")))throw new AssertionError();
     if(!((RadioButton)answers.getChildren().get(0)).isSelected())throw new AssertionError();
     if(mode.equals("kick-check")){Files.writeString(marker,"ready");step=20;}
     else {step=9;PauseTransition wait=new PauseTransition(Duration.millis(900));wait.setOnFinished(e->step=10);wait.play();}
    }
   }
   else if(step==2 && Connect_Server.client.pendingSaves()==0 && Connect_Server.client.state().path("answers").size()==1) {
    ObjectNode state=Connect_Server.client.state();ObjectNode proof=Protocol.object().put("phase","SAVED").put("attemptId",state.path("attemptId").asLong()).put("deadlineAt",state.path("deadlineAt").asLong()).put("revision",state.path("revision").asLong());proof.set("answers",state.path("answers"));Files.writeString(marker,proof.toString());step=3;
    PauseTransition wait=new PauseTransition(Duration.millis(1000));wait.setOnFinished(e->{stage.setFullScreen(false);stage.setIconified(true);
     PauseTransition back=new PauseTransition(Duration.millis(650));back.setOnFinished(b->{stage.setIconified(false);stage.requestFocus();stage.setFullScreen(true);
      PauseTransition close=new PauseTransition(Duration.millis(700));close.setOnFinished(c->Platform.runLater(()->stage.fireEvent(new WindowEvent(stage,WindowEvent.WINDOW_CLOSE_REQUEST))));close.play();});back.play();});wait.play();
   }
   else if(step==10) {
    FlowPane questions=(FlowPane)node("FlowPane_Question");for(int i=1;i<questions.getChildren().size();i++){((Button)questions.getChildren().get(i)).fire();((RadioButton)((VBox)node("VBox_Answer")).getChildren().get(i%4)).fire();}step=11;
   }
   else if(step==11 && Connect_Server.client.pendingSaves()==0 && Connect_Server.client.state().path("answers").size()==10){step=12;Platform.runLater(()->button("Nộp bài").fire());}
   else if(step==12 && Connect_Server.client.state().path("attemptState").asText().equals("SUBMITTED") && ((Label)node("lb_ResultStatus")).getText().contains("Server đã xác nhận")) {
    if(Connect_Server.client.state().path("score").isNull())throw new AssertionError();Files.writeString(marker,"submitted");done();
   }
   else if(step==20 && Connect_Server.client.state().path("attemptState").asText().equals("SUSPENDED") && ((Label)node("lb_ResultStatus")).getText().contains("đình chỉ")) {
    if(!((Label)node("lb_ScoreStudent")).getText().contains("Chưa chấm"))throw new AssertionError();button("Về đăng nhập / khôi phục").fire();step=21;
   }
   else if(step==21 && node("pf_Password_Connect")!=null){login();step=22;}
   else if(step==22 && ((Label)node("lb_ConnectStatus")).getText().contains("đình chỉ")){Files.writeString(marker,"suspended-and-login-refused");done();}
  }
  void done(){timer.stop();System.out.println("PRODUCTION Client GUI step passed: "+mode);if(Connect_Server.client!=null)Connect_Server.client.leaveGracefully().whenComplete((v,e)->Platform.runLater(Platform::exit));else Platform.exit();}
  void fail(Throwable e){System.err.println("PRODUCTION Client GUI failed: "+mode+" step="+step+" class="+e.getClass().getSimpleName());System.exit(1);}
  Node node(String id){return stage.getScene().lookup("#"+id);}void text(String id,String value){((TextField)node(id)).setText(value);}
  Button button(String value){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(value)).map(n->(Button)n).findFirst().orElseThrow();}
 }
}

package integration;

import javafx.application.*;import javafx.animation.*;import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.stage.*;import javafx.util.Duration;
import java.util.*;import java.nio.file.*;import com.fasterxml.jackson.databind.node.ObjectNode;import services.*;import controller.Connect_Server;

/** Drives the normal GUI; no credentials are printed, stored in Git or passed as arguments. */
public class ClientV2GuiProbe {
 public static void main(String[] args){Application.launch(Fx.class,args);}
 public static class Fx extends Application {
  Stage stage;String mode;Timeline timer;long deadline;int step;boolean fullscreenObserved;long attempt,serverDeadline;int q;
  @Override public void start(Stage stage)throws Exception {
   this.stage=stage;var args=getParameters().getRaw();mode=args.get(2);new application.Main().start(stage);stage.getScene().getRoot().applyCss();stage.getScene().getRoot().layout();
   text("tf_StudentID_Connect",System.getenv("QUIZZ_PROBE_STUDENT"));text("tf_IPAdresss_Connect","127.0.0.1");text("tf_Port_Connect",args.get(0));text("tf_HostExamID_Connect",args.get(1));text("pf_Password_Connect",System.getenv("QUIZZ_PROBE_PASSWORD"));
   ((CheckBox)node("cb_ObservationConsent")).setSelected(true);button("Xác thực / tiếp tục bài").fire();
   deadline=System.nanoTime()+40_000_000_000L;
   timer=new Timeline(new KeyFrame(Duration.millis(60),e->{try{tick(args);}catch(Throwable failure){System.err.println("Client GUI scenario failed: "+failure.getClass().getSimpleName()+" at step "+step);System.exit(1);}}));timer.setCycleCount(Timeline.INDEFINITE);timer.play();
  }
  private void tick(List<String> args)throws Exception {
   if(System.nanoTime()>deadline)throw new AssertionError("GUI timeout");
   for(Window window:List.copyOf(Window.getWindows()))if(window.getScene()!=null && window.getScene().getRoot() instanceof DialogPane pane) {
    var type=pane.getButtonTypes().contains(ButtonType.YES)?ButtonType.YES:ButtonType.OK;if(pane.lookupButton(type) instanceof Button b)b.fire();
   }
   if(step==0 && node("VBox_Answer") instanceof VBox answers && answers.getChildren().size()==5 && stage.isFullScreen()) {
    fullscreenObserved=true;ObjectNode state=Connect_Server.client.state();attempt=state.path("attemptId").asLong();serverDeadline=state.path("deadlineAt").asLong();q=state.path("questions").get(0).path("questionId").asInt();
    if(mode.equals("kick")){Files.writeString(Path.of(args.get(3)),"ready");step=20;}
    else if(mode.equals("resume-submit")) {
     if(attempt!=Long.parseLong(args.get(3)) || serverDeadline!=Long.parseLong(args.get(4)) || state.path("answers").size()!=1)throw new AssertionError("Restore mismatch");
     RadioButton restored=(RadioButton)answers.getChildren().get(0);if(!restored.isSelected())throw new AssertionError("Saved choice not restored");
     step=10;
    }else {((RadioButton)answers.getChildren().get(0)).fire();step=1;}
   }else if(step==1 && Connect_Server.client.pendingSaves()==0 && Connect_Server.client.state().path("answers").size()==1) {
    if(!fullscreenObserved)throw new AssertionError("Fullscreen not entered");
    Files.writeString(Path.of(args.get(3)),attempt+"\n"+serverDeadline);step=2;
    // Allow initial focus transitions to settle, then exercise actual Stage properties.
    PauseTransition wait=new PauseTransition(Duration.millis(1000));wait.setOnFinished(e->{Connect_Server.client.close();stage.setFullScreen(false);stage.setIconified(true);
     PauseTransition restore=new PauseTransition(Duration.millis(700));restore.setOnFinished(event->{stage.setIconified(false);stage.requestFocus();stage.setFullScreen(true);
      PauseTransition close=new PauseTransition(Duration.millis(800));close.setOnFinished(v->Platform.runLater(()->stage.fireEvent(new WindowEvent(stage,WindowEvent.WINDOW_CLOSE_REQUEST))));close.play();});restore.play();});wait.play();
   }else if(step==10) {
    step=9;PauseTransition wait=new PauseTransition(Duration.millis(1000));wait.setOnFinished(e->step=13);wait.play();
   }else if(step==13) {
    var state=Connect_Server.client.state();FlowPane questions=(FlowPane)node("FlowPane_Question");
    for(int i=1;i<3;i++){((Button)questions.getChildren().get(i)).fire();((RadioButton)((VBox)node("VBox_Answer")).getChildren().get(i)).fire();}
    step=11;
   }else if(step==20 && Connect_Server.client.state().path("attemptState").asText().equals("SUSPENDED") && ((Label)node("lb_ResultStatus")).getText().contains("đình chỉ")) {
    if(!((Label)node("lb_ScoreStudent")).getText().contains("Chưa chấm"))throw new AssertionError("Suspension became fake zero");
    button("Về đăng nhập / khôi phục").fire();step=21;
   }else if(step==21 && node("pf_Password_Connect")!=null) {
    text("pf_Password_Connect",System.getenv("QUIZZ_PROBE_PASSWORD"));((CheckBox)node("cb_ObservationConsent")).setSelected(true);button("Xác thực / tiếp tục bài").fire();step=22;
   }else if(step==22 && ((Label)node("lb_ConnectStatus")).getText().contains("đình chỉ")) {
    timer.stop();System.out.println("GUI suspension locked exam; reauthentication refused.");Platform.exit();
   }else if(step==11 && Connect_Server.client.pendingSaves()==0) {Platform.runLater(()->button("Nộp bài").fire());step=12;}
   else if(step==12 && Connect_Server.client.state().path("attemptState").asText().equals("SUBMITTED")) {
    if(Connect_Server.client.state().path("score").asDouble()!=10)throw new AssertionError("Incorrect server score");
    if(!((Label)node("lb_ResultStatus")).getText().contains("Server đã xác nhận"))return;
    timer.stop();System.out.println("GUI resume + fullscreen + one choice + saved answers + Server confirmation passed.");Connect_Server.client.leaveGracefully().whenComplete((v,e)->Platform.runLater(Platform::exit));
   }
  }
  javafx.scene.Node node(String id){return stage.getScene().lookup("#"+id);}
  void text(String id,String value){((TextField)node(id)).setText(value);}
  Button button(String text){return stage.getScene().getRoot().lookupAll(".button").stream().filter(n->n instanceof Button b && b.getText().equals(text)).map(n->(Button)n).findFirst().orElseThrow();}
 }
}

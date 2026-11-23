package controller;

import javafx.fxml.*;
import javafx.application.Platform;
import javafx.animation.*;
import javafx.event.ActionEvent;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import services.*;

public class TestHostExam implements Initializable {
 @FXML private Label lb_ExamInfo,lb_TimeRange,lb_Countdown,lb_SaveStatus,lb_Question,lb_ScoreStudent,lb_ResultStatus;
 @FXML private FlowPane FlowPane_Question;
 @FXML private VBox VBox_Answer;
 @FXML private StackPane StackPane_DoHostExam,StackPane_ResultHostExam;
 @FXML private Button btn_SubmitExam;
 private final Map<Integer,Integer> local=new HashMap<>();private ObjectNode state;private int currentQuestion;
 private WindowTracker tracker;private Stage stage;private Timeline clock;private boolean presenting,fullscreenEntered,closing;
 private final StartClient client=Connect_Server.client;
 private final Consumer<ObjectNode> listener=value->Platform.runLater(()->receive(value));
 @Override public void initialize(java.net.URL url,java.util.ResourceBundle bundle) {
  state=client.state();state.path("answers").fields().forEachRemaining(e->local.put(Integer.parseInt(e.getKey()),e.getValue().asInt()));
  client.onState(listener);client.onStatus(text->Platform.runLater(()->lb_SaveStatus.setText(text)));
  lb_SaveStatus.setText("Đáp án hiển thị đã được Server xác nhận.");
  Platform.runLater(()->{
   stage=(Stage)lb_ExamInfo.getScene().getWindow();tracker=new WindowTracker(stage,client,this::active);
   stage.setFullScreenExitHint("Ứng dụng ghi nhận mất focus, thu nhỏ và thoát fullscreen. Không tự đánh trượt.");
   stage.setFullScreenExitKeyCombination(javafx.scene.input.KeyCombination.valueOf("ESC"));
   stage.setOnCloseRequest(e->{e.consume();requestClose();});receive(client.state());
  });
  clock=new Timeline(new KeyFrame(Duration.millis(200),e->renderClock()));clock.setCycleCount(Timeline.INDEFINITE);clock.play();
 }
 private boolean active(){return state!=null && state.path("attemptState").asText().equals("ACTIVE") && state.path("sessionState").asText().equals("RUNNING");}
 private void receive(ObjectNode value) {
  if(closing || value==null)return;state=value;
  if(client.pendingSaves()==0){local.clear();state.path("answers").fields().forEachRemaining(e->local.put(Integer.parseInt(e.getKey()),e.getValue().asInt()));}
  lb_ExamInfo.setText("Ca #"+state.path("hostExamId").asInt()+" · "+state.path("examName").asText()+" · Lượt #"+state.path("attemptId").asLong());
  lb_TimeRange.setText(state.path("startedAt").isNull()?"Phòng chờ — giám thị chưa bắt đầu tính giờ.":"Bắt đầu: "+time(state.path("startedAt").asLong())+" · Kết thúc: "+time(state.path("deadlineAt").asLong()));
  boolean terminal=!state.path("attemptState").asText().equals("ACTIVE");
  StackPane_ResultHostExam.setVisible(terminal);StackPane_DoHostExam.setVisible(!terminal);
  if(terminal) {
   if(stage!=null)stage.setFullScreen(false);
   if(state.path("attemptState").asText().equals("SUSPENDED")){lb_ResultStatus.setText("Lượt thi bị đình chỉ. "+state.path("suspensionReason").asText("Liên hệ giám thị."));lb_ScoreStudent.setText("Chưa chấm; đáp án đã lưu vẫn được giữ.");}
   else {lb_ResultStatus.setText("Server đã xác nhận chốt bài · "+state.path("finalReason").asText());lb_ScoreStudent.setText("Điểm của bạn: "+state.path("score").decimalValue().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" / 10");}
  }else if(active() && stage!=null && !fullscreenEntered){fullscreenEntered=true;stage.setFullScreen(true);}
  if(FlowPane_Question.getChildren().size()!=state.path("questions").size()) {
   FlowPane_Question.getChildren().clear();int i=0;
   for(JsonNode q:state.path("questions")){Button button=new Button(Integer.toString(++i));int id=q.path("questionId").asInt();button.setMinSize(42,36);button.setOnAction(e->showQuestion(id));FlowPane_Question.getChildren().add(button);}
   if(!state.path("questions").isEmpty())currentQuestion=state.path("questions").get(0).path("questionId").asInt();
  }
  if(!presenting)showQuestion(currentQuestion);renderClock();
 }
 private static String time(long millis){return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss"));}
 private void showQuestion(int id) {
  currentQuestion=id;VBox_Answer.getChildren().clear();
  for(JsonNode q:state.path("questions"))if(q.path("questionId").asInt()==id) {
   lb_Question.setText(q.path("content").asText());ToggleGroup group=new ToggleGroup();
   for(JsonNode a:q.path("choices")) {
    int answer=a.path("answerId").asInt();RadioButton radio=new RadioButton(a.path("content").asText());radio.setWrapText(true);radio.setToggleGroup(group);radio.setUserData(answer);
    radio.setSelected(Objects.equals(local.get(id),answer));radio.setOnAction(e->save(id,answer));VBox_Answer.getChildren().add(radio);
   }
   Button clear=new Button("Bỏ lựa chọn câu này");clear.setOnAction(e->{group.selectToggle(null);save(id,null);});VBox_Answer.getChildren().add(clear);break;
  }
  if(state.path("questions").isEmpty())lb_Question.setText("Đang chờ giám thị bắt đầu ca. Chưa nhận đề trước giờ bắt đầu.");
 }
 private void save(int question,Integer answer) {
  if(answer==null)local.remove(question);else local.put(question,answer);
  client.saveChoice(question,answer).whenComplete((saved,failure)->Platform.runLater(()->{
   if(failure!=null)lb_SaveStatus.setText("Chưa lưu được lựa chọn này. Đọc lại trạng thái hoặc xác thực lại; không coi là đã lưu.");
   else receive(client.state());
  }));
 }
 private void renderClock() {
  if(state==null)return;long remaining=state.path("deadlineAt").isNull()?0:client.clock.remaining(state.path("deadlineAt").asLong());
  lb_Countdown.setText(state.path("deadlineAt").isNull()?"Chưa bắt đầu":ServerClock.format(remaining)+(remaining>0 && remaining<=60?" — Sắp hết giờ!":""));
  lb_Countdown.setStyle(remaining<=60 && !state.path("deadlineAt").isNull()?"-fx-text-fill:#b42318;-fx-font-size:24px;":"-fx-font-size:24px;");
  boolean editable=active() && remaining>0 && client.online();VBox_Answer.setDisable(!editable);btn_SubmitExam.setDisable(!editable || presenting);
  if(active() && remaining==0)lb_SaveStatus.setText("Đã hết giờ. Chờ Server xác nhận chốt bằng đáp án đã lưu; không tính điểm tại Client.");
 }
 @FXML void btn_Submit(ActionEvent event) {
  if(tracker==null)return;tracker.beginDialog();
  Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,"Nộp bài bằng các đáp án đã được Server xác nhận? Sau khi chốt không thể sửa.",ButtonType.YES,ButtonType.CANCEL);confirm.initOwner(stage);confirm.setHeaderText("Xác nhận nộp bài");
  boolean yes=confirm.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.YES;tracker.endDialog();if(!yes)return;
  presenting=true;renderClock();lb_SaveStatus.setText("Đang chờ Server chốt và xác nhận kết quả...");
  client.submit().whenComplete((result,failure)->Platform.runLater(()->{presenting=false;if(failure!=null){lb_SaveStatus.setText("Chưa nhận xác nhận chốt bài. Đọc trạng thái Server trước khi nộp lại.");renderClock();}else receive(result);}));
 }
 @FXML void btn_Refresh(ActionEvent event){client.refresh().whenComplete((v,e)->{if(e!=null)Platform.runLater(()->lb_SaveStatus.setText("Chưa đọc được trạng thái. Xác thực lại khi Server sẵn sàng."));});}
 @FXML void btn_Reconnect(ActionEvent event) {leave(false);}
 private void requestClose() {
  if(closing)return;if(tracker!=null)tracker.closeRequest();
  if(active()) {
   tracker.beginDialog();Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,"Bài đã lưu có thể tiếp tục trước hạn; thời gian vẫn chạy. Dữ liệu chưa ACK không được coi là đã lưu. Đóng ứng dụng?",ButtonType.YES,ButtonType.CANCEL);confirm.initOwner(stage);confirm.setHeaderText("Rời bài thi");
   boolean yes=confirm.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.YES;tracker.endDialog();if(!yes)return;
  }leave(true);
 }
 private void leave(boolean exit) {
  if(closing)return;closing=true;if(tracker!=null)tracker.close();clock.stop();client.removeStateListener(listener);
  client.leaveGracefully().whenComplete((v,e)->Platform.runLater(()->{
   if(stage!=null)stage.setFullScreen(false);
   if(exit){Platform.exit();return;}
   try{Parent root=FXMLLoader.load(getClass().getResource("/ui/connect-server.fxml"));lb_ExamInfo.getScene().setRoot(root);stage.setOnCloseRequest(close->{client.close();Platform.exit();});}catch(Exception failure){Platform.exit();}
  }));
 }
 @FXML void btn_ExportSubmission(ActionEvent event){leave(true);}
}

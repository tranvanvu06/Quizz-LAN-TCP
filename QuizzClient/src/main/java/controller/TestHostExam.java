package controller;

import javafx.fxml.*;
import javafx.application.Platform;
import javafx.animation.*;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.lang.ref.WeakReference;
import java.util.function.Consumer;
import services.*;

/** Presentation only: StartClient owns all network requests, ordering and submit barriers. */
public class TestHostExam implements Initializable {
    @FXML private Label lb_ExamInfo,lb_TimeRange,lb_Countdown,lb_SaveStatus,lb_Question,lb_ScoreStudent,lb_ResultStatus;
    @FXML private Label studentIdentity,questionOrdinal,timerHint,progressText,remainingText,connectionStatus,stateSymbol,stateIdentity,stateDetail,supportStatus;
    @FXML private FlowPane FlowPane_Question;
    @FXML private VBox VBox_Answer,stateCard;
    @FXML private HBox StackPane_DoHostExam;
    @FXML private Button btn_SubmitExam,previousQuestion,nextQuestion,clearChoice,jumpUnanswered,finishButton,refreshButton;
    @FXML private ScrollPane questionScroll;
    @FXML private ProgressBar answerProgress;
    @FXML private CheckBox onlyUnanswered;
    private static final PseudoClass ANSWERED=PseudoClass.getPseudoClass("answered"),CURRENT=PseudoClass.getPseudoClass("current"),SELECTED=PseudoClass.getPseudoClass("selected"),URGENT=PseudoClass.getPseudoClass("urgent"),WARNING=PseudoClass.getPseudoClass("warning"),FAILURE=PseudoClass.getPseudoClass("failure");
    private final ExamPresentation selections=new ExamPresentation();
    private final Map<Integer,Button> numbers=new LinkedHashMap<>();
    private final Map<Integer,RadioButton> radios=new LinkedHashMap<>();
    private final Map<Integer,HBox> rows=new LinkedHashMap<>();
    private final StartClient client=Connect_Server.client;
    private final Consumer<ObjectNode> listener=value->Platform.runLater(()->receive(value));
    private ObjectNode state;private JsonNode questions,renderedQuestion;
    private int currentQuestion;private WindowTracker tracker;private Stage stage;private Timeline clock;
    private boolean presenting,submitUnknown,fullscreenEntered,closing,refreshing;
    private String displayedPhase="",notice="";
    private boolean displayedOnline;

    @Override public void initialize(java.net.URL url,java.util.ResourceBundle bundle) {
        if(client==null||client.state()==null)throw new IllegalStateException("Authentication required");
        studentIdentity.setText(Connect_Server.verifiedStudent());studentIdentity.setTooltip(new Tooltip(studentIdentity.getText()));
        state=client.state();selections.accept(state.path("answers"));
        client.onState(listener);
        // StartClient has no removeStatusListener API. A weak listener cannot retain this screen.
        WeakReference<TestHostExam> owner=new WeakReference<>(this);
        client.onStatus(text->{TestHostExam screen=owner.get();if(screen!=null)Platform.runLater(()->{if(screen.alive()){if(text.contains("nhật ký")||text.contains("Nhật ký"))screen.notice=text;screen.renderClock();}});});
        receive(state);
        Platform.runLater(()->{
            if(!alive())return;stage=(Stage)lb_ExamInfo.getScene().getWindow();tracker=new WindowTracker(stage,client,this::active);
            stage.setFullScreenExitHint("Ứng dụng ghi nhận mất focus, thu nhỏ và thoát fullscreen. Không tự đánh trượt.");
            stage.setFullScreenExitKeyCombination(javafx.scene.input.KeyCombination.valueOf("ESC"));
            stage.setOnCloseRequest(e->{e.consume();requestClose();});receive(client.state());
        });
        clock=new Timeline(new KeyFrame(Duration.millis(200),e->renderClock()));clock.setCycleCount(Timeline.INDEFINITE);clock.play();
    }
    private boolean alive(){return !closing&&client==Connect_Server.client;}
    private boolean active(){return state!=null&&state.path("attemptState").asText().equals("ACTIVE")&&state.path("sessionState").asText().equals("RUNNING");}
    private long remaining(){return state.path("deadlineAt").isNumber()?client.clock.remaining(state.path("deadlineAt").asLong()):0;}
    private boolean editable(){return alive()&&active()&&remaining()>0&&client.online()&&!presenting&&!submitUnknown;}
    private void receive(ObjectNode value) {
        if(!alive()||value==null)return;state=value;displayedPhase="";selections.accept(value.path("answers"));
        lb_ExamInfo.setText(state.path("examName").asText("Bài thi"));lb_ExamInfo.setTooltip(new Tooltip(lb_ExamInfo.getText()));
        String range=state.path("startedAt").isNumber()?"Bắt đầu "+time(state.path("startedAt").asLong())+" · Hạn nộp "+time(state.path("deadlineAt").asLong()):"Chưa bắt đầu tính giờ";
        lb_TimeRange.setText("Ca #"+state.path("hostExamId").asInt()+" · "+range);lb_TimeRange.setTooltip(new Tooltip(lb_TimeRange.getText()));
        if(!state.path("attemptState").asText().equals("ACTIVE")){presenting=false;submitUnknown=false;if(stage!=null)stage.setFullScreen(false);}
        else if(active()&&stage!=null&&!fullscreenEntered){fullscreenEntered=true;stage.setFullScreen(true);}
        JsonNode incoming=state.path("questions");
        if(!Objects.equals(questions,incoming)) {
            questions=incoming.deepCopy();numbers.clear();FlowPane_Question.getChildren().clear();int ordinal=0;
            for(JsonNode q:questions) {
                int id=q.path("questionId").asInt();Button button=new Button(Integer.toString(++ordinal));button.getStyleClass().add("question-number");button.setOnAction(e->showQuestion(id));numbers.put(id,button);FlowPane_Question.getChildren().add(button);
            }
            if(!numbers.containsKey(currentQuestion)&&!numbers.isEmpty())currentQuestion=numbers.keySet().iterator().next();renderedQuestion=null;
        }
        showQuestion(currentQuestion);renderClock();
    }
    private static String time(long millis){return Instant.ofEpochMilli(millis).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss"));}
    private void showQuestion(int id) {
        if(questions==null)return;currentQuestion=id;JsonNode selected=null;int index=0,ordinal=0;
        for(JsonNode q:questions){index++;if(q.path("questionId").asInt()==id){selected=q;ordinal=index;break;}}
        if(selected!=null) {
            questionOrdinal.setText("Câu "+ordinal+" / "+questions.size());
            if(!selected.equals(renderedQuestion)) {
                renderedQuestion=selected.deepCopy();lb_Question.setText(selected.path("content").asText());VBox_Answer.getChildren().clear();radios.clear();rows.clear();ToggleGroup group=new ToggleGroup();int choiceIndex=0;
                for(JsonNode answer:selected.path("choices")) {
                    int answerId=answer.path("answerId").asInt();String letter=choiceIndex<26?Character.toString((char)('A'+choiceIndex)):Integer.toString(choiceIndex+1);choiceIndex++;
                    RadioButton radio=new RadioButton();radio.setToggleGroup(group);radio.setAccessibleText("Phương án "+letter+": "+answer.path("content").asText());radio.setOnAction(e->save(id,answerId));
                    Label tag=new Label(letter);tag.getStyleClass().add("option-letter");Label copy=new Label(answer.path("content").asText());copy.setWrapText(true);copy.setMinWidth(0);copy.setMaxWidth(Double.MAX_VALUE);copy.getStyleClass().add("option-copy");HBox.setHgrow(copy,Priority.ALWAYS);
                    HBox row=new HBox(radio,tag,copy);row.getStyleClass().add("option-row");row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                    row.setOnMouseClicked(e->{if(e.getButton()==MouseButton.PRIMARY&&e.isStillSincePress()&&!inside((Node)e.getTarget(),radio)&&editable())radio.fire();});
                    radios.put(answerId,radio);rows.put(answerId,row);VBox_Answer.getChildren().add(row);
                }
                questionScroll.setVvalue(0);
            }
            syncSelection();previousQuestion.setDisable(ordinal<=1);nextQuestion.setDisable(ordinal>=questions.size());
        }
        updateProgress();
    }
    private static boolean inside(Node node,Node ancestor){for(Node n=node;n!=null;n=n.getParent())if(n==ancestor)return true;return false;}
    private void syncSelection(){Integer answer=selections.choice(currentQuestion);radios.forEach((id,radio)->{boolean selected=Objects.equals(id,answer);radio.setSelected(selected);rows.get(id).pseudoClassStateChanged(SELECTED,selected);});}
    private void updateProgress() {
        int total=questions.size(),answered=selections.answered(questions);progressText.setText("Đã trả lời "+answered+" / "+total+" câu");remainingText.setText("Còn "+(total-answered)+" câu chưa trả lời");answerProgress.setProgress(total==0?0:(double)answered/total);jumpUnanswered.setDisable(answered==total);
        int ordinal=0;for(var entry:numbers.entrySet()) {
            int id=entry.getKey();Button b=entry.getValue();boolean chosen=selections.choice(id)!=null,current=id==currentQuestion;
            b.pseudoClassStateChanged(ANSWERED,chosen);b.pseudoClassStateChanged(CURRENT,current);String text="Câu "+(++ordinal)+(chosen?", đã trả lời":", chưa trả lời")+(current?", đang xem":"");
            b.setText((current?"› ":"")+ordinal+(chosen?" ✓":""));b.setAccessibleText(text);b.setTooltip(new Tooltip(text));boolean show=!onlyUnanswered.isSelected()||!chosen||current;b.setVisible(show);b.setManaged(show);
        }
    }
    private void save(int question,Integer answer) {
        if(!editable()){syncSelection();return;}
        long sequence=selections.choose(question,answer);syncSelection();updateProgress();renderSave();
        client.saveChoice(question,answer).whenComplete((saved,failure)->Platform.runLater(()->{
            if(!alive())return;ObjectNode canonical=client.state();selections.complete(question,sequence,failure==null,canonical.path("answers"));receive(canonical);
        }));
    }
    @FXML void clearAnswer(ActionEvent e){if(selections.choice(currentQuestion)!=null)save(currentQuestion,null);}
    @FXML void previous(ActionEvent e){move(-1);}
    @FXML void next(ActionEvent e){move(1);}
    private void move(int direction){List<Integer> ids=new ArrayList<>(numbers.keySet());int i=ids.indexOf(currentQuestion)+direction;if(i>=0&&i<ids.size())showQuestion(ids.get(i));}
    @FXML void unanswered(ActionEvent e){List<Integer> ids=new ArrayList<>(numbers.keySet());int start=ids.indexOf(currentQuestion);for(int n=1;n<=ids.size();n++){int id=ids.get(Math.floorMod(start+n,ids.size()));if(selections.choice(id)==null){showQuestion(id);return;}}}
    @FXML void filterQuestions(ActionEvent e){updateProgress();}
    private String phase(){
        String attempt=state.path("attemptState").asText();if(attempt.equals("SUSPENDED"))return "SUSPENDED";
        if(!attempt.equals("ACTIVE"))return "RESULT";
        if(presenting)return "SUBMITTING";if(submitUnknown)return "UNKNOWN";
        if(state.path("sessionState").asText().equals("WAITING"))return "WAITING";
        if(active()&&remaining()==0)return "DUE";
        return "EXAM";
    }
    private static void visible(Node node,boolean show){node.setVisible(show);node.setManaged(show);}
    private void renderClock() {
        if(!alive()||state==null)return;String phase=phase();boolean exam=phase.equals("EXAM");visible(StackPane_DoHostExam,exam);visible(stateCard,!exam);
        long seconds=remaining();lb_Countdown.setText(ServerClock.format(seconds));lb_Countdown.pseudoClassStateChanged(URGENT,seconds<=60);
        timerHint.setText(seconds<=60?"Sắp hết giờ — chỉ tính đáp án được xác nhận trước hạn.":"Hạn giờ do Server quyết định.");
        VBox_Answer.setDisable(!editable());clearChoice.setDisable(!editable()||selections.choice(currentQuestion)==null);btn_SubmitExam.setDisable(!editable());
        connectionStatus.setText(client.online()?"● Đã kết nối Server":"○ Mất kết nối Server");
        supportStatus.setText((client.online()?"Đã kết nối":"Mất kết nối — đăng nhập lại đúng ca để khôi phục")+(notice.isBlank()?"":" · "+notice));
        renderSave();
        if(!phase.equals(displayedPhase)||displayedOnline!=client.online()){displayedPhase=phase;displayedOnline=client.online();renderStateCard(phase);}
    }
    private void renderSave() {
        boolean dirty=selections.unconfirmed();String text;
        if(!client.online())text=dirty?"Mất kết nối — một số thay đổi chưa được xác nhận":"Mất kết nối — đáp án đã xác nhận được giữ trên Server";
        else if(dirty)text=selections.failed()?"Chưa xác nhận lưu — chọn lại để gửi hoặc khôi phục":"Đang lưu… chờ Server xác nhận";
        else text="Đã lưu trên Server";
        lb_SaveStatus.setText(text);lb_SaveStatus.pseudoClassStateChanged(WARNING,dirty);lb_SaveStatus.pseudoClassStateChanged(FAILURE,!client.online());
    }
    private void renderStateCard(String phase) {
        stateIdentity.setText(studentIdentity.getText()+" · "+state.path("examName").asText("Bài thi")+" · Ca #"+state.path("hostExamId").asInt());
        visible(finishButton,phase.equals("RESULT"));visible(lb_ScoreStudent,false);stateSymbol.setText("Q");
        switch(phase){
            case "WAITING" -> {lb_ResultStatus.setText(client.online()?"Đã kết nối — chờ giám thị bắt đầu":"Phòng chờ — mất kết nối");stateDetail.setText("Chưa bắt đầu tính giờ. Câu hỏi chỉ được nhận khi giám thị bắt đầu ca."+(client.online()?"":" Đăng nhập lại đúng ca khi Server sẵn sàng."));}
            case "SUBMITTING" -> {lb_ResultStatus.setText("Đang chờ Server xác nhận…");stateDetail.setText("Đang xử lý yêu cầu nộp bài. Kết quả chỉ hiển thị sau xác nhận chính thức.");}
            case "UNKNOWN" -> {lb_ResultStatus.setText("Chưa xác nhận kết quả nộp");stateDetail.setText("Đọc trạng thái Server hoặc đăng nhập lại đúng ca trước khi nộp lại. Không coi là đã nộp thành công.");}
            case "DUE" -> {lb_ResultStatus.setText("Đã hết thời gian làm bài");stateDetail.setText("Đang chờ Server chốt bằng đáp án đã xác nhận trước hạn. Nếu mất kết nối, đăng nhập lại để xem kết quả.");}
            case "SUSPENDED" -> {stateSymbol.setText("!");lb_ResultStatus.setText("Lượt thi bị đình chỉ");stateDetail.setText(state.path("suspensionReason").asText("Liên hệ giám thị để biết lý do và quyền tiếp tục.")+" Đáp án đã lưu được giữ; chưa chấm điểm. Thời gian không được đặt lại.");}
            case "RESULT" -> {
                stateSymbol.setText("✓");lb_ResultStatus.setText("Bài thi đã được nộp");
                if(state.path("score").isNumber()){visible(lb_ScoreStudent,true);lb_ScoreStudent.setText("Điểm: "+state.path("score").decimalValue().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString());}
                String reason=switch(state.path("finalReason").asText()){case "MANUAL" -> "Nộp chủ động";case "DEADLINE" -> "Chốt khi hết giờ";default -> "Server đã chốt bài";};
                stateDetail.setText(reason+(state.path("finalizedAt").isNumber()?" · "+time(state.path("finalizedAt").asLong())+" (UTC+7)":"")+"\nĐiểm do Server trả về. Lượt thi đã kết thúc, không thể sửa đáp án.");
            }
            default -> { }
        }
    }
    private boolean confirm(String heading,String text,String accept) {
        if(tracker==null)return false;tracker.beginDialog();
        try {
            ButtonType yes=new ButtonType(accept,ButtonBar.ButtonData.OK_DONE),cancel=new ButtonType("Tiếp tục làm bài",ButtonBar.ButtonData.CANCEL_CLOSE);
            Alert dialog=new Alert(Alert.AlertType.CONFIRMATION,text,yes,cancel);dialog.initOwner(stage);dialog.setTitle("Quizz");dialog.setHeaderText(heading);dialog.getDialogPane().setPrefWidth(510);dialog.getDialogPane().getStylesheets().add(getClass().getResource("/css/client.css").toExternalForm());dialog.getDialogPane().getStyleClass().add("client-dialog");
            ((Button)dialog.getDialogPane().lookupButton(yes)).setDefaultButton(false);((Button)dialog.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
            dialog.setOnShown(e->{Button continueButton=(Button)dialog.getDialogPane().lookupButton(cancel);((Button)dialog.getDialogPane().lookupButton(yes)).setDefaultButton(false);continueButton.setDefaultButton(true);continueButton.requestFocus();});
            return dialog.showAndWait().orElse(cancel)==yes;
        }finally{tracker.endDialog();}
    }
    @FXML void btn_Submit(ActionEvent event) {
        if(!editable())return;int answered=selections.answered(questions),total=questions.size();
        if(!confirm("Xác nhận nộp bài","Đã trả lời "+answered+" / "+total+" câu.\nCòn "+(total-answered)+" câu chưa trả lời.\n"+(selections.unconfirmed()?"Cảnh báo: còn thay đổi chưa được Server xác nhận. Chỉ đáp án đã xác nhận trước hạn được tính.\n":"")+"Sau khi Server chốt, bạn không thể sửa bài.","Xác nhận nộp"))return;
        if(!editable())return;presenting=true;renderClock();
        client.submit().whenComplete((result,failure)->Platform.runLater(()->{if(!alive())return;presenting=false;submitUnknown=failure!=null;if(failure==null)receive(result);else renderClock();}));
    }
    @FXML void btn_Refresh(ActionEvent event){
        if(refreshing||!alive())return;refreshing=true;refreshButton.setDisable(true);
        client.refresh().whenComplete((v,e)->Platform.runLater(()->{if(!alive())return;refreshing=false;refreshButton.setDisable(false);if(e==null){submitUnknown=false;notice="";receive(v);}else{notice="Chưa đọc được trạng thái. Xác thực lại khi Server sẵn sàng.";renderClock();}}));
    }
    @FXML void btn_Reconnect(ActionEvent event) {if(!active()||confirm("Về đăng nhập / khôi phục","Thời gian vẫn chạy. Chỉ đáp án Server đã xác nhận được khôi phục; thay đổi chưa xác nhận không được coi là đã lưu.","Về đăng nhập"))leave(false);}
    private void requestClose() {
        if(closing)return;if(tracker!=null)tracker.closeRequest();
        if(active()&&!confirm("Rời bài thi","Thời gian vẫn chạy. Chỉ đáp án đã được Server xác nhận có thể tiếp tục trước hạn. Đóng ứng dụng?","Đóng ứng dụng"))return;
        leave(true);
    }
    private void leave(boolean exit) {
        if(closing)return;closing=true;if(tracker!=null)tracker.close();if(clock!=null)clock.stop();client.removeStateListener(listener);
        client.leaveGracefully().whenComplete((v,e)->Platform.runLater(()->{
            if(stage!=null)stage.setFullScreen(false);
            if(exit){Platform.exit();return;}
            try{Parent root=FXMLLoader.load(getClass().getResource("/ui/connect-server.fxml"));lb_ExamInfo.getScene().setRoot(root);stage.setOnCloseRequest(close->{if(Connect_Server.client!=null)Connect_Server.client.close();Platform.exit();});}catch(Exception failure){Platform.exit();}
        }));
    }
    @FXML void btn_ExportSubmission(ActionEvent event){leave(false);}
}

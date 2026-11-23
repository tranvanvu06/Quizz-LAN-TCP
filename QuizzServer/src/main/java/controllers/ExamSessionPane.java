package controllers;

import exam.*;
import quizz.protocol.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.beans.property.SimpleStringProperty;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

/** Live view only; the engine/listeners outlive this pane and tab navigation. All DB operations run off FX. */
public final class ExamSessionPane extends VBox implements AutoCloseable {
 private final WorkspaceAuthority.Admin admin;private final int workspace;
 private final Label status=new Label("Đang đọc ca và khôi phục listener..."),info=new Label(),warning=new Label();
 private final Button start=new Button("Bắt đầu tính giờ"),finish=new Button("Đóng ca / chốt bài"),stop=new Button("Ngừng cổng");
 private final ComboBox<Integer> picker=new ComboBox<>();private final TableView<ObjectNode> clients=new TableView<>();private final TextArea audit=new TextArea();
 private final ScheduledExecutorService background=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"quizz-session-monitor");t.setDaemon(true);return t;});
 private volatile Integer selected;private volatile boolean disposed;private long lastLeave=-1;
 public ExamSessionPane(WorkspaceAuthority.Admin admin,int workspace,Integer preferred) {
  super(10);getStyleClass().add("exam-session-pane");setMinSize(0,0);this.admin=admin;this.workspace=workspace;this.selected=preferred;setId("sessionDashboard");
  picker.setPromptText("Chọn ca đã mở");picker.setId("sessionPicker");picker.valueProperty().addListener((o,a,b)->{selected=b;lastLeave=-1;});
  status.setWrapText(true);info.setWrapText(true);warning.setWrapText(true);warning.setStyle("-fx-text-fill:#b42318;");
  Button kick=new Button("Ngắt phiên / Đình chỉ"),allow=new Button("Cho phép tiếp tục"),log=new Button("Nhật ký ca");
  start.setId("startSession");finish.setId("closeSession");kick.setId("suspendAttempt");allow.setId("allowResume");stop.setId("stopListener");
  start.setOnAction(e->confirm("Bắt đầu thời gian chung? Sinh viên vào sau có cùng deadline.",()->engine().startSession(admin,host())));
  finish.setOnAction(e->confirm("Đóng ca sẽ chốt các lượt đang làm bằng đáp án đã lưu. Dữ liệu chưa ACK không được tính. Tiếp tục?",()->{engine().closeSession(admin,host());return null;}));
  stop.setOnAction(e->confirm("Ngừng listener của ca đã kết thúc? Client sẽ cần cổng phục vụ đúng HostExamID để xem lại.",()->{ExamRuntime.get().stopListener(admin,host());return null;}));
  kick.setOnAction(e->moderate(true));allow.setOnAction(e->moderate(false));log.setOnAction(e->{audit.setVisible(!audit.isVisible());audit.setManaged(audit.isVisible());});
  FlowPane actions=new FlowPane(10,8,start,finish,stop);FlowPane moderation=new FlowPane(10,8,kick,allow,log);
  addColumn("Mã SV","StudentID",120);addColumn("Sinh viên","FullName",170);addColumn("IP nguồn","SourceIP",120);addColumn("Mã phiên kết nối","ConnectionID",270);
  addColumn("Giờ vào","ConnectedAt",140);addColumn("Liên lạc cuối","LastSeen",140);addColumn("Còn lại","RemainingSeconds",100);addColumn("Đã lưu","SavedCount",75);
  addColumn("Kết nối","Online",90);addColumn("Trạng thái bài","State",220);addColumn("Điểm /10","Score",100);addColumn("Rời cửa sổ","LeaveCount",90);
  clients.setId("liveClients");clients.setPlaceholder(new Label("Chưa có sinh viên xác thực trong ca đang chọn."));setVgrow(clients,Priority.ALWAYS);
  audit.setEditable(false);audit.setWrapText(true);audit.setPrefRowCount(7);audit.setVisible(false);audit.setManaged(false);audit.setId("sessionAudit");
  getChildren().addAll(new Label("Ca thi đang được dịch vụ ứng dụng quản lý"),picker,status,info,actions,warning,moderation,clients,audit,
   new Label("Heartbeat 5 giây; timeout quan sát do cấu hình Server. Offline không có nghĩa cố tình thoát. IP không phải định danh. Đình chỉ giữ đáp án, không tự gán 0."));
  background.scheduleWithFixedDelay(this::refresh,0,1,TimeUnit.SECONDS);
  sceneProperty().addListener((o,old,value)->{if(old!=null && value==null)close();});
 }
 private ExamEngine engine(){return ExamRuntime.get().engine;}
 private int host(){if(selected==null)throw new Protocol.Fault("NOT_FOUND");return selected;}
 private void addColumn(String title,String key,int width) {
  TableColumn<ObjectNode,String> column=new TableColumn<>(title);column.setPrefWidth(width);column.setMinWidth(65);
  column.setCellValueFactory(value->{var row=value.getValue();var field=row.path(key);String text;
   if(Set.of("ConnectedAt","LastSeen").contains(key))text=field.isNull()?"—":time(field.asLong());
   else if(key.equals("Online"))text=field.asBoolean()?"Online":"Offline";
   else if(key.equals("RemainingSeconds"))text=row.path("SessionState").asText().equals("WAITING")?"Chưa bắt đầu":servicesClock(field.asLong());
   else if(key.equals("Score"))text=field.isNull()?(row.path("State").asText().equals("SUSPENDED")?"Chưa chấm":"Chưa nộp"):field.asText();
   else if(key.equals("State"))text=switch(field.asText()){case "ACTIVE"->row.path("SessionState").asText().equals("WAITING")?"Phòng chờ":"Đang làm";case "SUSPENDED"->row.path("DeadlinePassed").asBoolean()?"Đình chỉ quá hạn · chưa chấm":"Đình chỉ · chưa chấm";case "EXPIRED"->"Hết giờ";case "SUBMITTED"->"Đã chốt";default->field.asText();};
   else text=field.isNull()?"—":field.asText();return new SimpleStringProperty(text);});clients.getColumns().add(column);
 }
 private void refresh() {
  if(disposed)return;
  try {
   WorkspaceAuthority.require(admin,workspace);var runtime=ExamRuntime.get();var servers=runtime.forWorkspace(workspace);var ids=servers.stream().map(services.StartServer::getHostId).toList();
   Integer chosen=selected;if(chosen==null && !ids.isEmpty())chosen=ids.get(0);if(chosen!=null && !ids.contains(chosen))chosen=ids.isEmpty()?null:ids.get(0);selected=chosen;
   if(chosen==null){Platform.runLater(()->{picker.getItems().clear();clients.getItems().clear();status.setText("Chưa có cổng ca nào được mở. Về đề → Chi tiết → Mở ca.");info.setText(String.join("\n",runtime.recoveryErrors()));});return;}
   int id=chosen;ObjectNode session=engine().sessionInfo(id);var rows=engine().monitor(admin,id);var events=engine().auditLog(admin,id);
   long timeout=engine().timeoutMillis();String addresses=utils.LanAddresses.describe(session.path("port").asInt());
   String logs=String.join("\n",events.stream().map(row->time(row.path("ReceivedAt").asLong())+" ["+row.path("EventType").asText()+"] lượt #"+row.path("AttemptID").asText("—")+" · "+row.path("Actor").asText()+" · "+row.path("Detail").asText()+(!row.path("ClientAt").isNull()?" · Client khai báo "+time(row.path("ClientAt").asLong()):"")).toList());
   Platform.runLater(()->{
    if(disposed || !Objects.equals(selected,id))return;
    if(!picker.getItems().equals(ids)){picker.getItems().setAll(ids);picker.setValue(id);}else if(!Objects.equals(picker.getValue(),id))picker.setValue(id);
    var selectedRow=clients.getSelectionModel().getSelectedItem();long keep=selectedRow==null?-1:selectedRow.path("AttemptID").asLong();clients.getItems().setAll(rows);rows.stream().filter(r->r.path("AttemptID").asLong()==keep).findFirst().ifPresent(r->clients.getSelectionModel().select(r));
    String state=session.path("sessionState").asText();status.setText("Ca #"+id+" · "+session.path("examName").asText()+" · Nhóm: "+session.path("groupName").asText()+" · "+state);
    start.setDisable(!state.equals("WAITING"));finish.setDisable(Set.of("FINISHED","CLOSED").contains(state));stop.setDisable(Set.of("WAITING","RUNNING").contains(state));
    String timing=state.equals("WAITING")?"Phòng chờ; CHƯA bắt đầu tính giờ.":session.path("startedAt").isNull()?"Ca đã đóng; không thể bắt đầu. Cổng còn mở để đọc kết quả.":"Bắt đầu: "+time(session.path("startedAt").asLong())+" · Hết hạn: "+time(session.path("deadlineAt").asLong());
    info.setText(addresses+"\n"+timing+" · thang 10 · timeout quan sát "+timeout/1000+" giây");
    long count=rows.stream().mapToLong(r->r.path("LeaveCount").asLong()).sum();if(lastLeave>=0 && count>lastLeave)warning.setText("Có sự kiện rời cửa sổ mới. Xem cột Rời cửa sổ và Nhật ký ca; đây không phải kết luận gian lận.");lastLeave=count;
    if(rows.stream().anyMatch(r->r.path("State").asText().equals("SUSPENDED") && r.path("DeadlinePassed").asBoolean()))warning.setText("Có lượt SUSPENDED đã quá hạn, chưa được chấm. Đáp án vẫn được giữ; không tự gán điểm 0 hoặc cho tiếp tục quá hạn.");
    audit.setText(logs);
   });
  }catch(Exception failure){String message=failure instanceof IllegalStateException?failure.getMessage():failure instanceof Protocol.Fault f?Errors.message(f.code):"Không tải được ca. Kiểm tra database; đây không phải dữ liệu rỗng.";Platform.runLater(()->status.setText(message));}
 }
 private void confirm(String text,Callable<?> operation) {
  Alert dialog=new Alert(Alert.AlertType.CONFIRMATION,text,ButtonType.YES,ButtonType.CANCEL);dialog.setHeaderText("Xác nhận thao tác ca thi");if(dialog.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.YES)run(operation);
 }
 private void moderate(boolean suspend) {
  var row=clients.getSelectionModel().getSelectedItem();if(row==null){status.setText("Chọn dòng sinh viên trước.");return;}long attempt=row.path("AttemptID").asLong();int host=host();
  TextInputDialog dialog=new TextInputDialog();dialog.setTitle(suspend?"Ngắt phiên / Đình chỉ":"Cho phép tiếp tục");dialog.setHeaderText("Sinh viên "+row.path("StudentID").asText()+" · lượt #"+attempt+" · ca #"+host);dialog.setContentText("Lý do (bắt buộc):");
  ((Button)dialog.getDialogPane().lookupButton(ButtonType.OK)).setText(suspend?"Xác nhận đình chỉ":"Xác nhận cho tiếp tục");
  dialog.showAndWait().ifPresent(reason->run(()->{if(suspend)engine().suspend(admin,host,attempt,reason);else engine().allowResume(admin,host,attempt,reason);return null;}));
 }
 private void run(Callable<?> operation){background.execute(()->{try{operation.call();refresh();}catch(Exception failure){String message=failure instanceof Protocol.Fault f?Errors.message(f.code):"Thao tác chưa được xác nhận. Kiểm tra database và trạng thái ca.";Platform.runLater(()->status.setText(message));}});}
 private static String time(long millis){return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss"));}
 private static String servicesClock(long seconds){return String.format("%02d:%02d",seconds/60,seconds%60);}
 public void close(){disposed=true;background.shutdownNow();}
}

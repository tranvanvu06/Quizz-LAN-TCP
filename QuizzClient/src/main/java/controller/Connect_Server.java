package controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import services.*;
import utils.Notification;

public class Connect_Server implements Initializable {
    public static StartClient client;
    static String lastStudent="",lastHost="127.0.0.1",lastPort="2000",lastHostId="";
    @FXML private TextField tf_StudentID_Connect,tf_IPAdresss_Connect,tf_Port_Connect,tf_HostExamID_Connect;
    @FXML private PasswordField pf_Password_Connect;
    @FXML private CheckBox cb_ObservationConsent;
    @FXML private Label lb_ConnectStatus;
    @Override public void initialize(java.net.URL url,java.util.ResourceBundle bundle){tf_StudentID_Connect.setText(lastStudent);tf_IPAdresss_Connect.setText(lastHost);tf_Port_Connect.setText(lastPort);tf_HostExamID_Connect.setText(lastHostId);}
    @FXML void btn_StartExam_Connect(ActionEvent event) {
        String id=tf_StudentID_Connect.getText().trim(),host=tf_IPAdresss_Connect.getText().trim(),password=pf_Password_Connect.getText();int port;Integer expected;
        try {
            port=Integer.parseInt(tf_Port_Connect.getText().trim());if(port<1 || port>65535 || id.isEmpty() || id.length()>10 || host.isEmpty() || password.isEmpty() || !cb_ObservationConsent.isSelected())throw new IllegalArgumentException();
            expected=tf_HostExamID_Connect.getText().isBlank()?HostBinding.load(host,port):Integer.valueOf(tf_HostExamID_Connect.getText().trim());
            if(expected!=null && expected<1)throw new IllegalArgumentException();
        }catch(Exception failure){Notification.Error("Kết nối","Nhập mã SV, mật khẩu, IP, cổng 1–65535; xác nhận đã đọc thông báo. Mã ca nếu nhập phải là số dương.");return;}
        Node button=(Node)event.getSource();button.setDisable(true);lb_ConnectStatus.setText("Đang kết nối và xác thực...");
        if(client!=null)client.close();client=new StartClient(id,password,host,port,expected);pf_Password_Connect.clear();
        lastStudent=id;lastHost=host;lastPort=Integer.toString(port);
        client.whenReady().whenComplete((state,failure)->Platform.runLater(()->{
            button.setDisable(false);
            if(failure!=null){lb_ConnectStatus.setText(failure.getMessage());return;}
            try {
                lastHostId=state.path("hostExamId").asText();HostBinding.save(host,port,Integer.parseInt(lastHostId));
                Parent root=FXMLLoader.load(getClass().getResource("/ui/take-the-exam+submit.fxml"));button.getScene().setRoot(root);
            }catch(Exception failed){client.close();lb_ConnectStatus.setText("Không mở/lưu được cấu hình màn hình thi. Kiểm tra quyền thư mục dữ liệu Client.");}
        }));
    }
}

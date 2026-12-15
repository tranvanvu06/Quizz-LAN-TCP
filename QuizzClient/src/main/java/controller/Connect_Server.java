package controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import services.*;

public class Connect_Server implements Initializable {
    public static StartClient client;
    private static String verifiedStudent="";
    static String lastStudent="",lastHost="127.0.0.1",lastPort="2000",lastHostId="";
    @FXML private TextField tf_StudentID_Connect,tf_IPAdresss_Connect,tf_Port_Connect,tf_HostExamID_Connect;
    @FXML private PasswordField pf_Password_Connect;
    @FXML private CheckBox cb_ObservationConsent;
    @FXML private Label lb_ConnectStatus,studentError,passwordError,endpointError,hostError,consentError;
    @FXML private Button loginButton;
    @FXML private ScrollPane loginScroll;
    @FXML private javafx.scene.layout.StackPane loginStage;
    private boolean connecting;
    public static String verifiedStudent(){return verifiedStudent;}
    @Override public void initialize(java.net.URL url,java.util.ResourceBundle bundle){
        loginScroll.viewportBoundsProperty().addListener((o,a,b)->loginStage.setMinHeight(b.getHeight()));
        tf_StudentID_Connect.setText(lastStudent);tf_IPAdresss_Connect.setText(lastHost);tf_Port_Connect.setText(lastPort);tf_HostExamID_Connect.setText(lastHostId);
    }
    private boolean error(Label label,String message,Control... fields){
        boolean invalid=!message.isEmpty();label.setText(message);label.setVisible(invalid);label.setManaged(invalid);
        for(Control field:fields){field.getStyleClass().remove("invalid");if(invalid)field.getStyleClass().add("invalid");}
        return invalid;
    }
    @FXML void btn_StartExam_Connect(ActionEvent event) {
        if(connecting)return;
        String id=tf_StudentID_Connect.getText().trim(),host=tf_IPAdresss_Connect.getText().trim(),password=pf_Password_Connect.getText();
        int port=0;Integer expected=null;boolean bad=false;
        bad|=error(studentError,id.isEmpty()||id.length()>10?"Nhập mã sinh viên (tối đa 10 ký tự).":"",tf_StudentID_Connect);
        bad|=error(passwordError,password.isEmpty()?"Nhập mật khẩu tài khoản thi, không phải PIN workspace.":"",pf_Password_Connect);
        try{port=Integer.parseInt(tf_Port_Connect.getText().trim());if(port<1||port>65535||host.isEmpty())throw new IllegalArgumentException();
            bad|=error(endpointError,"",tf_IPAdresss_Connect,tf_Port_Connect);
        }catch(Exception e){bad|=error(endpointError,"Nhập địa chỉ Server và cổng từ 1 đến 65535.",tf_IPAdresss_Connect,tf_Port_Connect);}
        try{expected=tf_HostExamID_Connect.getText().isBlank()?null:Integer.valueOf(tf_HostExamID_Connect.getText().trim());if(expected!=null&&expected<1)throw new IllegalArgumentException();bad|=error(hostError,"",tf_HostExamID_Connect);
        }catch(Exception e){bad|=error(hostError,"Mã ca phải là số nguyên dương.",tf_HostExamID_Connect);}
        bad|=error(consentError,cb_ObservationConsent.isSelected()?"":"Cần đọc và xác nhận thông báo trước khi đăng nhập.");
        if(bad)return;
        // Reading the existing binding preserves its IP/port/HostExamID recovery rules.
        try{if(expected==null)expected=HostBinding.load(host,port);}catch(Exception failure){status("Không đọc được mã ca đã ghi nhớ. Kiểm tra thư mục dữ liệu Client.");return;}
        connecting=true;loginButton.setDisable(true);loginButton.setText("Đang xác thực…");status("Đang kết nối và xác thực với Server…");
        verifiedStudent="";if(client!=null)client.close();
        StartClient attempt=new StartClient(id,password,host,port,expected);client=attempt;pf_Password_Connect.clear();
        lastStudent=id;lastHost=host;lastPort=Integer.toString(port);final int endpoint=port;
        attempt.whenReady().whenComplete((state,failure)->Platform.runLater(()->{
            if(client!=attempt)return;
            connecting=false;loginButton.setDisable(false);loginButton.setText("Đăng nhập / Tiếp tục bài");
            if(failure!=null){status(failure.getMessage());return;}
            try {
                lastHostId=state.path("hostExamId").asText();HostBinding.save(host,endpoint,Integer.parseInt(lastHostId));
                // AUTH succeeded for this exact StudentID; v2 does not send a full name.
                verifiedStudent=id;
                Parent root=FXMLLoader.load(getClass().getResource("/ui/take-the-exam+submit.fxml"));loginButton.getScene().setRoot(root);
            }catch(Exception failed){attempt.close();verifiedStudent="";status("Không mở/lưu được màn hình thi. Kiểm tra quyền thư mục dữ liệu Client.");}
        }));
    }
    private void status(String text){lb_ConnectStatus.setText(text==null?"Chưa xác thực được. Kiểm tra ca thi với giám thị.":text);lb_ConnectStatus.setVisible(true);lb_ConnectStatus.setManaged(true);loginScroll.setVvalue(0);}
}

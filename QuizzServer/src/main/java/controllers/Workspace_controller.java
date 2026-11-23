package controllers;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javafx.util.StringConverter;
import model.Workspace;
import services.WorkspaceManager;
import utils.CheckTextField;
import utils.Notification;

public class Workspace_controller implements Initializable {
    public static exam.WorkspaceAuthority.Admin unlockedAdmin;
    @FXML private TextField tf_ProctorName;
    @FXML private Label lb_ExamRuntimeStatus;

    // StackPane
    @FXML
    private TextField tf_PIN_StackPane;

    @FXML
    private ComboBox<Workspace> ComboBox_WorkSpace_StackPane;

    // Anchor Archive
    @FXML
    private AnchorPane archive_WorkSpace;

    @FXML
    private Label lb_WorkSpace_Name_Archive;

    @FXML
    private Label lb_WorkSpaceID_Archive;

    @FXML
    private TextField tf_WorkSpace_Name_Archive;

    @FXML
    private Label lb_Workspace_ConfirmName_Archive;

    // Anchor Rename
    @FXML
    private AnchorPane rename_WorkSpace;

    @FXML
    private Label lb_WorkSpace_Name_Rename;

    @FXML
    private Label lb_WorkSpaceID_Rename;

    @FXML
    private TextField tf_WorkSpace_Name_Rename;

    // Anchor Set Up
    @FXML
    private AnchorPane create_new_WorkSpace;

    @FXML
    private TextField tf_WorkSpaceName_SetUp;

    @FXML
    private TextField tf_PIN_SetUp;

    @FXML
    private TextField tf_Comfirm_PIN_SetUp;

    // Manager Workspace
    public static WorkspaceManager workspaceManager = WorkspaceManager.getInstance();

    private List<Workspace> allListWorkspaces = new java.util.ArrayList<>();

    @FXML
    private Label lb_WorkspaceLoadStatus;

    public static int current_WorkSpaceID = 0;
    public static String currentWorkspaceName = "";
    private long workspaceLoadVersion;

    private static int indexComboBox = 0;

    // Function Archive

    @FXML
    void btn_archive_WorkSpace_Hidden(ActionEvent event) {

        Workspace workspace_comboBox = ComboBox_WorkSpace_StackPane.getValue();

        if (workspace_comboBox == null) {
            Notification.Error("Lỗi", "Chọn workspace trước.");
            return;
        }
        archive_WorkSpace.setVisible(true);

        tf_WorkSpace_Name_Archive.clear();

        Workspace workspace_Archive = workspace_comboBox;

        String workSpaceID = String.valueOf(workspace_comboBox.getWorkspaceId());
        String workSpace_Name = workspace_Archive.getWorkspaceName();

        lb_WorkSpace_Name_Archive.setText(workSpace_Name);
        lb_WorkSpaceID_Archive.setText("Mã: " + workSpaceID);
        lb_Workspace_ConfirmName_Archive.setText("Để xác nhận, nhập \" " + workSpace_Name + " \" vào ô bên dưới");

    }

    @FXML
    void btn_archive_WorkSpace(ActionEvent event) {
        Workspace workspace_comboBox = ComboBox_WorkSpace_StackPane.getValue();

        if (workspace_comboBox == null) {
            Notification.Error("Lỗi", "Chọn workspace trước.");
            return;
        }

        Workspace workSpace_Name_Archive = workspace_comboBox;

        String workSpace_Name_Archive_String = workSpace_Name_Archive.getWorkspaceName();
        String workSpace_Name_Archive_Comfirm = tf_WorkSpace_Name_Archive.getText();

        if (!workSpace_Name_Archive_Comfirm.equalsIgnoreCase(workSpace_Name_Archive_String)) {
            Notification.Error("Lỗi", "Tên workspace xác nhận chưa khớp.");
            return;
        }

        // Func Archive workspace here
        utils.UiJobs.run(archive_WorkSpace, () -> workspaceManager.archiveWorkspace(workSpace_Name_Archive), isSuccess -> {
        if (!isSuccess) {
            Notification.Error("Lỗi", "Archive workspace failed!");
            return;
        }

        Notification.Infomation("Thành công", "Archive workspace successfully!");

        ComboBox_WorkSpace_StackPane.getItems().remove(workspace_comboBox);
        allListWorkspaces.removeIf(w -> w.getWorkspaceId() == workspace_comboBox.getWorkspaceId());
        archive_WorkSpace.setVisible(false);
        });
    }

    // Function Set Up
    @FXML
    void btn_create_WorkSpace(ActionEvent event) {

        //
        String workSpace_Name = tf_WorkSpaceName_SetUp.getText();
        String workSpace_PIN = tf_PIN_SetUp.getText();
        String comfrimWorkSpace_PIN = tf_Comfirm_PIN_SetUp.getText();

        if (workSpace_Name.length() == 0 || workSpace_Name == null || workSpace_Name == "") {
            Notification.Error("Lỗi", "Nhập tên workspace.");
            return;
        }
        if (workSpace_Name.length() > 100) {
            Notification.Error("Lỗi", "Workspace name is too long!");
            return;
        }

        if (workSpace_PIN.length() == 0 || workSpace_PIN == null || workSpace_PIN == "") {
            Notification.Error("Lỗi", "Please enter workspace PIN!");
            return;
        }
        if (workSpace_PIN.length() < 6) {
            Notification.Error("Lỗi", "Mã bảo vệ phải có 6 chữ số.");
            return;
        }

        if (!workSpace_PIN.equals(comfrimWorkSpace_PIN)) {
            Notification.Error("Lỗi", "Mã bảo vệ workspace không khớp.");
            return;
        }

        Workspace workspace = new Workspace(0, workSpace_PIN, workSpace_Name, false);
        // Func Create new workspace here
        utils.UiJobs.run(create_new_WorkSpace, () -> workspaceManager.setUpWorkspace(workspace), isSuccess -> {
        if (!isSuccess) {
            Notification.Error("Lỗi", "Workspace name already exists!");
            return;
        }
        allListWorkspaces.add(workspace);

        Workspace workspace_add_ComboBox = workspace;

        ComboBox_WorkSpace_StackPane.getItems().add(workspace_add_ComboBox);

        Notification.Infomation("Thành công", "Đã tạo workspace.");

        btn_cancel_NewWorkSpace(event);
        });
    }

    @FXML
    void btn_setUpNewWorkSpace_Hidden(ActionEvent event) {
        create_new_WorkSpace.setVisible(true);
    }

    // Function Rename
    @FXML
    void btn_rename_WorkSpace_Hidden(ActionEvent event) {

        Workspace workspace_comboBox = ComboBox_WorkSpace_StackPane.getValue();

        if (workspace_comboBox == null) {
            Notification.Error("Lỗi", "Chọn workspace trước.");
            return;
        }
        rename_WorkSpace.setVisible(true);

        tf_WorkSpace_Name_Rename.clear();

        Workspace workspace_Rename = workspace_comboBox;

        String workSpaceID = String.valueOf(workspace_comboBox.getWorkspaceId());
        String workSpace_Name = workspace_Rename.getWorkspaceName();

        lb_WorkSpace_Name_Rename.setText(workSpace_Name);
        lb_WorkSpaceID_Rename.setText("Mã: " + workSpaceID);

    }

    @FXML
    void btn_rename_WorkSpace(ActionEvent event) {

        Workspace workspace_comboBox = ComboBox_WorkSpace_StackPane.getValue();

        if (workspace_comboBox == null) {
            Notification.Error("Lỗi", "Chọn workspace trước.");
            return;
        }

        Workspace workspace_Rename = workspace_comboBox;

        String workSpace_Name_Replace = tf_WorkSpace_Name_Rename.getText();

        if (workSpace_Name_Replace.length() == 0 || workSpace_Name_Replace == null || workSpace_Name_Replace == "") {
            Notification.Error("Lỗi", "Nhập tên workspace.");
            return;
        }
        if (workSpace_Name_Replace.length() > 191) {
            Notification.Error("Lỗi", "Workspace name is too long!");
            return;
        }
        workspace_Rename.setWorkspaceName(workSpace_Name_Replace);

        // Func Rename workspace here
        utils.UiJobs.run(rename_WorkSpace, () -> workspaceManager.renameWorkspace(workspace_Rename), isSuccess -> {
        if (!isSuccess) {
            Notification.Error("Lỗi", "Workspace name already exists!");
            return;
        }

        ComboBox_WorkSpace_StackPane.getItems().set(indexComboBox, workspace_Rename);

        Notification.Infomation("Thành công", "Rename workspace successfully!");

        btn_cancel_NewWorkSpace(event);

        });
    }

    // Function Continue
    @FXML
    void btn_continue_WorkSpace(ActionEvent event) {
        Workspace workspace_comboBox = ComboBox_WorkSpace_StackPane.getValue();

        if (workspace_comboBox == null) {
            Notification.Error("Lỗi", "Chọn workspace trước.");
            return;
        }
        Workspace workspace_Continue = workspace_comboBox;

        if (tf_PIN_StackPane.getText().length() == 0 || tf_PIN_StackPane.getText() == null
                || tf_PIN_StackPane.getText() == "") {
            Notification.Error("Lỗi", "Nhập mã bảo vệ của workspace.");
            return;
        }

        if (!tf_PIN_StackPane.getText().equals(workspace_Continue.getPin())) {
            Notification.Error("Lỗi", "Mã bảo vệ workspace không khớp.");
            return;
        }

        String pin=tf_PIN_StackPane.getText(),name=tf_ProctorName.getText();
        Node source=event.getSource() instanceof Node n?n:null;
        utils.UiJobs.run(source,()->exam.WorkspaceAuthority.unlock(workspace_Continue.getWorkspaceId(),pin,name),admin->{
            unlockedAdmin=admin;current_WorkSpaceID=workspace_Continue.getWorkspaceId();currentWorkspaceName=workspace_Continue.getWorkspaceName();
            Student_controller.student_list=null;Subject_controller.question_list=null;
            try {Parent root=FXMLLoader.load(getClass().getResource("/ui/screencontainer.fxml"));source.getScene().setRoot(root);}
            catch(IOException failure){Notification.Error("Giao diện","Không mở được workspace. Kiểm tra tài nguyên của Server v2.");}
        },failure->Notification.Error("Workspace",failure instanceof quizz.protocol.Protocol.Fault f?quizz.protocol.Errors.message(f.code):"Không mở khóa được workspace. Kiểm tra database."));

    }

    // Function shared
    @FXML
    void btn_cancel_NewWorkSpace(ActionEvent event) {
        create_new_WorkSpace.setVisible(false);
        archive_WorkSpace.setVisible(false);
        rename_WorkSpace.setVisible(false);
    }
    /*------------------------------------------------------------ */

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setTextField();
        loadComboBox_WorkSpace();
        utils.UiJobs.run(null,utils.DatabaseStatus::read,message->{if(lb_ExamRuntimeStatus!=null)lb_ExamRuntimeStatus.setText(message);});
    }

    // set Up TextField
    void setTextField() {
        // Limit length
        int maxLength_PIN = 6;
        CheckTextField.limitCharTextField(tf_PIN_SetUp, maxLength_PIN);
        CheckTextField.limitCharTextField(tf_Comfirm_PIN_SetUp, maxLength_PIN);
        CheckTextField.limitCharTextField(tf_PIN_StackPane, maxLength_PIN);
        // set PIN not char
        CheckTextField.notCharTextField(tf_PIN_SetUp);
        CheckTextField.notCharTextField(tf_Comfirm_PIN_SetUp);
        CheckTextField.notCharTextField(tf_PIN_StackPane);
    }

    void loadComboBox_WorkSpace() {

        // Convert Display
        ComboBox_WorkSpace_StackPane.setConverter(new StringConverter<Workspace>() {
            @Override
            public String toString(Workspace workspace) {
                return workspace == null ? "" : workspace.getWorkspaceName();
            }

            @Override
            public Workspace fromString(String workspace) {
                return null;
            }
        });

        // set OnAction
        ComboBox_WorkSpace_StackPane.setOnAction(event -> {
            indexComboBox = ComboBox_WorkSpace_StackPane.getSelectionModel().getSelectedIndex();
        });
        reloadWorkspaces(null);
    }

    @FXML
    void reloadWorkspaces(ActionEvent event) {
        Workspace selected=ComboBox_WorkSpace_StackPane.getValue();long version=++workspaceLoadVersion;
        lb_WorkspaceLoadStatus.setText("Đang tải workspace...");
        utils.UiJobs.run(ComboBox_WorkSpace_StackPane,()->{utils.AdminData.refresh();return workspaceManager.getAllWorkspace();},loaded->{
            if(version!=workspaceLoadVersion)return;
            allListWorkspaces=loaded;ComboBox_WorkSpace_StackPane.getItems().setAll(loaded);
            if(selected!=null)loaded.stream().filter(w->w.getWorkspaceId()==selected.getWorkspaceId()).findFirst().ifPresent(ComboBox_WorkSpace_StackPane::setValue);
            lb_WorkspaceLoadStatus.setStyle("-fx-text-fill:#667085;");
            lb_WorkspaceLoadStatus.setText(loaded.isEmpty()?"Workspace chưa có dữ liệu hoạt động.":"Đã tải "+loaded.size()+" workspace.");
        },failure->{
            if(version!=workspaceLoadVersion)return;
            allListWorkspaces=new java.util.ArrayList<>();ComboBox_WorkSpace_StackPane.getItems().clear();
            lb_WorkspaceLoadStatus.setStyle("-fx-text-fill:#b42318;");
            lb_WorkspaceLoadStatus.setText("Không tải được workspace. Kiểm tra cấu hình Server rồi bấm Nạp lại workspace.");
        });
    }
}

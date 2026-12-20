package controllers;

import java.io.IOException;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.AnchorPane;

public class Screencontainer_controller implements javafx.fxml.Initializable {
    @FXML private javafx.scene.control.Label lb_CurrentWorkspace;
    @FXML private javafx.scene.control.Label lb_DatabaseStatus;
    @Override public void initialize(java.net.URL location, java.util.ResourceBundle resources) {
        lb_CurrentWorkspace.setText("Workspace: "+Workspace_controller.currentWorkspaceName+" (#"+Workspace_controller.current_WorkSpaceID+")");
        utils.UiJobs.run(null,utils.DatabaseStatus::read,lb_DatabaseStatus::setText);
        btn_exam_screen(new ActionEvent());
    }

    private Parent root = null;
    private long navigationVersion;

    @FXML
    private Button student_screen_id = new Button();

    @FXML
    private Button subject_screen_id = new Button();

    @FXML
    private Button exam_screen_id = new Button();

    @FXML
    private Button lockworkspace_screen_id = new Button();

    @FXML
    public AnchorPane mainbody = new AnchorPane();

    private String hover_btn = "-fx-background-color: #dbe8ff; -fx-text-fill:#2970ff";

    private String unhover_btn = "-fx-background-color: #ffffff; -fx-text-fill:#667085";

    public AnchorPane getMainbody() {
        return mainbody;
    }

    @FXML private Button statistics_screen_id;
    private statistics.StatisticsPane statisticsPane;
    private void disposeStatistics(){if(statisticsPane!=null){statisticsPane.close();statisticsPane=null;}}
    void setBackGround_Button(Button selected,Button... unused) {
        for(Button button:new Button[]{student_screen_id,subject_screen_id,exam_screen_id,statistics_screen_id}){
            button.setStyle("");button.getStyleClass().remove("nav-selected");
        }
        selected.getStyleClass().add("nav-selected");
    }
    @FXML void btn_statistics_screen(ActionEvent event){
        ++navigationVersion;disposeStatistics();setBackGround_Button(statistics_screen_id);
        statisticsPane=new statistics.StatisticsPane(Workspace_controller.unlockedAdmin,Workspace_controller.current_WorkSpaceID);
        AnchorPane.setTopAnchor(statisticsPane,0.0);AnchorPane.setBottomAnchor(statisticsPane,0.0);AnchorPane.setLeftAnchor(statisticsPane,0.0);AnchorPane.setRightAnchor(statisticsPane,0.0);
        mainbody.getChildren().setAll(statisticsPane);
    }

    @FXML
    void btn_exam_screen(ActionEvent event) {
        setBackGround_Button(exam_screen_id, subject_screen_id, student_screen_id);
        String url_ui = "/ui/exam-management.fxml";
        load_Scene_AnchorPane(url_ui);
    }

    @FXML
    void btn_student_screen(ActionEvent event) {
        setBackGround_Button(student_screen_id, subject_screen_id, exam_screen_id);
        String url_ui = "/ui/student-management.fxml";
        load_Scene_AnchorPane(url_ui);
    }

    @FXML
    void btn_subject_screen(ActionEvent event) {
        setBackGround_Button(subject_screen_id, exam_screen_id, student_screen_id);
        String url_ui = "/ui/subject-management.fxml";
        load_Scene_AnchorPane(url_ui);
    }

    @FXML
    void btn_lockworkspace_screen(ActionEvent event) {
        disposeStatistics();++navigationVersion;
        exam.WorkspaceAuthority.lock(Workspace_controller.unlockedAdmin);
        Workspace_controller.unlockedAdmin=null;
        try {
            root = (Parent) FXMLLoader.load(getClass().getResource("/ui/workspace-management.fxml"));
            ((Node) event.getSource()).getScene().setRoot(root);
        } catch (IOException e) {
            System.out.println("Error in loading screencontainer_controller btn_lockworkspace_screen");
            e.printStackTrace();
        }
    }

    public void setAnchor(AnchorPane insidePane) {
        AnchorPane.setTopAnchor(insidePane, 0.0);
        AnchorPane.setBottomAnchor(insidePane, 0.0);
        AnchorPane.setRightAnchor(insidePane, 0.0);
        AnchorPane.setLeftAnchor(insidePane, 0.0);
    }

    public void load_Scene_AnchorPane(String url_ui) {

        disposeStatistics();
        long version=++navigationVersion;
        utils.UiJobs.run(mainbody,utils.AdminData::refresh,ignored->{
            if(version!=navigationVersion)return;
            try {AnchorPane insidePane=new FXMLLoader(getClass().getResource(url_ui)).load();setAnchor(insidePane);mainbody.getChildren().setAll(insidePane);}
            catch(IOException failure){utils.Notification.Error("Giao diện","Không tải được màn hình của Server v2.");}
        });
    }

}

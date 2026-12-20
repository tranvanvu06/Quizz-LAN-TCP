package controllers;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.awt.Desktop;
import java.util.ResourceBundle;
import components.Answer_card;
import components.Exam_card;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import model.Answer;
import model.Answer_Select;
import model.Exam;
import model.Group;
import model.HostExam;
import model.Question;
import model.Question_Submiss;
import model.Student;
import model.Subject;
import model.Submission;
import services.ExamManager;
import services.GroupManager;
import services.HostExamManager;
import services.QuestionManager;
import services.StartServer;
import exam.*;
import quizz.protocol.*;
import javafx.application.Platform;
import services.StudentManager;
import services.SubjectManager;
import services.SubmissionManager;
import utils.CheckCheckBox;
import utils.CheckTextField;
import utils.Notification;
import utils.OpenFileExplorer;

public class Exam_controller implements Initializable {
    // FlowPane Main
    @FXML
    private FlowPane flowpane_mainbody;

    @FXML
    private ComboBox<Subject> ComboBox_Subject_AllExam = new ComboBox<Subject>();

    @FXML
    private ComboBox<String> ComboBox_Host_ExamAll = new ComboBox<String>();

    @FXML
    private Label lb_ExamConfirm_ExamManagement;

    // Stack Archive
    @FXML
    private StackPane archive_NewExam;

    @FXML
    private Label lb_ExamName_ExamManagement;

    @FXML
    private Label lb_ExamID_ExamManagement;

    @FXML
    private TextField tf_ExanName_Comfirm_ExamManagement;

    // AnchorPane Create New Exam
    @FXML
    private AnchorPane AnchorPane_newExam_ExamManagement;

    @FXML
    private TextField tf_ExamName_newExam_ExamManagement;

    @FXML
    private ComboBox<Subject> ComboBox_SubejctName_newExam_ExamManagement = new ComboBox<Subject>();

    @FXML
    private TableView<Question> tableView_QuestionBank_ExamManagement = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_ColumnQuestion_ExamManagement = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_ColumnQuestion_ExamManagement = new TableColumn<Question, String>();

    @FXML
    private TableView<Question> tableView_ExamQuestion_ExamManagement = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_ColumnQuestionExam_ExamManagement = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_ColumnQuestionExam_ExamManagement = new TableColumn<Question, String>();

    @FXML
    private Label lb_totalQuestionBank_ExamManagement = new Label();

    @FXML
    private Label lb_totalExamQuestion_ExamManagement = new Label();

    @FXML
    private TextArea txtArea_Description_ExamManagement = new TextArea();

    // AnchorPane Detail Exam
    @FXML
    private AnchorPane AnchorPane_detailExam_ExamManagement;

    @FXML
    private AnchorPane AnchorPane_viewAllSubmission_detailExam_ExamManagement;

    @FXML
    private AnchorPane AnchorPane_editExam_detailExam_ExamManagement;

    @FXML
    private AnchorPane AnchorPane_hostExam_detailExam_ExamManagement;

    // Stack Pane Question Detail
    @FXML
    private StackPane detailQuestion_ExamManagement;

    @FXML
    private TextArea txtArea_ContentQuestion_detailQuestion_ExamManagement = new TextArea();

    @FXML
    private CheckBox checkbox_MultipleAnswers_detailQuestion_ExamManagement = new CheckBox();

    @FXML
    private Button btn_AddAnswer_detailQuestion_Hidden = new Button();

    @FXML
    private Button btn_SaveChange_ExamManagement = new Button();

    // =============================
    // Table View Question Detail

    @FXML
    private TableView<Question> tableView_QuestionExam_ExamDetail_ExamManagement = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_ColumnQuestionExam = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_ColumnQuestionExam = new TableColumn<Question, String>();

    @FXML
    private Label lb_totalQuestion_ExamDetail_ExamManagement = new Label();

    @FXML
    private TextField tf_searchQuestion_ExamManagement = new TextField();

    @FXML
    private TextField tf_ExamName_ExamDetail_ExamManagement = new TextField();

    @FXML
    private TextField tf_SubjectName_ExamDetaiL_ExamManagement = new TextField();

    @FXML
    private TextArea txtArea_Desc_ExamDetail_ExamManagement = new TextArea();

    @FXML
    private VBox VBox_detailQuestion_ExamManagement = new VBox();
    // =============================
    // EXAM EDIT

    @FXML
    private TextField tf_SearchQuestion_EditExam = new TextField();

    @FXML
    private TextField tf_ExamName_EditExam_ExamManagement = new TextField();

    @FXML
    private ComboBox<Subject> ComboBox_Subject_EditExam_ExamMannagement = new ComboBox<Subject>();

    @FXML
    private TextArea txtArea_Desc_EditExam_ExamManagement = new TextArea();

    @FXML
    private TableView<Question> tableView_QuestionBank_EditExam = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_Column_QuestionBank_EditExam = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_Column_QuestionBank_EditExam = new TableColumn<Question, String>();

    @FXML
    private TableView<Question> tableView_QuestionExam_EditExam = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_Coulmn_QuestionExam_EditExam = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_Coulmn_QuestonExam_EditExam = new TableColumn<Question, String>();

    @FXML
    private Label lb_totalQuestionBank_EditExam = new Label();

    @FXML
    private Label lb_totalQuestionExam_EditExam = new Label();

    // ===== Submission Detail ========================
    @FXML
    private AnchorPane Anchor_submissionDetail_detailExam_ExamManagement;

    // ===== Host Exam ========================

    @FXML
    private TextField tf_IPAddress_HostExam = new TextField();

    @FXML
    private ComboBox<Group> ComboBox_Group_HostExam = new ComboBox<Group>();

    @FXML
    private Label lb_ExamName_SubjectName_HostExam = new Label();

    @FXML
    private TextField tf_TimeLimit_HostExam = new TextField();

    @FXML
    private TextField tf_MaxCore_HostExam = new TextField();

    @FXML
    private CheckBox checkBox_Shuffle_HostExam = new CheckBox();

    @FXML
    private TextField tf_Port_HostExam = new TextField();

    @FXML
    private AnchorPane AnchorPane_StartTest_HostExam;

    @FXML
    private AnchorPane AnchorPane_Testing_HostExam;

    // ============ View All Submission ========================
    @FXML
    private Label lb_totalSubmission_All = new Label();

    @FXML
    private TextField tf_SearchSubmiss_All = new TextField();

    @FXML
    private TableView<Submission> tableView_AllSubmiss_All = new TableView<Submission>();

    @FXML
    private TableColumn<Submission, Integer> ID_Submiss_All = new TableColumn<Submission, Integer>();

    @FXML
    private TableColumn<Submission, Integer> Student_Submiss_All = new TableColumn<Submission, Integer>();

    @FXML
    private TableColumn<Submission, Integer> TimeTaken_Submiss_All = new TableColumn<Submission, Integer>();

    @FXML
    private TableColumn<Submission, Float> Score_Submiss_All = new TableColumn<Submission, Float>();

    // ============ View DEtail Submission ========================

    @FXML
    private Label lb_StudentName_SubDetail = new Label();

    @FXML
    private Label lb_StudentID_SubDetail = new Label();

    @FXML
    private Label lb_Score_SubDetail = new Label();

    @FXML
    private Label lb_TimeTaken_SubDetail = new Label();

    @FXML
    private TableView<Question_Submiss> tableView_SubDetail = new TableView<Question_Submiss>();

    @FXML
    private TableColumn<Question_Submiss, Integer> ID_SubDetail = new TableColumn<Question_Submiss, Integer>();

    @FXML
    private TableColumn<Question_Submiss, String> Question_SubDetail = new TableColumn<Question_Submiss, String>();

    @FXML
    private TableColumn<Question_Submiss, String> Chosen_SubDetail = new TableColumn<Question_Submiss, String>();

    @FXML
    private TableColumn<Question_Submiss, String> Correct_SubDetail = new TableColumn<Question_Submiss, String>();

    private Submission selectedSubmission = new Submission();

    // ====== TESTING ===========================

    private static StartServer startServer;
    @FXML private javafx.scene.layout.VBox sessionDashboardContainer;
    private ExamSessionPane sessionPane;
    @FXML private ComboBox<HostExam> ComboBox_HostExam_Submissions;
    @FXML private TableColumn<Submission, Integer> HostExam_Submiss_All;

    public static boolean isExamRunning() { return ExamRuntime.exists(); }
    public static void closeActiveServer() { ExamRuntime.shutdown(); }
    @FXML void btn_OpenDashboard(ActionEvent event) {
        setUIAnchorCurrent(AnchorPane_hostExam_detailExam_ExamManagement);
        AnchorPane_StartTest_HostExam.setVisible(false); AnchorPane_StartTest_HostExam.setManaged(false);
        AnchorPane_Testing_HostExam.setVisible(true); AnchorPane_Testing_HostExam.setManaged(true);
        if(sessionPane!=null)sessionPane.close();
        sessionPane=new ExamSessionPane(Workspace_controller.unlockedAdmin,Workspace_controller.current_WorkSpaceID,null);
        sessionDashboardContainer.getChildren().setAll(sessionPane);javafx.scene.layout.VBox.setVgrow(sessionPane,javafx.scene.layout.Priority.ALWAYS);
        lb_HostStatus.setText("Dịch vụ ca hoạt động độc lập với tab. Đóng ca/chốt bài khác với ngừng cổng hoặc thoát Server.");
    }

    private ArrayList<Submission> submissionsForSelection() {
        HostExam selected = ComboBox_HostExam_Submissions.getValue();
        return selected == null || selected.getHostExamId() == 0
                ? hostExamManager.getSubmissionsByExamId(exam_Current_SubjectManagement.getExamId())
                : hostExamManager.getSubmissionsByHostExamId(selected.getHostExamId());
    }

    @FXML
    void reloadSubmissionsForHostExam(ActionEvent event) {
        long version=++submissionLoadVersion;
        utils.UiJobs.run(tableView_AllSubmiss_All,utils.AdminData::refresh,ignored->{
            if(version!=submissionLoadVersion)return;
            ArrayList<Submission> submissions=submissionsForSelection();
            tableView_AllSubmiss_All.setItems(loadQuestion_tableViewALlSubmiss_All(submissions));
            lb_totalSubmission_All.setText("Tổng: "+submissions.size()+" bài nộp");
        });
    }


    StudentManager studentManager = StudentManager.getInstance();

    SubmissionManager submissionManager = SubmissionManager.getInstance();

    HostExamManager hostExamManager = HostExamManager.getInstance();

    ExamManager examManager = ExamManager.getInstance();

    SubjectManager subjectManager = SubjectManager.getInstance();

    GroupManager groupManager = GroupManager.getInstance();

    QuestionManager quesManager = QuestionManager.getInstance();

    Exam exam_Current_SubjectManagement = new Exam();

    Subject subject_Current_SubjectManagement = new Subject();

    public static Question questionSelected = new Question();

    int index_SubmissionSelected = 0;

    int index_QuestionSelected = 0;

    int indexSelected_AnchorPane_in_FlowPane = 0;

    int groupID_HostExam = 0;

    public static List<Exam> listExams = new ArrayList<Exam>();

    public List<Subject> listSubjects = new ArrayList<>();

    public static List<Question> listQuestions_ExamDetail;

    public ObservableList<Question> observableList_Question;

    public ObservableList<Submission> observableList_Submissions;

    @FXML private Label lb_ExamListStatus;
    @FXML private Label lb_NewExamStatus;
    @FXML private TextField tf_SearchQuestion_NewExam;
    @FXML private Label lb_HostStatus;
    @FXML private Label lb_HostConnectionInfo;
    @FXML private Label lb_HostRunningInfo;
    private java.util.Set<Integer> hostedExamIds = new java.util.HashSet<>();
    private List<Question> newExamBank = new ArrayList<>();
    private Integer newSubjectId;
    private Integer editSubjectId;
    private boolean filtersLoading;
    private long submissionLoadVersion;
    private boolean examLoadFailed;
    private boolean bankLoadFailed;
    AnchorPane UIAnchorCurrent = new AnchorPane();

    void LoadComboBox_newExam() {
        ComboBox_SubejctName_newExam_ExamManagement.getItems().setAll(listSubjects);
        ComboBox_SubejctName_newExam_ExamManagement.setConverter(subjectConverter(false));
        ComboBox_SubejctName_newExam_ExamManagement.getSelectionModel().clearSelection();
        newSubjectId = null;
        subject_Current_SubjectManagement = null;
    }

    @FXML
    void setOnAction_ComboBoxnewExam(ActionEvent event) {
        Subject selected = ComboBox_SubejctName_newExam_ExamManagement.getValue();
        Integer next = selected == null ? null : selected.getSubjectId();
        if (!java.util.Objects.equals(next, newSubjectId)) {
            tableView_ExamQuestion_ExamManagement.getItems().clear();
            lb_totalExamQuestion_ExamManagement.setText("Đề có 0 câu");
            lb_NewExamStatus.setText(newSubjectId == null ? "Chọn các dòng câu hỏi, rồi bấm Thêm câu đã chọn ↓."
                    : "Đã đổi môn: danh sách câu của đề đã được xóa để tránh trộn môn.");
        }
        newSubjectId = next;
        subject_Current_SubjectManagement = selected;
        tf_SearchQuestion_NewExam.clear();
        bankLoadFailed = false;
        try {
            newExamBank = selected == null ? new ArrayList<>() : quesManager.getAllQuestionsBySubject(next);
        } catch (RuntimeException failure) {
            newExamBank = new ArrayList<>(); bankLoadFailed = true;
            lb_NewExamStatus.setText("Không tải được câu hỏi. Kiểm tra database, sau đó chọn lại môn.");
        }
        searchNewExamQuestions(null);
    }

    @FXML
    void setOnAction_ComboBoxAllExams(ActionEvent event) {
        applyExamFilters();
    }

    @FXML
    void setOnAction_ComboBox_HostExamAll(ActionEvent event) {
        applyExamFilters();
    }

    public ObservableList<Question> loadQuestion_tableViewQuestionBank_QuestionManagement(List<Question> list) {

        observableList_Question = FXCollections.observableArrayList(list);

        ID_ColumnQuestion_ExamManagement.setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_ColumnQuestion_ExamManagement
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));

        return observableList_Question;

    }

    public ObservableList<Question> loadQuestion_tableViewQuestionExam_QuestionManagement(List<Question> list) {

        observableList_Question = FXCollections.observableArrayList(list);

        ID_ColumnQuestionExam_ExamManagement
                .setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_ColumnQuestionExam_ExamManagement
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));

        return observableList_Question;

    }

    public ObservableList<Question> loadQuestion_tableViewQuestionExamDetail_QuestionManagement(List<Question> list) {

        observableList_Question = FXCollections.observableArrayList(list);

        ID_ColumnQuestionExam
                .setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_ColumnQuestionExam
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));

        return observableList_Question;

    }

    public ObservableList<Question> loadQuestion_tableViewQuestionBank_EditExam(List<Question> list) {

        observableList_Question = FXCollections.observableArrayList(list);
        ID_Column_QuestionBank_EditExam.setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_Column_QuestionBank_EditExam
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));
        return observableList_Question;
    }

    public ObservableList<Question> loadQuestion_tableViewQuestionExam_EditExam(List<Question> list) {

        observableList_Question = FXCollections.observableArrayList(list);
        ID_Coulmn_QuestionExam_EditExam
                .setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_Coulmn_QuestonExam_EditExam
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));
        return observableList_Question;
    }

    public ObservableList<Submission> loadQuestion_tableViewALlSubmiss_All(List<Submission> list) {

        observableList_Submissions = FXCollections.observableArrayList(list);

        HostExam_Submiss_All.setCellValueFactory(new PropertyValueFactory<>("hostExamId"));
        ID_Submiss_All.setCellValueFactory(new PropertyValueFactory<Submission, Integer>("submissionId"));
        Student_Submiss_All.setCellValueFactory(new PropertyValueFactory<Submission, Integer>("studentId"));
        TimeTaken_Submiss_All.setCellValueFactory(new PropertyValueFactory<Submission, Integer>("timeTaken"));
        Score_Submiss_All.setCellValueFactory(new PropertyValueFactory<Submission, Float>("score"));

        return observableList_Submissions;
    }

    // Func Create New Exam
    @FXML
    void btn_newExam_Hidden_ExamManagement(ActionEvent event) {
        setUIAnchorCurrent(AnchorPane_newExam_ExamManagement);
        tf_ExamName_newExam_ExamManagement.clear();
        txtArea_Description_ExamManagement.clear();
        tableView_QuestionBank_ExamManagement.setItems(loadQuestion_tableViewQuestionBank_QuestionManagement(List.of()));
        tableView_ExamQuestion_ExamManagement.setItems(loadQuestion_tableViewQuestionExam_QuestionManagement(List.of()));
        tableView_ExamQuestion_ExamManagement.getItems().addListener((javafx.collections.ListChangeListener<Question>) c ->
                lb_totalExamQuestion_ExamManagement.setText("Đề có " + tableView_ExamQuestion_ExamManagement.getItems().size() + " câu"));
        lb_totalQuestionBank_ExamManagement.setText("Ngân hàng: 0 câu");
        lb_totalExamQuestion_ExamManagement.setText("Đề có 0 câu");
        lb_NewExamStatus.setText("Chọn môn → chọn dòng câu hỏi → Thêm câu đã chọn ↓ → Lưu đề.");
        LoadComboBox_newExam();
    }

    @FXML
    void btn_CreateExam_newExam_ExamManagement(ActionEvent event) {
        String examName = tf_ExamName_newExam_ExamManagement.getText();
        String desc = txtArea_Description_ExamManagement.getText();

        if (examName == null || examName.isBlank()) {
            Notification.Error("Lỗi", "Nhập tên đề thi.");
            return;
        }

        if (examName.length() > 191) {
            Notification.Error("Lỗi", "Exam name is too long");
            return;
        }
        if (subject_Current_SubjectManagement == null) {
            Notification.Error("Lỗi", "Chọn môn học trước.");
            return;
        }
        if (tableView_ExamQuestion_ExamManagement.getItems().size() == 0) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        List<Integer> listQuestionIds = new ArrayList<Integer>();

        for (Question question : tableView_ExamQuestion_ExamManagement.getItems()) {
            listQuestionIds.add(question.getQuestionId());
        }

        if (tableView_ExamQuestion_ExamManagement.getItems().stream()
                .anyMatch(question -> question.getSubjectId() != subject_Current_SubjectManagement.getSubjectId())) {
            Notification.Error("Lỗi", "Các câu trong đề phải thuộc môn đang chọn. Hãy chọn lại môn và câu hỏi.");
            return;
        }
        int examID = 0;

        Exam exam_current = new Exam(examID,
                subject_Current_SubjectManagement.getSubjectId(), examName, desc, listQuestionIds, false);

        utils.UiJobs.change(() -> examManager.createExam(exam_current), isCreateSuccess -> {

        if (!isCreateSuccess) {
            Notification.Error("Lỗi", "Không lưu được đề thi. Kiểm tra dữ liệu và kết nối database.");
            return;
        }

        Notification.Infomation("Thành công", "Đã lưu đề thi. Mở Chi tiết → Mở ca cho đề này để cho sinh viên kết nối.");

        AnchorPane_newExam_ExamManagement.setVisible(false);
        LoadListExam();
            });
    }

    @FXML
    void btn_ReturnExamQuesFromQuesBank(ActionEvent event) {
        ObservableList<Question> questionReturnQuestionBank = tableView_ExamQuestion_ExamManagement
                .getSelectionModel()
                .getSelectedItems();

        if (questionReturnQuestionBank == null || questionReturnQuestionBank.isEmpty()) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        tableView_ExamQuestion_ExamManagement
                .getItems().removeAll(questionReturnQuestionBank);


        lb_totalExamQuestion_ExamManagement.setText("Tổng: " + tableView_ExamQuestion_ExamManagement.getItems().size() + " câu");
    }

    @FXML
    void btn_SelectQuestionBankToExamQues(ActionEvent event) {

        ObservableList<Question> questionSelectInQuestionBank = tableView_QuestionBank_ExamManagement
                .getSelectionModel()
                .getSelectedItems();

        if (questionSelectInQuestionBank == null || questionSelectInQuestionBank.isEmpty()) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        for (Question question : questionSelectInQuestionBank)
            if (tableView_ExamQuestion_ExamManagement.getItems().stream().noneMatch(q -> q.getQuestionId() == question.getQuestionId()))
                tableView_ExamQuestion_ExamManagement.getItems().add(question);
        int total = tableView_ExamQuestion_ExamManagement.getItems().size();

        lb_totalExamQuestion_ExamManagement
                .setText("Tổng: " + total + " câu");

    }

    // Add group for flowpane
    public void add_Exam_FlowPane(Exam_card exam_card) {
        Insets margin = new Insets(12, 12, 0, 0);

        FlowPane.setMargin(exam_card.getExam_Instance(), margin);

        this.flowpane_mainbody.getChildren().add(exam_card.getExam_Instance());

        setAction_Archive(exam_card);
        setAction_Details(exam_card);

    }

    void setAction_Details(Exam_card exam) {
        exam.getDetails_btn().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {

                exam_Current_SubjectManagement = examManager.getExam(exam.getExam().getExamId());

                btn_details_Exam(event);

            }
        });
    }

    void setAction_Archive(Exam_card exam) {
        exam.getArchive_btn().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                archive_NewExam.setVisible(true);

                exam_Current_SubjectManagement = examManager.getExam(exam.getExam().getExamId());

                indexSelected_AnchorPane_in_FlowPane = flowpane_mainbody.getChildren()
                        .indexOf(exam.getExam_Instance());

                if (archive_NewExam.isVisible()) {
                    lb_ExamName_ExamManagement.setText("Tên đề: " + exam_Current_SubjectManagement.getName());
                    lb_ExamID_ExamManagement.setText("Mã: #"
                            + (exam_Current_SubjectManagement.getExamId() >= 10 ? exam_Current_SubjectManagement
                                    .getExamId() : "0" + exam_Current_SubjectManagement.getExamId()));
                    lb_ExamConfirm_ExamManagement
                            .setText("Để xác nhận, nhập \"" + exam_Current_SubjectManagement.getName()
                                    + "\" vào ô bên dưới");

                    tf_ExanName_Comfirm_ExamManagement.clear();

                    tf_ExanName_Comfirm_ExamManagement.setPromptText(exam_Current_SubjectManagement.getName());

                }

            }
        });
    }

    @FXML
    void setOnActionMultiple_Detail(ActionEvent event) {
        CheckCheckBox.checkMultipleCheckBox(VBox_detailQuestion_ExamManagement,
                checkbox_MultipleAnswers_detailQuestion_ExamManagement);
    }

    // Func detail Exam
    void btn_details_Exam(ActionEvent event) {

        setUIAnchorCurrent(AnchorPane_detailExam_ExamManagement);

        String examName = exam_Current_SubjectManagement.getName();

        int subjectId = exam_Current_SubjectManagement.getSubjectId();

        String subjectName = subjectManager.getSubject(subjectId).getSubjectName();

        subject_Current_SubjectManagement = subjectManager.getSubject(subjectId);

        String description = exam_Current_SubjectManagement.getDesc();

        listQuestions_ExamDetail = new ArrayList<Question>();

        for (Integer questionIds : exam_Current_SubjectManagement.getQuestionsIds()) {

            Question question = quesManager.getQuestion(questionIds);

            listQuestions_ExamDetail.add(question);
        }

        int totalQuestion = listQuestions_ExamDetail.size();

        tf_ExamName_ExamDetail_ExamManagement.setText(examName);

        tf_SubjectName_ExamDetaiL_ExamManagement.setText(subjectName);

        txtArea_Desc_ExamDetail_ExamManagement.setText(description);

        lb_totalQuestion_ExamDetail_ExamManagement.setText(" Total " + totalQuestion
                + " câu");

        if (listQuestions_ExamDetail != null) {
            tableView_QuestionExam_ExamDetail_ExamManagement
                    .setItems(loadQuestion_tableViewQuestionExamDetail_QuestionManagement(listQuestions_ExamDetail));
        }

    }

    // Func Archive Exam
    @FXML
    void btn_ArchiveExam_ExamManagement(ActionEvent event) {
        String examName = tf_ExanName_Comfirm_ExamManagement.getText();

        if (examName == null || examName.isBlank()) {
            Notification.Error("Lỗi", "Nhập tên đề thi.");
            return;
        }
        if (!examName.equalsIgnoreCase(exam_Current_SubjectManagement.getName())) {
            Notification.Error("Lỗi", "Exam name does not match");
            return;
        }

        utils.UiJobs.change(() -> examManager.deleteExam(exam_Current_SubjectManagement.getExamId()), isAchiveSuccess -> {

        if (!isAchiveSuccess) {
            Notification.Error("Lỗi", "Archive exam failed");
            return;
        }

        // Func Archive Exam
        Notification.Infomation("Thành công", "Archive exam successfully");

        this.flowpane_mainbody.getChildren().remove(indexSelected_AnchorPane_in_FlowPane);

        listExams.remove(exam_Current_SubjectManagement);

        btn_cancel_ExamManagement(event);

            });
    }

    @FXML
    void btn_cancel_ExamManagement(ActionEvent event) {
        this.archive_NewExam.setVisible(false);
    }

    // ===============================================//
    // Exam Detail FUNCTION
    @FXML
    void btn_detailQuestion_detailExam_ExamManagement(ActionEvent event) {

        questionSelected = tableView_QuestionExam_ExamDetail_ExamManagement
                .getSelectionModel().getSelectedItem();

        index_QuestionSelected = tableView_QuestionExam_ExamDetail_ExamManagement
                .getSelectionModel().getSelectedIndex();

        if (questionSelected == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        detailQuestion_ExamManagement.setVisible(true);

        LoadDataOnQuestionDetail(questionSelected, true);

    }

    void LoadDataOnQuestionDetail(Question question, boolean isEdit) {

        // false == edit
        // true == detail

        this.VBox_detailQuestion_ExamManagement.getChildren().clear();

        btn_SaveChange_ExamManagement.setDisable(isEdit);

        btn_AddAnswer_detailQuestion_Hidden.setVisible(!isEdit);

        checkbox_MultipleAnswers_detailQuestion_ExamManagement.setVisible(!isEdit);

        txtArea_ContentQuestion_detailQuestion_ExamManagement.setDisable(isEdit);

        txtArea_ContentQuestion_detailQuestion_ExamManagement.setText(question.getContent());

        for (Answer answer : question.getAnswers()) {

            Answer_card answer_card = new Answer_card(answer);

            setEventButtonDelete(answer_card);

            setEventCheckbox(answer_card, VBox_detailQuestion_ExamManagement);

            answer_card.getCheckBox().setDisable(isEdit);

            answer_card.getButton().setDisable(isEdit);

            answer_card.getTextField().setDisable(isEdit);

            VBox_detailQuestion_ExamManagement.getChildren().add(answer_card.getHBox());
        }

    }

    void LoadDataOnQuestionDetail_SubDetail(Question_Submiss question, boolean isEdit) {

        // false == edit
        // true == detail

        this.VBox_detailQuestion_ExamManagement.getChildren().clear();

        btn_SaveChange_ExamManagement.setDisable(isEdit);

        btn_AddAnswer_detailQuestion_Hidden.setVisible(!isEdit);

        checkbox_MultipleAnswers_detailQuestion_ExamManagement.setVisible(!isEdit);

        txtArea_ContentQuestion_detailQuestion_ExamManagement.setDisable(isEdit);

        txtArea_ContentQuestion_detailQuestion_ExamManagement.setText(question.getContent());

        for (int index = 0; index < question.getAnswers().size(); index++) {
            Answer answer = question.getAnswers().get(index);
            List<Integer> choices = question.getAnswerSelectedMap().get(question.getQuestionId());
            Answer_Select answer_select = new Answer_Select(answer,
                    choices != null && index < choices.size() && choices.get(index) == 1);

            Answer_card answer_card = new Answer_card(answer_select);

            setEventButtonDelete(answer_card);

            setEventCheckbox(answer_card, VBox_detailQuestion_ExamManagement);

            answer_card.getCheckBox().setDisable(isEdit);

            answer_card.getButton().setDisable(isEdit);

            answer_card.getTextField().setDisable(isEdit);

            VBox_detailQuestion_ExamManagement.getChildren().add(answer_card.getHBox());
        }

    }

    void setEventButtonDelete(Answer_card answer_card) {
        answer_card.getButton().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                VBox_detailQuestion_ExamManagement.getChildren().remove(answer_card.getHBox());
            }
        });
    }

    void setEventCheckbox(Answer_card answer_card, VBox vbox) {
        answer_card.getCheckBox().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                boolean isMultiple = checkbox_MultipleAnswers_detailQuestion_ExamManagement.isSelected();

                boolean isCheckBox = CheckCheckBox.checkTextBox(vbox);

                if (!isMultiple && !isCheckBox) {

                    answer_card.getCheckBox().setSelected(false);

                    Notification.Error("Lỗi", "Câu này chỉ cho phép một đáp án đúng.");

                    return;
                }
            }
        });
    }

    @FXML
    void btn_duplicateExam_detailExam_ExamManagement(ActionEvent event) {

        // System.out.println("Duplicate");

        Exam original = exam_Current_SubjectManagement;
        Exam duplicate = new Exam(0, original.getSubjectId(), original.getName(), original.getDesc(),
                new ArrayList<>(original.getQuestionsIds()), false);
        utils.UiJobs.change(() -> examManager.createExam(duplicate), isDuplicate -> {

        if (!isDuplicate) {
            Notification.Error("Lỗi", "Duplicate exam failed");
            return;
        }
        Notification.Infomation("Thành công", "Duplicate exam successfully");

        Exam_card exam_card = new Exam_card(duplicate, subject_Current_SubjectManagement);

        add_Exam_FlowPane(exam_card);

            });
    }

    // Edit Exam

    void LoadComboBox_EditExam() {
        ComboBox_Subject_EditExam_ExamMannagement.getItems().addAll(listSubjects);

        ComboBox_Subject_EditExam_ExamMannagement.setConverter(new StringConverter<Subject>() {
            @Override
            public String toString(Subject subject) {
                return subject == null ? "" : subject.getSubjectName();
            }

            @Override
            public Subject fromString(String s) {
                return null;
            }
        });

    }

    @FXML
    void btn_editExam_detailExam_Hidden_ExamManagement(ActionEvent event) {

        setUIAnchorCurrent(this.AnchorPane_editExam_detailExam_ExamManagement);

        ComboBox_Subject_EditExam_ExamMannagement.getItems().clear();

        LoadComboBox_AllExams(listSubjects);

        String examName = exam_Current_SubjectManagement.getName();

        int subjectId = exam_Current_SubjectManagement.getSubjectId();

        String description = exam_Current_SubjectManagement.getDesc();

        tf_ExamName_EditExam_ExamManagement.setText(examName);

        txtArea_Desc_EditExam_ExamManagement.setText(description);

        ComboBox_Subject_EditExam_ExamMannagement.getItems().clear();
        editSubjectId = subjectId;
        LoadComboBox_EditExam();

        ComboBox_Subject_EditExam_ExamMannagement
                .setValue(subjectManager.getSubject(subjectId));

        listQuestions_ExamDetail = new ArrayList<Question>();

        for (Integer questionIds : exam_Current_SubjectManagement.getQuestionsIds()) {

            Question question = quesManager.getQuestion(questionIds);

            listQuestions_ExamDetail.add(question);
        }
        ArrayList<Question> listQuestionsOfSubject = quesManager
                .getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());
        int totalQuestionBank = listQuestionsOfSubject.size();

        lb_totalQuestionBank_EditExam.setText("Tổng: " + totalQuestionBank + " câu");

        int totalQuestion_ExamEdit = listQuestions_ExamDetail.size();

        lb_totalQuestionExam_EditExam.setText("Tổng: " + totalQuestion_ExamEdit + " câu");

        if (listQuestions_ExamDetail != null) {
            tableView_QuestionBank_EditExam
                    .setItems(loadQuestion_tableViewQuestionBank_EditExam(listQuestionsOfSubject));

            tableView_QuestionExam_EditExam
                    .setItems(loadQuestion_tableViewQuestionExamEdit_QuestionManagement(listQuestions_ExamDetail));
        }

    }

    @FXML
    void setOnAction_ComboBoxSubject_EditExam(ActionEvent event) {
        subject_Current_SubjectManagement = ComboBox_Subject_EditExam_ExamMannagement.getValue();
        if (subject_Current_SubjectManagement == null) return;
        if (editSubjectId != null && editSubjectId != subject_Current_SubjectManagement.getSubjectId()) {
            tableView_QuestionExam_EditExam.getItems().clear();
            lb_totalQuestionExam_EditExam.setText("Đề có 0 câu (đã đổi môn)");
        }
        editSubjectId = subject_Current_SubjectManagement.getSubjectId();

        listQuestions_ExamDetail = quesManager
                .getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());

        tableView_QuestionBank_EditExam.getItems().clear();

        tableView_QuestionBank_EditExam
                .setItems(loadQuestion_tableViewQuestionBank_EditExam(listQuestions_ExamDetail));

        lb_totalQuestionBank_EditExam.setText("Tổng: " + listQuestions_ExamDetail.size() + " câu");
    }

    @FXML
    void btn_QuestionDetail_Hidden_EditExam(ActionEvent event) {

        ObservableList<Question> questionSelectedList;

        questionSelectedList = tableView_QuestionBank_EditExam.getSelectionModel().getSelectedItems();

        if (questionSelectedList == null || questionSelectedList.size() == 0) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }
        if (questionSelectedList.size() > 1) {
            Notification.Error("Lỗi", "Please choose only one question");
            return;
        }

        detailQuestion_ExamManagement.setVisible(true);

        questionSelected = questionSelectedList.get(0);

        index_QuestionSelected = tableView_QuestionBank_EditExam
                .getSelectionModel().getSelectedIndex();

        LoadDataOnQuestionDetail(questionSelected, false);

    }

    @FXML
    void btn_SelectQuestionBank_EditExam(ActionEvent event) {
        ObservableList<Question> selectedItems = tableView_QuestionBank_EditExam
                .getSelectionModel().getSelectedItems();

        if (selectedItems == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        for (Question question : selectedItems)
            if (tableView_QuestionExam_EditExam.getItems().stream().noneMatch(q -> q.getQuestionId() == question.getQuestionId()))
                tableView_QuestionExam_EditExam.getItems().add(question);

        // tableView_QuestionExam_EditExam
        // .setItems(loadQuestion_tableViewQuestionExamEdit_QuestionManagement(selectedItems));

        int total = tableView_QuestionExam_EditExam.getItems().size();

        lb_totalQuestionExam_EditExam.setText("Tổng: " + total + " câu");
    }

    public ObservableList<Question> loadQuestion_tableViewQuestionExamEdit_QuestionManagement(List<Question> list) {

        ObservableList<Question> observableList = FXCollections.observableArrayList(list);

        ID_Coulmn_QuestionExam_EditExam.setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_Coulmn_QuestonExam_EditExam
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));
        return observableList;
    }

    @FXML
    void btn_ReturnExamQuesFromQuesBank_EditExam(ActionEvent event) {
        ObservableList<Question> selectedItems = tableView_QuestionExam_EditExam
                .getSelectionModel().getSelectedItems();

        if (selectedItems == null) {
            Notification.Error("Lỗi", "Please choose question in Question Bank");
            return;
        }

        tableView_QuestionExam_EditExam.getItems().removeAll(selectedItems);

        int total = tableView_QuestionExam_EditExam.getItems().size();

        lb_totalQuestionExam_EditExam.setText("Tổng" + total + " câu");
    }

    @FXML
    void btn_SaveChangeExam_EditExam_ExamManagement(ActionEvent event) {

        String examName = tf_ExamName_EditExam_ExamManagement.getText();

        if (examName == null || examName.isBlank()) {
            Notification.Error("Lỗi", "Nhập tên đề thi.");
            return;
        }
        if (examName.length() > 191) {
            Notification.Error("Lỗi", "Exam name is too long");
            return;
        }

        Subject selectedSubject = ComboBox_Subject_EditExam_ExamMannagement.getValue();
        if (selectedSubject == null || tableView_QuestionExam_EditExam.getItems().isEmpty()) {
            Notification.Error("Lỗi", "Chọn môn và thêm ít nhất một câu vào đề trước khi lưu."); return;
        }
        int subjectID = selectedSubject.getSubjectId();
        if (tableView_QuestionExam_EditExam.getItems().stream().anyMatch(q -> q.getSubjectId() != subjectID)) {
            Notification.Error("Lỗi", "Không thể trộn câu hỏi của các môn trong cùng một đề."); return;
        }

        String description = txtArea_Desc_EditExam_ExamManagement.getText();

        if (description.length() > 191) {
            Notification.Error("Lỗi", "Description is too long");
            return;
        }

        ArrayList<Integer> listQuestionIds = new ArrayList<Integer>();

        for (Question question : tableView_QuestionExam_EditExam.getItems()) {
            listQuestionIds.add(question.getQuestionId());
        }

        // Func Update Exam
        Exam exam_Update = new Exam(exam_Current_SubjectManagement.getExamId(), subjectID, examName, description,
                listQuestionIds, false);

        utils.UiJobs.change(() -> examManager.updateExam(exam_Update), isUpdateSuccess -> {

        subject_Current_SubjectManagement = ComboBox_Subject_EditExam_ExamMannagement.getValue();

        if (!isUpdateSuccess) {
            Notification.Error("Lỗi", "Update exam failed");
            return;
        }

        Notification.Infomation("Thành công", "Đã lưu thay đổi đề thi.");

        Exam_card exam_card = new Exam_card(exam_Update, subject_Current_SubjectManagement);

        Insets margin = new Insets(12, 12, 0, 0);

        FlowPane.setMargin(exam_card.getExam_Instance(), margin);

        this.flowpane_mainbody.getChildren().set(indexSelected_AnchorPane_in_FlowPane,
                exam_card.getExam_Instance());

        setAction_Archive(exam_card);
        setAction_Details(exam_card);

        exam_Current_SubjectManagement = examManager.getExam(exam_Update.getExamId());
            });
    }

    @FXML
    void btn_SearchQuestion_EditExam(ActionEvent event) {

        String keyWord = tf_SearchQuestion_EditExam.getText().trim();

        if (keyWord.length() == 0 || keyWord == null || keyWord == "") {
            Notification.Error("Lỗi", "Nhập từ khóa tìm kiếm.");
            return;
        }
        if (keyWord.length() > 191) {
            Notification.Error("Lỗi", "Keyword is too long");
            return;
        }
        ArrayList<Question> resultQuestions = new ArrayList<>();

        listQuestions_ExamDetail = quesManager
                .getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());
        // Func Search Question
        for (Question question : listQuestions_ExamDetail) {
            if (question.getContent().contains(keyWord)) {
                resultQuestions.add(question);
            }
        }

        if (resultQuestions.size() == 0) {
            Notification.Error("Lỗi", "Không tìm thấy câu hỏi. Xóa từ khóa để xem lại.");
            return;
        }

        lb_totalQuestionBank_EditExam.setText(resultQuestions.size() + " câu");

        tableView_QuestionBank_EditExam.getItems().clear();

        tableView_QuestionBank_EditExam
                .setItems(loadQuestion_tableViewQuestionBank_EditExam(resultQuestions));
    }

    // Host Exam
    @FXML
    void btn_hostExam_detailExam_ExamManagement(ActionEvent event) {

        setUIAnchorCurrent(this.AnchorPane_hostExam_detailExam_ExamManagement);

        LoadDataHostExam();
    }

    void LoadDataHostExam() {
        List<Group> listGroups;
        try { listGroups = groupManager.getAllGroupInWorkSpace(Workspace_controller.current_WorkSpaceID); }
        catch (RuntimeException failure) {
            ComboBox_Group_HostExam.getItems().clear(); groupID_HostExam = 0;
            lb_HostStatus.setText("Không tải được nhóm dự thi. Kiểm tra database rồi mở lại màn hình ca.");
            return;
        }

        CheckTextField.notCharTextField(tf_Port_HostExam);

        CheckTextField.notCharTextField(tf_MaxCore_HostExam);

        CheckTextField.notCharTextField(tf_TimeLimit_HostExam);

        String ipAddress = StartServer.getIPAddress();
        lb_HostStatus.setText("Chưa mở ca: chưa có cổng TCP lắng nghe.");
        lb_HostConnectionInfo.setText(utils.LanAddresses.describe(0));

        lb_ExamName_SubjectName_HostExam.setText(exam_Current_SubjectManagement.getName() + "\n"
                + subject_Current_SubjectManagement.getSubjectName());

        tf_IPAddress_HostExam.setText(ipAddress);

        setComboBoxHostExam(ComboBox_Group_HostExam, listGroups);

    }

    void setComboBoxHostExam(ComboBox<Group> comboBox_Group_HostExam, List<Group> listGroups) {

        comboBox_Group_HostExam.getItems().clear();

        comboBox_Group_HostExam.getItems().addAll(listGroups);

        comboBox_Group_HostExam.setConverter(new StringConverter<Group>() {
            @Override
            public String toString(Group group) {
                return group == null ? "" : group.getGroupName();
            }

            @Override
            public Group fromString(String s) {
                return null;
            }
        });
    }

    @FXML
    void setOnAction_ComboBoxGroup_HostExam(ActionEvent event) {
        Group group = ComboBox_Group_HostExam.getValue();
        if (group != null) {
            groupID_HostExam = group.getGroupId();
            return;
        }
        groupID_HostExam = 0;
    }

    @FXML
    void btn_StartTest_HostExam(ActionEvent event) {
        int port,minutes;
        try{port=Integer.parseInt(tf_Port_HostExam.getText().trim());minutes=Integer.parseInt(tf_TimeLimit_HostExam.getText().trim());
            if(port<1 || port>65535 || minutes<1 || minutes>1440 || groupID_HostExam<1)throw new IllegalArgumentException();}
        catch(Exception failure){Notification.Error("Mở ca","Chọn nhóm, cổng 1–65535, thời lượng 1–1440 phút. Thang điểm cố định 10.");return;}
        int group=groupID_HostExam,examId=exam_Current_SubjectManagement.getExamId();
        var ids=new ArrayList<>(exam_Current_SubjectManagement.getQuestionsIds());var admin=Workspace_controller.unlockedAdmin;
        javafx.scene.Node source=event.getSource() instanceof javafx.scene.Node n?n:null;if(source!=null)source.setDisable(true);
        lb_HostStatus.setText("Đang mở cổng và lưu snapshot ca...");
        java.util.concurrent.CompletableFuture.supplyAsync(()->{
            var questions=new ArrayList<Question>();for(int id:ids)questions.add(quesManager.getQuestion(id));
            HostExam host=new HostExam(0,examId,group,minutes,10,false,questions);
            try{return ExamRuntime.get().open(admin,host,port);}catch(Exception failure){throw new java.util.concurrent.CompletionException(failure);}
        }).whenComplete((server,failure)->Platform.runLater(()->{
            if(source!=null)source.setDisable(false);
            if(failure!=null){Throwable cause=failure;while(cause.getCause()!=null)cause=cause.getCause();
                lb_HostStatus.setText(cause instanceof Protocol.Fault f?Errors.message(f.code):cause instanceof IllegalStateException?cause.getMessage():"Không mở được ca: kiểm tra cổng bận và migration V002. Ca chưa được xác nhận.");return;}
            startServer=server;btn_OpenDashboard(new ActionEvent());
        }));
    }
    @FXML void btn_ReloadData(ActionEvent event) {btn_OpenDashboard(event);}
    @FXML void btn_CLoseTest(ActionEvent event) {btn_OpenDashboard(event);}
    @FXML void btn_back_hostExam_ExamManagement(ActionEvent event) {
        if(sessionPane!=null){sessionPane.close();sessionPane=null;}
        if(exam_Current_SubjectManagement.getExamId()>0)btn_backExamDetail(event);else UIAnchorCurrent.setVisible(false);
    }

    // View All Submission
    @FXML
    void btn_viewAllSubmission_detailExam_ExamManagement(ActionEvent event) {
        utils.UiJobs.run(tableView_AllSubmiss_All,utils.AdminData::refresh,ignored->renderAllSubmissions());
    }

    private void renderAllSubmissions() {

        setUIAnchorCurrent(this.AnchorPane_viewAllSubmission_detailExam_ExamManagement);

        ComboBox_HostExam_Submissions.getItems().clear();
        HostExam allSessions = new HostExam();
        ComboBox_HostExam_Submissions.getItems().add(allSessions);
        ComboBox_HostExam_Submissions.getItems().addAll(hostExamManager.getAllHostExams().stream()
                .filter(host -> host.getExamId() == exam_Current_SubjectManagement.getExamId()).toList());
        ComboBox_HostExam_Submissions.setConverter(new StringConverter<HostExam>() {
            public String toString(HostExam host) { return host == null || host.getHostExamId() == 0 ? "Tất cả ca" : "Ca #" + host.getHostExamId(); }
            public HostExam fromString(String text) { return null; }
        });
        ComboBox_HostExam_Submissions.getSelectionModel().selectFirst();
        int examID = exam_Current_SubjectManagement.getExamId();

        ArrayList<Submission> listSubmissions = submissionsForSelection();

        tableView_AllSubmiss_All.getItems().clear();

        tableView_AllSubmiss_All.setItems(loadQuestion_tableViewALlSubmiss_All(listSubmissions));

        lb_totalSubmission_All.setText("Tổng: " + listSubmissions.size() + " bài nộp");

    }

    @FXML
    void btn_back_allSubmission_ExamManagement(ActionEvent event) {
        btn_backExamDetail(event);
    }

    @FXML
    void btn_back_editExam_ExamManagement(ActionEvent event) {

        btn_backExamDetail(event);

        List<Integer> listQuestionIds = exam_Current_SubjectManagement.getQuestionsIds();

        List<Question> listQuestions_ExamDetail = new ArrayList<Question>();

        for (Integer questionId : listQuestionIds) {

            Question question = quesManager.getQuestion(questionId);

            listQuestions_ExamDetail.add(question);
        }

        int totalQuestion = listQuestions_ExamDetail.size();

        lb_totalQuestion_ExamDetail_ExamManagement.setText("Tổng: " + totalQuestion + " câu");

        tf_ExamName_ExamDetail_ExamManagement.setText(exam_Current_SubjectManagement.getName());

        tf_SubjectName_ExamDetaiL_ExamManagement.setText(subject_Current_SubjectManagement.getSubjectName());

        txtArea_Desc_ExamDetail_ExamManagement.setText(exam_Current_SubjectManagement.getDesc());

        AnchorPane_editExam_detailExam_ExamManagement.setVisible(false);

        tableView_QuestionExam_ExamDetail_ExamManagement.getItems().clear();

        tableView_QuestionExam_ExamDetail_ExamManagement
                .setItems(loadQuestion_tableViewQuestionExam_QuestionManagement(listQuestions_ExamDetail));

    }

    void btn_backExamDetail(ActionEvent event) {

        setUIAnchorCurrent(this.AnchorPane_detailExam_ExamManagement);
    }

    void setUIAnchorCurrent(AnchorPane anchorPane) {
        UIAnchorCurrent.setVisible(false);

        UIAnchorCurrent = anchorPane;

        UIAnchorCurrent.setVisible(true);
    }
    // =========== FUNC VIEW ALL SUBMISSION ===========

    @FXML
    void btn_ExportStranscript_All(ActionEvent event) {
        File file_Current = OpenFileExplorer.Save(event);

        if (file_Current == null) {
            Notification.Error("Lỗi", "Chọn tệp trước.");
            return;
        }
        String fileNameExel = file_Current.getAbsolutePath();

        List<Submission> listSubmissions = tableView_AllSubmiss_All.getItems();

        Boolean is_ExportSuccess = submissionManager.exportSubmissions("Submission", fileNameExel,
                listSubmissions);

        if (!is_ExportSuccess) {
            Notification.Infomation("Lỗi", "Không xuất được tệp.");
            return;
        }
        Boolean is_Confirm = Notification.Comfrim("Xác nhận",
                "Mở tệp vừa xuất?").getResult() == ButtonType.YES;
        if (is_Confirm)
            OpenFileExel_Export(new File(fileNameExel));
    }

    // Open File
    void OpenFileExel_Export(File fileOpen) {
        if (fileOpen == null) {
            Notification.Error("Lỗi",
                    "Chọn tệp trước.");
            return;
        }
        try {
            Desktop.getDesktop().open(fileOpen);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    void btn_DeleteSubmission_All(ActionEvent event) {

        selectedSubmission = tableView_AllSubmiss_All.getSelectionModel().getSelectedItem();

        index_SubmissionSelected = tableView_AllSubmiss_All.getSelectionModel().getSelectedIndex();

        if (selectedSubmission == null) {
            Notification.Error("Lỗi", "Chọn bài nộp trong bảng trước.");
            return;
        }

        if(selectedSubmission==null){Notification.Error("Bài nộp","Chọn bài nộp trong bảng trước.");return;}
        utils.UiJobs.change(() -> submissionManager.deleteSubmissionWithOutcome(selectedSubmission.getSubmissionId()), deletion -> {
        if(deletion==data.SubmissionDAO.DeleteOutcome.REFERENCED_BY_ATTEMPT){
            Notification.Error("Không thể xóa bài nộp","Bài nộp đang được ExamAttempts tham chiếu. Giữ nguyên bài, lượt thi và nhật ký; không xóa dây chuyền dữ liệu.");return;
        }
        if(deletion!=data.SubmissionDAO.DeleteOutcome.DELETED){Notification.Error("Bài nộp","Không xóa được bài nộp hoặc bản ghi không còn tồn tại. Kiểm tra kết nối database.");return;}
        tableView_AllSubmiss_All.getItems().remove(index_SubmissionSelected);

        Notification.Infomation("Thành công", "Delete submission successfully");
            });
    }

    @FXML
    void btn_DeleteSubmissionDetail(ActionEvent event) {

        if(selectedSubmission==null){Notification.Error("Bài nộp","Chọn bài nộp trong bảng trước.");return;}
        utils.UiJobs.change(() -> submissionManager.deleteSubmissionWithOutcome(selectedSubmission.getSubmissionId()), deletion -> {
        if(deletion==data.SubmissionDAO.DeleteOutcome.REFERENCED_BY_ATTEMPT){
            Notification.Error("Không thể xóa bài nộp","Bài nộp đang được ExamAttempts tham chiếu. Giữ nguyên bài, lượt thi và nhật ký; không xóa dây chuyền dữ liệu.");return;
        }
        if(deletion!=data.SubmissionDAO.DeleteOutcome.DELETED){Notification.Error("Bài nộp","Không xóa được bài nộp hoặc bản ghi không còn tồn tại. Kiểm tra kết nối database.");return;}

        Notification.Infomation("Thành công", "Delete submission successfully");
            });
    }

    /** Read-only navigation from statistics; retain the existing submission detail renderer. */
    public void showStatisticsSubmission(int submissionId,int workspace){
        exam.WorkspaceAuthority.require(Workspace_controller.unlockedAdmin,workspace);
        Submission submission=utils.AdminData.find(Submission.class,v->v.getSubmissionId()==submissionId);
        if(submission==null)throw new Protocol.Fault("NOT_FOUND");
        HostExam host=utils.AdminData.find(HostExam.class,v->v.getHostExamId()==submission.getHostExamId());
        if(host==null||!utils.AdminData.examInWorkspace(host.getExamId(),workspace))throw new Protocol.Fault("FORBIDDEN");
        exam_Current_SubjectManagement=utils.AdminData.find(Exam.class,v->v.getExamId()==host.getExamId());
        tableView_AllSubmiss_All.getItems().setAll(submission);
        tableView_AllSubmiss_All.getSelectionModel().select(submission);
        btn_SubmissDetail_All(new ActionEvent());
    }

    @FXML
    void btn_SubmissDetail_All(ActionEvent event) {
        // Doing
        selectedSubmission = tableView_AllSubmiss_All.getSelectionModel().getSelectedItem();

        if (selectedSubmission == null) {
            Notification.Error("Lỗi", "Chọn bài nộp trong bảng trước.");
            return;
        }

        int id = selectedSubmission.getStudentId();

        // System.out.println(id);

        Student student = studentManager.getStudentByUid(id);



        setUIAnchorCurrent(Anchor_submissionDetail_detailExam_ExamManagement);

        lb_StudentName_SubDetail.setText(student.getFirstName() + " " + student.getLastName());

        lb_StudentID_SubDetail.setText(student.getStudentId());

        lb_Score_SubDetail.setText(String.valueOf(selectedSubmission.getScore()));

        lb_TimeTaken_SubDetail.setText(String.valueOf(selectedSubmission.getTimeTaken()));

        tableView_SubDetail.setItems(loadQuestion_tableView_SubmissDetail(selectedSubmission));

    }

    public Integer getQuestionID_SubmissDetail(Submission submission) {

        int hostExamId = submission.getHostExamId();

        HostExam hostExam = hostExamManager.getHostExamById(hostExamId);

        ArrayList<Question> listQuestions = hostExam.getExamQuestions();

        Integer question_ID = listQuestions.get(0).getQuestionId();

        return question_ID;
    }

    public ObservableList<Question_Submiss> loadQuestion_tableView_SubmissDetail(Submission submission) {

        ArrayList<Question> listQuestions = hostExamManager.getHostExamById(submission.getHostExamId())
                .getExamQuestions();

        Map<Integer, List<Integer>> answerSelectedMap = submission.getAnswerSelectedMap();

        ArrayList<Question_Submiss> listQuestion_Submiss = new ArrayList<>();

        for (Question question : listQuestions) {
            listQuestion_Submiss.add(new Question_Submiss(question, answerSelectedMap, listQuestions));
        }

        ObservableList<Question_Submiss> observableList_Question = FXCollections
                .observableArrayList(listQuestion_Submiss);

        ID_SubDetail.setCellValueFactory(new PropertyValueFactory<Question_Submiss, Integer>("questionId"));

        Question_SubDetail.setCellValueFactory(new PropertyValueFactory<Question_Submiss, String>("content"));

        Chosen_SubDetail.setCellValueFactory(celldata -> getChosenAnswer(celldata.getValue()));

        Correct_SubDetail.setCellValueFactory(
                celldata -> getCorrectAnswer_SubmissDetail(celldata.getValue().getExamQuestions(),
                        celldata.getValue()));

        return observableList_Question;
    }

    public StringProperty getChosenAnswer(Question_Submiss question) {

        Map<Integer, List<Integer>> answerSelectedMap = question.getAnswerSelectedMap();

        StringProperty chosenAnswer = new SimpleStringProperty();

        int id = question.getQuestionId();

        List<Question> listQuestions = question.getExamQuestions();

        Question questionChosen = new Question();

        for (Question questioncurrent : listQuestions) {
            if (questioncurrent.getQuestionId() == id) {
                questionChosen = questioncurrent;
            }
        }
        List<Answer> listAnswers = questionChosen.getAnswers();

        List<Integer> listAnswersChosen = answerSelectedMap.getOrDefault(id, List.of());

        chosenAnswer.set("[ ");

        for (int i = 0; i < Math.min(listAnswersChosen.size(), listAnswers.size()); i++) {

            if (listAnswersChosen.get(i) != 0) {

                chosenAnswer.set(chosenAnswer.get() + " " + listAnswers.get(i).getContent());
            }
        }

        chosenAnswer.set(chosenAnswer.get() + " ]");

        return chosenAnswer;

    }

    public StringProperty getCorrectAnswer_SubmissDetail(ArrayList<Question> listQuestions, Question_Submiss question) {

        StringProperty correctAnswer = new SimpleStringProperty();

        correctAnswer.set("[ ");

        for (int i = 0; i < listQuestions.size(); i++) {

            if (listQuestions.get(i).getQuestionId() == question.getQuestionId()) {

                ArrayList<Answer> listAnswers = listQuestions.get(i).getAnswers();

                for (int j = 0; j < listAnswers.size(); j++) {
                    if (listAnswers.get(j).isCorrect()) {

                        correctAnswer.set(correctAnswer.get() + " " + listAnswers.get(j).getContent());

                    }
                }
            }

        }
        correctAnswer.set(correctAnswer.get() + " ]");

        return correctAnswer;
    }

    @FXML
    void btn_SearchSubmiss_All(ActionEvent event) {

        String keyWord = tf_SearchSubmiss_All.getText();

        if (keyWord.length() == 0 || keyWord == null || keyWord == "") {
            Notification.Error("Lỗi", "Nhập từ khóa tìm kiếm.");
            return;
        }
        if (keyWord.length() > 191) {
            Notification.Error("Lỗi", "Keyword is too long");
            return;
        }

        int examId = exam_Current_SubjectManagement.getExamId();

        ArrayList<Submission> listSubmissions = submissionsForSelection();

        ArrayList<Submission> listSubmissions_Filter = new ArrayList<Submission>();

        for (Submission submission : listSubmissions) {
            Student student = studentManager.getStudentByUid(submission.getStudentId());
            if (student != null && student.getStudentId().equalsIgnoreCase(keyWord.trim()))
                listSubmissions_Filter.add(submission);

        }

        if (listSubmissions_Filter.size() == 0) {
            Notification.Error("Lỗi", "Không tìm thấy bài nộp theo mã sinh viên trong ca đang chọn.");
            return;
        }

        tableView_AllSubmiss_All.getItems().clear();

        tableView_AllSubmiss_All.setItems(loadQuestion_tableViewALlSubmiss_All(listSubmissions_Filter));

        lb_totalSubmission_All.setText("Tổng: " + listSubmissions_Filter.size() + " bài nộp");
    }

    // =========== END VIEW detail SUBMISSION ===========
    @FXML
    void btn_ExportSubmisson(ActionEvent event) {
        File file_Current = OpenFileExplorer.Save(event);

        if (file_Current == null) {
            Notification.Error("Lỗi", "Chọn tệp trước.");
            return;
        }
        String fileNameExel = file_Current.getAbsolutePath();

        List<Question_Submiss> listSubmissions = tableView_SubDetail.getItems();

        Boolean is_ExportSuccess = submissionManager
                .exportSubmissionsQuestionSubmit("Submission Detail", fileNameExel, listSubmissions);

        if (!is_ExportSuccess) {
            Notification.Infomation("Lỗi", "Không xuất được tệp.");
            return;
        }
        Boolean is_Confirm = Notification.Comfrim("Xác nhận",
                "Mở tệp vừa xuất?").getResult() == ButtonType.YES;
        if (is_Confirm)
            OpenFileExel_Export(new File(fileNameExel));

    }

    @FXML
    void btn_BackToExamManagement(ActionEvent event) {
        setUIAnchorCurrent(AnchorPane_detailExam_ExamManagement);

        lb_StudentName_SubDetail.setText("");

        lb_StudentID_SubDetail.setText("");

        lb_Score_SubDetail.setText("");

        lb_TimeTaken_SubDetail.setText("");
    }

    @FXML
    void btn_questionDetail_SubmissDetail(ActionEvent event) {

        Question_Submiss questionSelected = tableView_SubDetail.getSelectionModel().getSelectedItem();

        if (questionSelected == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }
        detailQuestion_ExamManagement.setVisible(true);

        LoadDataOnQuestionDetail_SubDetail(questionSelected, true);

    }

    @FXML
    void btn_back_SubDetail(ActionEvent event) {

        setUIAnchorCurrent(AnchorPane_viewAllSubmission_detailExam_ExamManagement);

        lb_StudentName_SubDetail.setText("");

        lb_StudentID_SubDetail.setText("");

        lb_Score_SubDetail.setText("");

        lb_TimeTaken_SubDetail.setText("");

        tableView_AllSubmiss_All.getItems().clear();

        int examID = exam_Current_SubjectManagement.getExamId();

        ArrayList<Submission> listSubmissions = submissionsForSelection();

        tableView_AllSubmiss_All.getItems().clear();

        tableView_AllSubmiss_All.setItems(loadQuestion_tableViewALlSubmiss_All(listSubmissions));

        lb_totalSubmission_All.setText("Tổng: " + listSubmissions.size() + " bài nộp");

    }

    // ===============================================﻿//

    // Func back

    // Back Create New Exam
    @FXML
    void btn_back_newExam_ExamManagement(ActionEvent event) {
        UIAnchorCurrent.setVisible(false);
    }

    // Back Detail Exam
    @FXML
    void btn_back_detailExam_ExamManagement(ActionEvent event) {
        UIAnchorCurrent.setVisible(false);
    }

    @FXML
    void btn_cancelQuesDetail_ExamManagement(ActionEvent event) {
        detailQuestion_ExamManagement.setVisible(false);
    }

    @FXML
    void btn_addAnswer_detailQuestion_ExamManagement(ActionEvent event) {
        Answer_card answer_card = new Answer_card(new Answer());

        setEventButtonDelete(answer_card);

        setEventCheckbox(answer_card, VBox_detailQuestion_ExamManagement);

        VBox_detailQuestion_ExamManagement.getChildren().add(answer_card.getHBox());
    }

    public ArrayList<Answer> getAnswers(VBox vbox) {

        ArrayList<Answer> answers = new ArrayList<>();

        for (Node node : vbox.getChildren()) {
            if (node instanceof HBox) {
                HBox hBox = (HBox) node;
                Answer answer = new Answer();

                String content = ((TextField) hBox.getChildren().get(1)).getText();
                boolean isCorrect = ((CheckBox) hBox.getChildren().get(0)).isSelected();

                answer.setContent(content);
                answer.setCorrect(isCorrect);

                answers.add(answer);
            }
        }

        return answers;

    }

    @FXML
    void btn_SaveChange_detailQuestion_ExamManagement(ActionEvent event) {
        String contentQuestion = txtArea_ContentQuestion_detailQuestion_ExamManagement.getText();

        if (contentQuestion.length() == 0 || contentQuestion == null || contentQuestion == "") {
            Notification.Error("Lỗi", "Nhập nội dung câu hỏi.");
            return;
        }
        if (contentQuestion.length() > 1000) {
            Notification.Error("Lỗi", "Content question is too long");
            return;
        }

        ArrayList<Answer> answers = getAnswers(VBox_detailQuestion_ExamManagement);

        if (answers == null) {
            Notification.Error("Lỗi", "Nhập các lựa chọn.");
            return;
        }

        if (answers.size() < 2) {
            Notification.Error("Lỗi", "Cần ít nhất 2 lựa chọn.");
            return;
        }

        if (CheckCheckBox.checkChoiceNoOrOne(VBox_detailQuestion_ExamManagement)) {
            Notification.Error("Lỗi", "Đánh dấu đáp án đúng.");
            return;
        }

        questionSelected.setContent(contentQuestion);

        questionSelected.setAnswers(getAnswers(VBox_detailQuestion_ExamManagement));

        // questionSelected.setChapter("chapter1");

        // questionSelected.setDifficulty(1);

        utils.UiJobs.change(() -> quesManager.updateQuestion(questionSelected), isUpdateSuccess -> {

        if (!isUpdateSuccess) {
            Notification.Error("Lỗi", "Update question failed");
            return;

        }
        tableView_QuestionBank_EditExam.getItems().set(index_QuestionSelected, questionSelected);

        Notification.Infomation("Thành công", "Đã lưu câu hỏi.");

        detailQuestion_ExamManagement.setVisible(false);
            });
    }

    // ===============================================
    // Search Question in Exam Detail
    @FXML
    void btn_SearchQuestion_ExamManagement(ActionEvent event) {
        String keyWord = tf_searchQuestion_ExamManagement.getText();

        if (keyWord.length() == 0 || keyWord == null || keyWord == "") {
            Notification.Error("Lỗi", "Nhập từ khóa tìm kiếm.");
            return;
        }

        if (keyWord.length() > 191) {
            Notification.Error("Lỗi", "Keyword is too long");
            return;
        }

        ArrayList<Question> listQuestion_Search = new ArrayList<Question>();

        for (Question question : listQuestions_ExamDetail) {
            if (question.getContent().contains(keyWord)) {
                listQuestion_Search.add(question);
            }
        }

        if (listQuestion_Search.size() == 0) {
            Notification.Error("Lỗi", "Keyword not found");
            return;
        }
        tableView_QuestionExam_ExamDetail_ExamManagement.getItems().clear();

        tableView_QuestionExam_ExamDetail_ExamManagement
                .setItems(loadQuestion_tableViewQuestionExam_QuestionManagement(listQuestion_Search));

    }

    // Need to fix
    public void LoadListExam() {
        lb_ExamListStatus.setText("Đang tải đề thi của workspace...");
        flowpane_mainbody.getChildren().clear();
        try {
            listSubjects = subjectManager.getAllSubject(Workspace_controller.current_WorkSpaceID);
            listExams = examManager.getAllExamsInWorkspace(Workspace_controller.current_WorkSpaceID);
            hostedExamIds = examManager.getHostedExamIdsInWorkspace(Workspace_controller.current_WorkSpaceID);
            examLoadFailed = false;
            applyExamFilters();
        } catch (RuntimeException failure) {
            examLoadFailed = true;
            listExams = new ArrayList<>();
            lb_ExamListStatus.setText("Không tải được đề thi. Kiểm tra kết nối database rồi bấm Tải lại.");
        }
    }

    public void LoadComboBox_AllExams(List<Subject> listSubjects2) {
        filtersLoading = true;
        ComboBox_Subject_AllExam.getItems().clear();
        Subject allSubjects = new Subject(); allSubjects.setSubjectName("Tất cả môn");
        ComboBox_Subject_AllExam.getItems().add(allSubjects);
        ComboBox_Subject_AllExam.getItems().addAll(listSubjects2);
        ComboBox_Subject_AllExam.setConverter(subjectConverter(true));
        ComboBox_Subject_AllExam.getSelectionModel().selectFirst();
        filtersLoading = false;
    }

    public void LoadComboBox_HostExamAll() {
        filtersLoading = true;
        ComboBox_Host_ExamAll.getItems().setAll("Tất cả", "Đã từng mở ca", "Chưa mở ca");
        ComboBox_Host_ExamAll.getSelectionModel().selectFirst();
        filtersLoading = false;
        applyExamFilters();
    }

    /* =============================================== */
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // React to values directly, including keyboard/programmatic selection before a skin is created.
        ComboBox_Subject_AllExam.setOnAction(null);
        ComboBox_Host_ExamAll.setOnAction(null);
        ComboBox_SubejctName_newExam_ExamManagement.setOnAction(null);
        ComboBox_Subject_EditExam_ExamMannagement.setOnAction(null);
        ComboBox_Group_HostExam.setOnAction(null);
        ComboBox_HostExam_Submissions.setOnAction(null);
        ComboBox_HostExam_Submissions.valueProperty().addListener((o,a,b) -> {
            if (exam_Current_SubjectManagement.getExamId() > 0) reloadSubmissionsForHostExam(null);
        });
        ComboBox_Subject_AllExam.valueProperty().addListener((o,a,b) -> applyExamFilters());
        ComboBox_Host_ExamAll.valueProperty().addListener((o,a,b) -> applyExamFilters());
        ComboBox_SubejctName_newExam_ExamManagement.valueProperty().addListener((o,a,b) -> setOnAction_ComboBoxnewExam(null));
        ComboBox_Subject_EditExam_ExamMannagement.valueProperty().addListener((o,a,b) -> setOnAction_ComboBoxSubject_EditExam(null));
        ComboBox_Group_HostExam.valueProperty().addListener((o,a,b) -> setOnAction_ComboBoxGroup_HostExam(null));

        for (TableColumn<Question, String> column : List.of(Question_ColumnQuestion_ExamManagement,
                Question_ColumnQuestionExam_ExamManagement, Question_ColumnQuestionExam,
                Question_Column_QuestionBank_EditExam, Question_Coulmn_QuestonExam_EditExam)) utils.TableText.wrap(column);
        for (TableColumn<Question, Integer> column : List.of(ID_ColumnQuestion_ExamManagement,
                ID_ColumnQuestionExam_ExamManagement, ID_ColumnQuestionExam,
                ID_Column_QuestionBank_EditExam, ID_Coulmn_QuestionExam_EditExam)) { column.setMinWidth(75); column.setMaxWidth(90); }
        tableView_QuestionBank_ExamManagement.setPlaceholder(new Label("Chọn môn để xem ngân hàng câu hỏi."));
        tableView_ExamQuestion_ExamManagement.setPlaceholder(new Label("Chưa có câu trong đề. Chọn dòng ở trên rồi bấm Thêm câu đã chọn ↓."));
        tableView_ExamQuestion_ExamManagement.getItems().addListener((javafx.collections.ListChangeListener<Question>) c ->
                lb_totalExamQuestion_ExamManagement.setText("Đề có " + tableView_ExamQuestion_ExamManagement.getItems().size() + " câu"));
        tableView_AllSubmiss_All.setPlaceholder(new Label("Chưa có bài nộp cho đề/ca đang chọn. Chọn Tất cả ca để bỏ lọc; chỉ hiện bài đã được Server lưu."));
        tableView_SubDetail.setPlaceholder(new Label("Chọn bài nộp để xem các câu và đáp án."));
        tableView_QuestionExam_ExamDetail_ExamManagement.setPlaceholder(new Label("Đề này chưa có câu hỏi."));
        utils.TableText.wrap(Question_SubDetail);
        LoadListExam();

        LoadComboBox_AllExams(listSubjects);

        LoadComboBox_HostExamAll();

        tableView_QuestionBank_ExamManagement.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        tableView_ExamQuestion_ExamManagement.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        tableView_QuestionBank_EditExam.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        tableView_QuestionExam_EditExam.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
    }

    private StringConverter<Subject> subjectConverter(boolean all) {
        return new StringConverter<Subject>() {
            public String toString(Subject subject) { return subject == null ? (all ? "Tất cả môn" : "Chọn môn") : subject.getSubjectName(); }
            public Subject fromString(String value) { return null; }
        };
    }

    private void applyExamFilters() {
        if (filtersLoading || examLoadFailed) return;
        flowpane_mainbody.getChildren().clear();
        Subject filter = ComboBox_Subject_AllExam.getValue();
        String history = ComboBox_Host_ExamAll.getValue();
        int shown = 0;
        for (Exam exam : listExams) {
            if (filter != null && filter.getSubjectId() > 0 && exam.getSubjectId() != filter.getSubjectId()) continue;
            boolean hosted = hostedExamIds.contains(exam.getExamId());
            if ("Đã từng mở ca".equals(history) && !hosted || "Chưa mở ca".equals(history) && hosted) continue;
            Subject subject = listSubjects.stream().filter(s -> s.getSubjectId() == exam.getSubjectId()).findFirst().orElse(null);
            if (subject != null) { add_Exam_FlowPane(new Exam_card(exam, subject)); shown++; }
        }
        lb_ExamListStatus.setText(listExams.isEmpty()
                ? "Workspace này chưa có đề thi. Bấm Tạo đề mới để chọn môn và câu hỏi."
                : shown == 0 ? "Không có đề khớp môn và lịch sử ca đang lọc. Bấm Bỏ bộ lọc để xem tất cả."
                : "Hiển thị " + shown + "/" + listExams.size() + " đề trong workspace. Bộ lọc ca là lịch sử đã mở, không phải trạng thái TCP hiện tại.");
    }

    @FXML void resetExamFilters(ActionEvent event) {
        filtersLoading = true;
        ComboBox_Subject_AllExam.getSelectionModel().selectFirst();
        ComboBox_Host_ExamAll.getSelectionModel().selectFirst();
        filtersLoading = false; applyExamFilters();
    }
    @FXML void reloadExamList(ActionEvent event) {
        lb_ExamListStatus.setText("Đang tải lại dữ liệu...");
        utils.UiJobs.run(flowpane_mainbody,utils.AdminData::refresh,ignored->{LoadListExam();LoadComboBox_AllExams(listSubjects);LoadComboBox_HostExamAll();});
    }
    @FXML void selectAllBankQuestions(ActionEvent event) { tableView_QuestionBank_ExamManagement.getSelectionModel().selectAll(); }
    @FXML void searchNewExamQuestions(ActionEvent event) {
        String term = tf_SearchQuestion_NewExam.getText().trim().toLowerCase(java.util.Locale.ROOT);
        List<Question> shown = newExamBank.stream().filter(q -> q.getContent().toLowerCase(java.util.Locale.ROOT).contains(term)).toList();
        tableView_QuestionBank_ExamManagement.setItems(loadQuestion_tableViewQuestionBank_QuestionManagement(shown));
        lb_totalQuestionBank_ExamManagement.setText("Ngân hàng: " + shown.size() + "/" + newExamBank.size() + " câu · Ctrl/Shift để chọn nhiều dòng");
        tableView_QuestionBank_ExamManagement.setPlaceholder(new Label(bankLoadFailed ? "Lỗi tải câu hỏi; chọn lại môn để thử lại." : newSubjectId == null ? "Chọn môn ở bên phải." : "Không có câu khớp. Xóa ô tìm kiếm để xem tất cả câu của môn."));
    }
}

package controllers;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import components.Answer_card;
import components.Subject_card;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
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
import model.Answer;
import model.Question;
import model.Subject;
import services.QuestionManager;
import services.SubjectManager;
import utils.CheckCheckBox;
import utils.Notification;
import utils.OpenFileExplorer;

public class Subject_controller implements Initializable {

    // FlowPane
    @FXML
    private FlowPane flowpane_mainbody = new FlowPane();

    // StackPane create_NewSubject
    @FXML
    private StackPane create_NewSubject;

    @FXML
    private TextField tf_SubjectName_CreateSubject;

    // StackPane archive_NewSubject
    @FXML
    private StackPane archive_NewSubject;

    @FXML
    private TextField tf_Subject_ConfirmName_Archive;

    @FXML
    private Label lb_Subject_Name_Archive;

    @FXML
    private Label lb_Subject_ID_Archive;

    @FXML
    private Label lb_SubjectConfirm_Archive_SubjectManagement;

    /* Subject Detail */
    @FXML
    private TextField tf_SearchQuestion_SubjectManagement;

    @FXML
    private TableView<Question> table_Question_SubjectManagement = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_TableColumn_subjectDetail = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_TableColumn_subjectDetail = new TableColumn<Question, String>();

    @FXML
    private Label lb_SubjectName_SubjectManagement = new Label();

    @FXML
    private Label lb_SubjectID_SubjectManagement = new Label();

    @FXML
    private Label lb_DateCreate_SubjectManagemennt = new Label();

    @FXML
    private Label lb_QuantityQuestion_SubjectManagement = new Label();

    @FXML
    private TableView<Question> table_Search_SubjectManagement = new TableView<Question>();

    @FXML
    private TableColumn<Question, Integer> ID_TableColumnSearch_subjectDetail = new TableColumn<Question, Integer>();

    @FXML
    private TableColumn<Question, String> Question_TableColumnSearch_subjectDetail = new TableColumn<Question, String>();
    // StackPane rename subject
    @FXML
    private StackPane renameSubject_SubjectManagement;

    @FXML
    private Label lb_SubjectName_Rename_SubjectManagement;

    @FXML
    private Label lb_SubjectID_Rename_SubjectManagement;

    @FXML
    private TextField tf_SubjectName_Rename_SubjectManagement;

    // StackPane add new question
    @FXML
    private StackPane addNewQuestion_SubjectManagement;

    @FXML
    private TextArea txtArea_ContentQuestion_addQuestion_SubjectManagement;

    @FXML
    private CheckBox checkbox_MultipleAnswers_addQuestion_SubjectManagement;

    @FXML
    private VBox VBox_addQuestion_SubjectManagement;

    // StackPane detail question
    @FXML
    private StackPane detailQuestion_SubjectManagement;

    @FXML
    private TextArea txtArea_ContentQuestion_detailQuestion_SubjectManagement;

    @FXML
    private CheckBox checkbox_MultipleAnswers_detailQuestion_SubjectManagement;

    @FXML
    private VBox VBox_detailQuestion_SubjectManagement;
    // Anchor Result Search
    @FXML
    private AnchorPane AnchorPane_ResultSearchQuestion_SubjectManagement;

    // Anchor Subject Detail
    @FXML
    private AnchorPane AnchorPane_SubjectDetailQuestion_SubjectManagement;

    @FXML
    private Label lb_totalQuestion_SubjectManagement = new Label();

    // Load List HBOx
    List<HBox> listHBox = new java.util.ArrayList<>();

    // Subject Manager
    public ObservableList<Question> observableList;

    private SubjectManager subjectManager = SubjectManager.getInstance();

    private QuestionManager questionManager = QuestionManager.getInstance();

    private Question questionSelected;

    private int indexSelected_Question_in_TableView;

    public static List<Question> question_list;

    private List<Subject> subject_list = new ArrayList<>();


    private int indexSelected_AnchorPane_in_FlowPane = 0;

    public static Subject subject_Current_SubjectManagement = new Subject();

    public static int totalQuestion = 0;

    public boolean checkChoiceAnswer = false;

    // func create new subject
    @FXML
    void btn_createSubject_NewSubject(ActionEvent event) {
        String subjectName = tf_SubjectName_CreateSubject.getText();

        if (subjectName.length() == 0 || subjectName == null || subjectName == "") {
            Notification.Error("Lỗi", "Please enter subject name");
            return;
        }
        if (subjectName.length() > 100) {
            Notification.Error("Lỗi", "Subject name is too long");
            return;
        }

        Subject subject_current = new Subject(0,
                Workspace_controller.current_WorkSpaceID, subjectName,
                java.time.LocalDateTime.now(), false);

        utils.UiJobs.change(() -> subjectManager.createSubject(subject_current), isCreateSuccess -> {

        if (!isCreateSuccess) {
            Notification.Error("Lỗi", "Không tạo được môn học.");
            return;
        }

        subject_list.add(subject_current);

        // Func Create New Group
        Notification.Infomation("Thành công", "Đã tạo môn học.");

        Subject_card subject_card_current = new Subject_card(subject_current);

        LoadListGroup();

        btn_cancel_Subject(event);
            });
    }

    @FXML
    void btn_newSubject_Hidden(ActionEvent event) {
        this.create_NewSubject.setVisible(true);
    }

    // Func detail Group
    void btn_details_Group(ActionEvent event) {
        if (question_list != null) {
            String url = "/ui/subject-detail+search-result.fxml";
            load_Scene_AnchorPane(event, url);
        }
    }

    // Func archive subject
    @FXML
    void btn_archive_NewSubject(ActionEvent event) {
        String subjectName = tf_Subject_ConfirmName_Archive.getText();
        if (subjectName.length() == 0 || subjectName == null || subjectName == "") {
            Notification.Error("Lỗi", "Please enter group name");
            return;
        }
        if (subjectName.length() > 100) {
            Notification.Error("Lỗi", "Group name is too long");
            return;
        }
        if (!subjectName.equalsIgnoreCase(lb_Subject_Name_Archive.getText())) {
            Notification.Error("Lỗi", "Group name does not match");
            return;
        }

        utils.UiJobs.change(() -> subjectManager.deleteSubject(subject_Current_SubjectManagement.getSubjectId()), isArchiveSuccess -> {

        if (!isArchiveSuccess) {
            Notification.Error("Lỗi", "Không lưu trữ được môn. Kiểm tra ca đang chờ/đang thi và tải lại dữ liệu.");
            return;
        }
        // Func Archive Group

        Notification.Infomation("Thành công", "Đã lưu trữ môn học; dữ liệu và lịch sử vẫn được giữ.");

        LoadListGroup();

        btn_cancel_Subject(event);
            });
    }

    void archiveQuestion_SubjectManagement(TableView<Question> tableView) {

        questionSelected = tableView.getSelectionModel().getSelectedItem();

        indexSelected_Question_in_TableView = tableView.getSelectionModel().getSelectedIndex();

        if (questionSelected == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        utils.UiJobs.change(() -> questionManager.deleteQuestion(questionSelected.getQuestionId()), accepted -> {
        if (!accepted) {
            Notification.Error("Lỗi", "Delete question failed");
            return;
        }
        totalQuestion--;

        lb_QuantityQuestion_SubjectManagement
                .setText(totalQuestion + " câu");
        Notification.Infomation("Thành công", "Delete question successfully");

        tableView.getItems().remove(indexSelected_Question_in_TableView);
            });
    }

    @FXML
    void btn_ArchiveQuestion_SubjectManagement(ActionEvent event) {
        if (AnchorPane_SubjectDetailQuestion_SubjectManagement.isVisible()) {
            archiveQuestion_SubjectManagement(table_Question_SubjectManagement);
            return;
        }
        archiveQuestion_SubjectManagement(table_Search_SubjectManagement);
    }

    @FXML
    void btn_Archive_SubjectManagement(ActionEvent event) {
        utils.UiJobs.change(() -> subjectManager.deleteSubject(subject_Current_SubjectManagement.getSubjectId()), isArchiveSuccess -> {

        if (!isArchiveSuccess) {
            Notification.Error("Lỗi", "Không lưu trữ được môn. Kiểm tra ca đang chờ/đang thi và tải lại dữ liệu.");
            return;
        }

        Notification.Infomation("Thành công", "Đã lưu trữ môn học; dữ liệu và lịch sử vẫn được giữ.");

        btn_back_SubjectManagement(event);

        setAction_Archive(new Subject_card(subject_Current_SubjectManagement));
            });
    }

    // func shared
    @FXML
    void btn_cancel_Subject(ActionEvent event) {
        this.create_NewSubject.setVisible(false);
        this.archive_NewSubject.setVisible(false);
    }

    @FXML
    void btn_back_SubjectManagement(ActionEvent event) {
        if (!AnchorPane_SubjectDetailQuestion_SubjectManagement.isVisible()) {

            AnchorPane_ResultSearchQuestion_SubjectManagement.setVisible(false);

            AnchorPane_SubjectDetailQuestion_SubjectManagement.setVisible(true);

            table_Search_SubjectManagement.toFront();

            Subject_controller.question_list = questionManager
                    .getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());

            LoadListQuestion();
            return;
        }

        String url = "/ui/subject-management.fxml";

        load_Scene_AnchorPane(event, url);

    }

    // Cancel subject management (Detail )
    @FXML
    void btn_cancel_SubjectManagement(ActionEvent event) {
        this.renameSubject_SubjectManagement.setVisible(false);
        this.addNewQuestion_SubjectManagement.setVisible(false);
        this.detailQuestion_SubjectManagement.setVisible(false);
    }

    // Func Question detail

    @FXML
    void btn_QuestionDetail_Hidden_SubjectManagement(ActionEvent event) {

        if (AnchorPane_SubjectDetailQuestion_SubjectManagement.isVisible())
            questionSelected = table_Question_SubjectManagement.getSelectionModel().getSelectedItem();
        else
            questionSelected = table_Search_SubjectManagement.getSelectionModel().getSelectedItem();
        indexSelected_Question_in_TableView = table_Search_SubjectManagement.getSelectionModel().getSelectedIndex();

        if (questionSelected == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }
        indexSelected_Question_in_TableView = AnchorPane_SubjectDetailQuestion_SubjectManagement.isVisible()
                ? table_Question_SubjectManagement.getSelectionModel().getSelectedIndex()
                : table_Search_SubjectManagement.getSelectionModel().getSelectedIndex();

        txtArea_ContentQuestion_detailQuestion_SubjectManagement.setText(questionSelected.getContent());

        checkbox_MultipleAnswers_detailQuestion_SubjectManagement.setSelected(
                questionSelected.getAnswers().stream().filter(Answer::isCorrect).count() > 1);

        this.detailQuestion_SubjectManagement.setVisible(true);

        VBox_detailQuestion_SubjectManagement.getChildren().clear();

        for (Answer answer : questionSelected.getAnswers()) {

            Answer_card answer_card = new Answer_card(answer);

            setEventButtonDelete(answer_card);

            setEventCheckbox(answer_card, VBox_detailQuestion_SubjectManagement);

            VBox_detailQuestion_SubjectManagement.getChildren().add(answer_card.getHBox());
        }
    }

    @FXML
    void btn_addAnswer_detailQuestion_SubjectManagement(ActionEvent event) {

        Answer_card answer_card = new Answer_card(new Answer());

        setEventButtonDelete(answer_card);
        setEventCheckbox(answer_card, VBox_detailQuestion_SubjectManagement);

        VBox_detailQuestion_SubjectManagement.getChildren().add(answer_card.getHBox());
    }

    public ArrayList<Answer> getAnswers(VBox vbox) {

        ArrayList<Answer> answers = new ArrayList<>();

        for (Node node : vbox.getChildren()) {
            if (node instanceof HBox) {
                HBox hBox = (HBox) node;
                Answer answer = new Answer();

                if(hBox.getUserData() instanceof Answer saved) {
                    answer.setAnswerId(saved.getAnswerId());
                    answer.setQuestionId(saved.getQuestionId());
                }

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
    void setOnActionMultiple_Detail(ActionEvent event) {
        CheckCheckBox.checkMultipleCheckBox(VBox_detailQuestion_SubjectManagement,
                checkbox_MultipleAnswers_detailQuestion_SubjectManagement);
    }

    @FXML
    void setOnActionMultiple_Add(ActionEvent event) {
        CheckCheckBox.checkMultipleCheckBox(VBox_addQuestion_SubjectManagement,
                checkbox_MultipleAnswers_addQuestion_SubjectManagement);
    }

    @FXML
    void btn_SaveChange_detailQuestion_SubjectManagement(ActionEvent event) {
        String contentQuestion = txtArea_ContentQuestion_detailQuestion_SubjectManagement.getText();

        if (contentQuestion.length() == 0 || contentQuestion == null || contentQuestion == "") {
            Notification.Error("Lỗi", "Nhập nội dung câu hỏi.");
            return;
        }
        if (contentQuestion.length() > 1000) {
            Notification.Error("Lỗi", "Content question is too long");
            return;
        }

        ArrayList<Answer> answers = getAnswers(VBox_detailQuestion_SubjectManagement);

        if (answers == null) {
            Notification.Error("Lỗi", "Nhập các lựa chọn.");
            return;
        }

        if (answers.size() < 2) {
            Notification.Error("Lỗi", "Cần ít nhất 2 lựa chọn.");
            return;
        }

        if (CheckCheckBox.checkChoiceNoOrOne(VBox_detailQuestion_SubjectManagement)) {
            Notification.Error("Lỗi", "Đánh dấu đáp án đúng.");
            return;
        }

        questionSelected.setContent(contentQuestion);

        questionSelected.setAnswers(getAnswers(VBox_detailQuestion_SubjectManagement));

        utils.UiJobs.change(() -> questionManager.updateQuestion(questionSelected), isUpdateSuccess -> {

        if (!isUpdateSuccess) {
            Notification.Error("Lỗi", "Update question failed");
            return;
        }

        boolean uiUse = AnchorPane_SubjectDetailQuestion_SubjectManagement.isVisible();

        if (uiUse)
            table_Question_SubjectManagement.getItems().set(indexSelected_Question_in_TableView, questionSelected);
        else
            table_Search_SubjectManagement.getItems().set(indexSelected_Question_in_TableView, questionSelected);

        Notification.Infomation("Thành công", "Đã lưu câu hỏi.");

        btn_cancel_SubjectManagement(event);

            });
    }

    @FXML
    void btn_QuestionDetail_ResultSearch_Hidden_SubjectManagement(ActionEvent event) {
        this.detailQuestion_SubjectManagement.toFront();
        this.detailQuestion_SubjectManagement.setVisible(true);

        questionSelected = table_Search_SubjectManagement.getSelectionModel().getSelectedItem();
        indexSelected_Question_in_TableView = table_Search_SubjectManagement.getSelectionModel().getSelectedIndex();

        if (questionSelected == null) {
            Notification.Error("Lỗi", "Đề chưa có câu. Chọn dòng ở ngân hàng rồi bấm Thêm câu đã chọn ↓.");
            return;
        }

        txtArea_ContentQuestion_detailQuestion_SubjectManagement.setText(questionSelected.getContent());
        checkbox_MultipleAnswers_detailQuestion_SubjectManagement.setSelected(
                questionSelected.getAnswers().stream().filter(Answer::isCorrect).count() > 1);

        VBox_detailQuestion_SubjectManagement.getChildren().clear();

        for (Answer answer : questionSelected.getAnswers()) {
            Answer_card answer_card = new Answer_card(answer);
            setEventButtonDelete(answer_card);
            setEventCheckbox(answer_card, VBox_detailQuestion_SubjectManagement);
            VBox_detailQuestion_SubjectManagement.getChildren().add(answer_card.getHBox());
        }
    }

    // Func Rename
    @FXML
    void btn_Rename_Hidden_SubjectManagement(ActionEvent event) {
        this.renameSubject_SubjectManagement.setVisible(true);

        tf_SubjectName_Rename_SubjectManagement.clear();

        lb_SubjectName_Rename_SubjectManagement.setText(subject_Current_SubjectManagement.getSubjectName());
        lb_SubjectID_Rename_SubjectManagement.setText("Mã: #"
                + (subject_Current_SubjectManagement.getSubjectId() >= 10
                        ? subject_Current_SubjectManagement.getSubjectId()
                        : "0" + subject_Current_SubjectManagement.getSubjectId()));

    }

    @FXML
    void btn_Rename_SubjectManagement(ActionEvent event) {
        String subjectName = tf_SubjectName_Rename_SubjectManagement.getText();

        if (subjectName.length() == 0 || subjectName == null || subjectName == "") {
            Notification.Error("Lỗi", "Please enter subject name");
            return;
        }
        if (subjectName.length() > 100) {
            Notification.Error("Lỗi", "Subject name is too long");
            return;
        }

        // set subject name
        subject_Current_SubjectManagement.setSubjectName(subjectName);

        // Func Rename Group here
        utils.UiJobs.change(() -> subjectManager.updateSubject(subject_Current_SubjectManagement), isRenameSuccess -> {
        if (!isRenameSuccess) {
            Notification.Error("Lỗi", "Rename subject failed");
            return;
        }

        lb_SubjectName_SubjectManagement.setText(subjectName);

        Notification.Infomation("Thành công", "Rename subject successfully");

        btn_cancel_SubjectManagement(event);

            });
    }

    // Func Add Question
    @FXML
    void btn_AddQuestion_Hidden_SubjectManagement(ActionEvent event) {
        VBox_addQuestion_SubjectManagement.getChildren().clear();
        this.addNewQuestion_SubjectManagement.setVisible(true);
    }

    @FXML
    void btn_addQuestion_SubjectMangement(ActionEvent event) {
        String content = txtArea_ContentQuestion_addQuestion_SubjectManagement.getText();

        if (content.length() == 0 || content == null || content == "") {
            Notification.Error("Lỗi", "Nhập nội dung câu hỏi.");
            return;
        }
        if (content.length() > 1000) {
            Notification.Error("Lỗi", "Content question is too long");
            return;
        }

        ArrayList<Answer> answers = getAnswers(VBox_addQuestion_SubjectManagement);

        if (answers == null) {
            Notification.Error("Lỗi", "Nhập các lựa chọn.");
            return;
        }

        if (answers.size() < 2) {
            Notification.Error("Lỗi", "Cần ít nhất 2 lựa chọn.");
            return;
        }

        if (CheckCheckBox.checkChoiceNoOrOne(VBox_addQuestion_SubjectManagement)) {
            Notification.Error("Lỗi", "Đánh dấu đáp án đúng.");
            return;
        }

        int subjectId = subject_Current_SubjectManagement.getSubjectId();

        Question newQuestion = new Question(0, subjectId, "Chapter1", 1, content, answers, false);

        utils.UiJobs.change(() -> questionManager.createQuestion(newQuestion), isCreateSuccess -> {

        if (!isCreateSuccess) {
            Notification.Error("Lỗi", "Create question failed");
            return;
        }
        totalQuestion++;
        lb_QuantityQuestion_SubjectManagement.setText(table_Question_SubjectManagement.getItems().size() + " câu");

        table_Question_SubjectManagement.getItems().add(newQuestion);

        Notification.Infomation("Thành công", "Đã thêm câu hỏi.");

        btn_cancel_SubjectManagement(event);
            });
    }

    @FXML
    void btn_addAnswer_addQuestion_SubjectManagement(ActionEvent event) {

        Answer_card answer_card = new Answer_card(new Answer());

        setEventButtonDelete(answer_card);

        setEventCheckbox(answer_card, VBox_addQuestion_SubjectManagement);

        VBox_addQuestion_SubjectManagement.getChildren().add(answer_card.getHBox());

    }

    void setEventButtonDelete(Answer_card answer_card) {
        answer_card.getButton().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                if (addNewQuestion_SubjectManagement.isVisible()) {
                    VBox_addQuestion_SubjectManagement.getChildren().remove(answer_card.getHBox());
                    return;
                }

                VBox_detailQuestion_SubjectManagement.getChildren().remove(answer_card.getHBox());
            }
        });
    }

    void setEventCheckbox(Answer_card answer_card, VBox vbox) {
        answer_card.getCheckBox().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                boolean isMultiple;

                boolean uiUse = addNewQuestion_SubjectManagement.isVisible();

                if (uiUse)
                    isMultiple = checkbox_MultipleAnswers_addQuestion_SubjectManagement.isSelected();
                else
                    isMultiple = checkbox_MultipleAnswers_detailQuestion_SubjectManagement.isSelected();

                boolean isCheckBox = CheckCheckBox.checkTextBox(vbox);

                if (!isMultiple && !isCheckBox) {
                    answer_card.getCheckBox().setSelected(false);
                    Notification.Error("Lỗi", "Câu này chỉ cho phép một đáp án đúng.");
                    return;
                }
            }
        });
    }

    // Func search subject
    @FXML
    void btn_SearchQuestion_SubjectManagement(ActionEvent event) {

        this.AnchorPane_SubjectDetailQuestion_SubjectManagement.setVisible(false);
        this.AnchorPane_ResultSearchQuestion_SubjectManagement.setVisible(true);

        String keyWord = tf_SearchQuestion_SubjectManagement.getText();

        if (keyWord.length() == 0 || keyWord == null || keyWord == "") {
            Notification.Error("Lỗi", "Nhập từ khóa tìm kiếm.");
            return;
        }
        if (keyWord.length() > 191) {
            Notification.Error("Lỗi", "Keyword is too long");
            return;
        }

        // Func Search Question
        utils.UiJobs.run(null,()->questionManager.searchQuestions(subject_Current_SubjectManagement
                .getSubjectId(), keyWord), listQuestion -> {

        if (listQuestion.size() == 0) {
            Notification.Error("Lỗi", "Không tìm thấy câu hỏi. Xóa từ khóa để xem lại.");
            return;
        }

        lb_totalQuestion_SubjectManagement.setText(listQuestion.size() + " câu");

        table_Search_SubjectManagement.getItems().clear();

        table_Search_SubjectManagement.setItems(loadQuestion_tableViewQuestionSearch_QuestionManagement(listQuestion));

            });
    }

    public ObservableList<Question> loadQuestion_tableViewQuestionSearch_QuestionManagement(List<Question> list) {

        observableList = FXCollections.observableArrayList(list);

        ID_TableColumnSearch_subjectDetail
                .setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_TableColumnSearch_subjectDetail
                .setCellValueFactory(new PropertyValueFactory<Question, String>("content"));

        return observableList;

    }

    @FXML
    void btn_ArchiveQuestion_ResultSearch_SubjectManagement(ActionEvent event) {

    }

    // Export Question
    @FXML
    void btn_ExportQuestion_SubjectManagement(ActionEvent event) {
        File file_Current = OpenFileExplorer.Save(event);

        if (file_Current == null) {
            Notification.Error("Lỗi", "Chọn tệp trước.");
            return;
        }
        String fileNameExel = file_Current.getPath();
        utils.UiJobs.run(null,()->questionManager.exportQuestions(subject_Current_SubjectManagement, fileNameExel),check_ExportExel->{
        if (!check_ExportExel) {
            Notification.Infomation("Lỗi", "Không xuất được tệp.");
            return;
        }

        if (Notification.Comfrim("Xác nhận",
                "Mở tệp vừa xuất?").getResult() == ButtonType.YES)
            OpenFileExel_Export(new File(fileNameExel));
        });
    }

    // Import Question
    @FXML
    void btn_ImportQuestion_SubjectManagement(ActionEvent event) {
        File file=OpenFileExplorer.Open(event);if(file==null)return;
        String extension=file.getName().substring(file.getName().lastIndexOf('.')+1);
        if(!extension.equalsIgnoreCase("xlsx") && !extension.equalsIgnoreCase("xls")){Notification.Error("Nhập câu hỏi","Chọn tệp Excel .xlsx hoặc .xls.");return;}
        utils.UiJobs.change(()->questionManager.importQuestions(subject_Current_SubjectManagement,file.getPath()),accepted->{
            if(!accepted){Notification.Error("Nhập câu hỏi","Không nhập được tệp.");return;}
            var rows=questionManager.getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());
            table_Question_SubjectManagement.getItems().setAll(rows);lb_QuantityQuestion_SubjectManagement.setText(rows.size()+" câu");
            Notification.Infomation("Thành công","Đã nhập dữ liệu từ tệp.");
        });
    }

    // Open File
    private void OpenFileExel_Export(File fileOpen) {
        try {
            Desktop.getDesktop().open(fileOpen);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Load Scene
    public void load_Scene_AnchorPane(ActionEvent event, String url_ui) {
        AnchorPane insidePane;
        try {
            insidePane = new FXMLLoader(
                    getClass().getResource(url_ui))
                    .load();
            new Screencontainer_controller().setAnchor(insidePane);
            Scene scene = (Scene) ((Node) event.getSource()).getScene();
            AnchorPane anchor = (AnchorPane) scene.lookup("#mainbody");
            anchor.getChildren().clear();
            anchor.getChildren().add(insidePane);
        } catch (IOException e) {
            System.out.println("Error in loading subject_controller load_Scene_AnchorPane");
            e.printStackTrace();
        }

    }

    private components.CatalogToolbar catalogToolbar;
    @FXML private javafx.scene.layout.VBox catalogHeader;
    private void installCatalogToolbar(){
        if(catalogHeader==null)return;
        catalogToolbar=new components.CatalogToolbar(flowpane_mainbody,components.CatalogToolbar::labels,n->{if(n.getUserData() instanceof Subject_card card)return utils.AdminData.select(model.Question.class,v->v.getSubjectId()==card.getSubject().getSubjectId()).size();return 0;},"câu hỏi");
        catalogHeader.getChildren().setAll(catalogToolbar);
    }

    // Load List Group
    void LoadListGroup() {
        utils.EmptyState.show(flowpane_mainbody,"Đang tải môn học của workspace...",()->utils.UiJobs.run(flowpane_mainbody,utils.AdminData::refresh,ignored->LoadListGroup()));
        try {
            subject_list=subjectManager.getAllSubject(Workspace_controller.current_WorkSpaceID);
            flowpane_mainbody.getChildren().clear();
            for(Subject item:subject_list) {var card=new Subject_card(item);card.getGroup_Instance().setUserData(card);add_Group_FlowPane(card);}
            javafx.application.Platform.runLater(this::installCatalogToolbar);
            if(subject_list.isEmpty()) utils.EmptyState.show(flowpane_mainbody,"Workspace này chưa có môn học. Dùng nút Tạo mới ở góc phải.",()->utils.UiJobs.run(flowpane_mainbody,utils.AdminData::refresh,ignored->LoadListGroup()));
        } catch(RuntimeException failure) {
            utils.EmptyState.show(flowpane_mainbody,"Không tải được môn học. Kiểm tra database; đây không phải kết luận không có dữ liệu.",()->utils.UiJobs.run(flowpane_mainbody,utils.AdminData::refresh,ignored->LoadListGroup()));
        }
    }

    void setAction_Archive(Subject_card subject) {
        subject.getArchive_btn().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                archive_NewSubject.setVisible(true);

                tf_Subject_ConfirmName_Archive.clear();

                subject_Current_SubjectManagement = subject.getSubject();

                indexSelected_AnchorPane_in_FlowPane = flowpane_mainbody.getChildren()
                        .indexOf(subject.getGroup_Instance());

                if (archive_NewSubject.isVisible()) {
                    lb_Subject_ID_Archive
                            .setText("Mã môn: " + subject_Current_SubjectManagement.getSubjectId() + "");
                    lb_Subject_Name_Archive.setText(subject_Current_SubjectManagement.getSubjectName());
                    lb_SubjectConfirm_Archive_SubjectManagement.setText(
                            "Để xác nhận, nhập \"" + subject_Current_SubjectManagement.getSubjectName()
                                    + "\" vào ô bên dưới");
                }

            }
        });
    }

    void setAction_Details(Subject_card subject) {
        subject.getDetails_btn().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                // System.out.println("Chi tiết");

                subject_Current_SubjectManagement = subject.getSubject();

                Subject_controller.question_list = questionManager
                        .getAllQuestionsBySubject(subject_Current_SubjectManagement.getSubjectId());

                Subject_controller.totalQuestion = question_list.size();

                btn_details_Group(event);
            }
        });
    }

    // Add group for flowpane
    public void add_Group_FlowPane(Subject_card subject) {
        flowpane_mainbody.getChildren().removeIf(node -> node instanceof javafx.scene.layout.VBox);
        Insets margin = new Insets(12, 12, 0, 0);

        FlowPane.setMargin(subject.getGroup_Instance(), margin);

        this.flowpane_mainbody.getChildren().add(subject.getGroup_Instance());

        // setAction_Archive_Details(subject);

        setAction_Archive(subject);
        setAction_Details(subject);
    }

    // Load List Question
    void LoadListQuestion() {

        // System.out.println(loadQuestion_tableViewQuestion_QuestionManagement(Subject_controller.question_list));

        table_Question_SubjectManagement.getItems().clear();

        table_Question_SubjectManagement
                .setItems(loadQuestion_tableViewQuestion_QuestionManagement(Subject_controller.question_list));

        lb_SubjectName_SubjectManagement.setText(subject_Current_SubjectManagement.getSubjectName());
        lb_SubjectID_SubjectManagement
                .setText(
                        "Mã: #"
                                + (subject_Current_SubjectManagement.getSubjectId() >= 10
                                        ? subject_Current_SubjectManagement
                                                .getSubjectId()
                                        : "0" + subject_Current_SubjectManagement.getSubjectId()));

        lb_DateCreate_SubjectManagemennt.setText(subject_Current_SubjectManagement.getCreateDate()
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));

        lb_QuantityQuestion_SubjectManagement.setText(table_Question_SubjectManagement.getItems().size() + " câu");

    }

    // Load ObservableList
    public ObservableList<Question> loadQuestion_tableViewQuestion_QuestionManagement(List<Question> list) {

        observableList = FXCollections.observableArrayList(list);

        ID_TableColumn_subjectDetail.setCellValueFactory(new PropertyValueFactory<Question, Integer>("questionId"));
        Question_TableColumn_subjectDetail.setCellValueFactory(new PropertyValueFactory<Question, String>("content"));

        return observableList;

    }

    // initialize
    @Override
    public void initialize(URL location, ResourceBundle resources) {
        table_Question_SubjectManagement.setPlaceholder(new Label("Môn này chưa có câu hỏi. Bấm Thêm câu hỏi để nhập dữ liệu."));
        table_Search_SubjectManagement.setPlaceholder(new Label("Không có kết quả. Xóa từ khóa rồi tìm lại để xem câu hỏi của môn."));
        utils.TableText.wrap(Question_TableColumn_subjectDetail);
        utils.TableText.wrap(Question_TableColumnSearch_subjectDetail);
        // LoadListGroup & Set button details & button archive

        LoadListGroup();

        if (question_list != null && location.getPath().endsWith("subject-detail+search-result.fxml")) {
            LoadListQuestion();
        }

    }

    /* ================================================================ */
}

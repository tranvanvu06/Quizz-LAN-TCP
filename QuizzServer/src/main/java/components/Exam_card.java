package components;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Insets;
import model.*;

public class Exam_card {
    private final Exam exam;
    private final Subject subject;
    private final AnchorPane content = new AnchorPane();
    private final Button archive_btn = new Button("Lưu trữ");
    private final Button details_btn = new Button("Chi tiết");
    public Exam_card(Exam exam, Subject subject) {
        this.exam=exam; this.subject = subject;
        Label name=new Label(exam.getName()); name.setWrapText(true); name.setMinHeight(Region.USE_PREF_SIZE);
        name.setStyle("-fx-font-size:15px;-fx-font-weight:bold;"); name.setTooltip(new Tooltip(name.getText()));
        Label id=new Label("Mã đề: " + exam.getExamId());
        Label info=new Label(subject.getSubjectName() + " · " + exam.getQuestionsIds().size() + " câu"); info.setWrapText(true); info.setMinHeight(Region.USE_PREF_SIZE);
        details_btn.getStyleClass().add("button-xanhnhat"); archive_btn.getStyleClass().add("button-donhat");
        HBox actions=new HBox(10,archive_btn,details_btn);
        VBox box=new VBox(10,name,id,info,actions); box.setPadding(new Insets(14));
        content.getChildren().add(box); AnchorPane.setLeftAnchor(box,0.0); AnchorPane.setRightAnchor(box,0.0); AnchorPane.setTopAnchor(box,0.0);
        content.setPrefSize(340,185); content.setMinWidth(300); content.getStyleClass().add("small-pane");
    }
    public void setUp() { }
    public AnchorPane getExam_Instance() { return content; }
    public Button getDetails_btn() { return details_btn; }
    public Button getArchive_btn() { return archive_btn; }
    public Exam getExam() { return exam; }
    public Subject getSubject() { return subject; }
}

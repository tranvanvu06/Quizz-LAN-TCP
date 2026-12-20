package components;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Insets;
import model.*;

public class Subject_card {
    private final Subject subject;

    private final AnchorPane content = new AnchorPane();
    private final Button archive_btn = new Button("Lưu trữ");
    private final Button details_btn = new Button("Chi tiết");
    public Subject_card(Subject subject) {
        this.subject=subject;
        Label name=new Label(subject.getSubjectName()); name.setWrapText(true); name.setMinHeight(Region.USE_PREF_SIZE);
        name.setStyle("-fx-font-size:15px;-fx-font-weight:bold;"); name.setTooltip(new Tooltip(name.getText()));
        Label id=new Label("Mã môn: " + subject.getSubjectId());
        Label info=new Label("Ngày tạo: " + subject.getCreateDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))); info.setWrapText(true); info.setMinHeight(Region.USE_PREF_SIZE);
        details_btn.getStyleClass().add("button-xanhdam"); archive_btn.getStyleClass().add("button-donhat");
        long count=utils.AdminData.select(model.Question.class,v->v.getSubjectId()==subject.getSubjectId()).size(); Label quantity=new Label(count+" câu hỏi");Label badge=new Label(subject.isArchive()?"Đã lưu trữ":"Đang hoạt động");badge.getStyleClass().add("badge");
        HBox actions=new HBox(10,details_btn,archive_btn);
        VBox box=new VBox(10,badge,name,id,info,quantity,actions); box.setPadding(new Insets(14));
        content.getChildren().add(box); AnchorPane.setLeftAnchor(box,0.0); AnchorPane.setRightAnchor(box,0.0); AnchorPane.setTopAnchor(box,0.0);
        content.setPrefSize(300,205); content.setMinWidth(270); content.getStyleClass().add("small-pane");
    }
    public void setUp() { }
    public AnchorPane getGroup_Instance() { return content; }
    public Button getDetails_btn() { return details_btn; }
    public Button getArchive_btn() { return archive_btn; }
    public Subject getSubject() { return subject; }

}

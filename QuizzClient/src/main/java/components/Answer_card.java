package components;

import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
public class Answer_card {
    private final HBox hbox=new HBox(12);
    private final CheckBox checkBox=new CheckBox();
    public Answer_card(String content, boolean selected) {
        checkBox.setSelected(selected);
        Label text=new Label(content);text.setWrapText(true);text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxWidth(Double.MAX_VALUE);text.setPrefWidth(760);text.setStyle("-fx-font-size:15px;");
        HBox.setHgrow(text,Priority.ALWAYS);hbox.setStyle("-fx-padding:12px;-fx-border-color:#d0d5dd;-fx-border-radius:4;");
        hbox.getChildren().addAll(checkBox,text);
    }
    public HBox getHbox() {return hbox;}
    public CheckBox getCheckBox() {return checkBox;}
}

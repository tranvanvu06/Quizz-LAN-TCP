package utils;

import javafx.scene.control.*;
import javafx.scene.layout.*;
public final class EmptyState {
    private EmptyState() { }
    public static void show(FlowPane pane,String message,Runnable retry) {
        pane.getChildren().clear();
        Label label=new Label(message);label.setWrapText(true);label.setPrefWidth(650);
        Button reload=new Button("Tải lại");reload.setOnAction(e->retry.run());
        pane.getChildren().add(new VBox(12,label,reload));
    }
}

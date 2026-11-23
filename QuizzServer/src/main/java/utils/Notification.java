package utils;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Alert.AlertType;

public class Notification {

	public static void Error(String title, String content) {
        if(!javafx.application.Platform.isFxApplicationThread()){javafx.application.Platform.runLater(()->Error(title,content));return;}
		Alert typeAlert = new Alert(AlertType.ERROR);
		Button okButton = new Button("Cancel");
		okButton.setOnAction(event -> {
			typeAlert.hide();
		});
		typeAlert.setContentText(UiText.text(content));
        typeAlert.setHeaderText(null);
		// typeAlert.setHeaderText(Successfully);
		typeAlert.setTitle(UiText.text(title));
		((Button) typeAlert.getDialogPane().lookupButton(ButtonType.OK)).setText("Đóng");
        typeAlert.showAndWait();
	}

	public static Alert Comfrim(String title, String content) {
		Alert alert = new Alert(AlertType.CONFIRMATION, content, ButtonType.YES, ButtonType.CANCEL);
		alert.setContentText(UiText.text(content));
		alert.setHeaderText("Thông báo");
		alert.setTitle(UiText.text(title));
		((Button) alert.getDialogPane().lookupButton(ButtonType.YES)).setText("Có");
        ((Button) alert.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Hủy");
        alert.showAndWait();
		return alert;
	}

	public static void Infomation(String title, String content) {
        if(!javafx.application.Platform.isFxApplicationThread()){javafx.application.Platform.runLater(()->Infomation(title,content));return;}
		Alert typeAlert = new Alert(AlertType.INFORMATION);
		Button okButton = new Button("Cancel");
		okButton.setOnAction(event -> {
			typeAlert.hide();
		});
		typeAlert.setContentText(UiText.text(content));
        typeAlert.setHeaderText(null);
		// typeAlert.setHeaderText(Successfully);
		typeAlert.setTitle(UiText.text(title));
		((Button) typeAlert.getDialogPane().lookupButton(ButtonType.OK)).setText("Đóng");
        typeAlert.showAndWait();
	}
}

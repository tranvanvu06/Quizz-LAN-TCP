
package app;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.stage.Stage;
import utils.Constant;
import javafx.scene.Parent;
import javafx.scene.Scene;

public class Main extends Application {

	@Override
	public void start(Stage primaryStage) throws Exception {
		try {

			utils.AdminTheme.install();
				primaryStage.setTitle("Quizz Server v2");
			primaryStage.show();

			FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/workspace-management.fxml"));

			Parent root = (Parent) loader.load();

			Scene scene = new Scene(root, Constant.ScreenSize.WIDTH, Constant.ScreenSize.HEIGHT);

			primaryStage.setMinWidth(1100);
			primaryStage.setMinHeight(650);
			primaryStage.setScene(scene);
			primaryStage.setMaximized(true);

            primaryStage.setOnCloseRequest(event -> {
                event.consume();
                javafx.scene.control.Alert confirm=new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                    "Dừng Server sẽ ngắt kết nối, không chốt bài. Deadline vẫn giữ trong database và được kiểm tra khi mở lại. Dừng Server?",javafx.scene.control.ButtonType.YES,javafx.scene.control.ButtonType.CANCEL);
                if(confirm.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)==javafx.scene.control.ButtonType.YES) {
                    primaryStage.hide();java.util.concurrent.CompletableFuture.runAsync(exam.ExamRuntime::shutdown).whenComplete((v,e)->Platform.runLater(Platform::exit));
                }
            });
            Runtime.getRuntime().addShutdownHook(new Thread(()->{utils.UiJobs.shutdown();exam.ExamRuntime.shutdown();},"quizz-shutdown"));
            java.util.concurrent.CompletableFuture.runAsync(()->{
                try{exam.ExamRuntime.get();}catch(Exception unavailable){System.err.println("Exam v2 not started: verify V002 migration/configuration. Administration views remain available.");}
            });
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

    @Override public void stop(){utils.UiJobs.shutdown();}

	public static void main(String[] args) {
		launch(args);
	}
}

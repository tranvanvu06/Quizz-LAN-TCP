package readonly;

import static org.junit.jupiter.api.Assertions.*;
import data.WorkspaceDAO;
import services.WorkspaceManager;
import utils.SQLUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import model.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Explicitly opt-in: SELECT only against the configured existing database. No fixtures or writes. */
@EnabledIfEnvironmentVariable(named="QUIZZ_WORKSPACE_READONLY_TEST", matches="true")
class WorkspaceReadOnlyGuiTest {
    @BeforeAll static void startFx() { Platform.startup(() -> Platform.setImplicitExit(false)); }
    @AfterAll static void stopFx() { Platform.exit(); }

    @Test
    void connectionFailureRemainsVisibleInsteadOfLookingLikeAnEmptyDatabase() throws Exception {
        String previous = System.getProperty("quizz.db.url");
        System.setProperty("quizz.db.url", "jdbc:mysql://127.0.0.1:1/QuizzDB?connectTimeout=1000");
        try {
            assertThrows(IllegalStateException.class, () -> WorkspaceManager.getInstance().getAllWorkspace());
            FutureTask<Void> work = new FutureTask<>(() -> {
                Stage stage = new Stage();
                try {
                    Parent root = FXMLLoader.load(getClass().getResource("/ui/workspace-management.fxml"));
                    stage.setScene(new Scene(root, 960, 540)); stage.show();
                    assertTrue(((Label) root.lookup("#lb_WorkspaceLoadStatus")).getText().startsWith("Không tải được workspace."));
                    assertFalse(((Button) root.lookup("#btn_ReloadWorkspaces")).isDisabled());
                    controllers.Workspace_controller.current_WorkSpaceID=1;
                    for(String file:List.of("exam-management.fxml","student-management.fxml","subject-management.fxml")) {
                        Parent failed=FXMLLoader.load(getClass().getResource("/ui/"+file));
                        stage.setScene(new Scene(failed,1300,900));
                        if(file.equals("exam-management.fxml")) {
                            assertTrue(((Label)failed.lookup("#lb_ExamListStatus")).getText().startsWith("Không tải được đề thi."));
                        } else {
                            var cards=(javafx.scene.layout.FlowPane)failed.lookup("#flowpane_mainbody");
                            assertTrue(cards.getChildren().get(0).lookupAll(".label").stream()
                                    .anyMatch(n->n instanceof Label label && label.getText().startsWith("Không tải được")));
                        }
                    }
                } finally { stage.hide(); }
                return null;
            });
            Platform.runLater(work); work.get(10, TimeUnit.SECONDS);
        } finally {
            if (previous == null) System.clearProperty("quizz.db.url"); else System.setProperty("quizz.db.url", previous);
        }
    }

    @Test void existingWorkspacesReachTheDropdownAndReloadRecoversFromConnectionFailure() throws Exception {
        List<String> expected = new ArrayList<>();
        try (var connection = SQLUtils.getDataSource().getConnection()) {
            assertEquals("QuizzDB", connection.getCatalog());
            connection.setReadOnly(true);
            try (var statement = connection.prepareStatement("SELECT Name FROM Workspaces WHERE Archived=0 ORDER BY WorkspaceID");
                    var rows = statement.executeQuery()) {
                while (rows.next()) expected.add(rows.getString(1));
            }
        }
        assertTrue(expected.containsAll(List.of("DHSG", "DHKHTN", "DHBK")));
        assertEquals(expected, new WorkspaceDAO().getAll().stream().map(Workspace::getWorkspaceName).toList());
        assertEquals(expected, WorkspaceManager.getInstance().getAllWorkspace().stream().map(Workspace::getWorkspaceName).toList());
        String oldUrl = System.getProperty("quizz.db.url");
        try {
            // A refused local connection has no database writes and must produce an explicit error, not an empty success.
            System.setProperty("quizz.db.url", "jdbc:mysql://127.0.0.1:1/QuizzDB?connectTimeout=1000");
            assertThrows(IllegalStateException.class, () -> new WorkspaceDAO().getAll());
            FutureTask<Void> work = new FutureTask<>(() -> {
                Stage stage = new Stage();
                try {
                    Parent root = FXMLLoader.load(getClass().getResource("/ui/workspace-management.fxml"));
                    stage.setScene(new Scene(root, 960, 540)); stage.show();
                    @SuppressWarnings("unchecked")
                    ComboBox<Workspace> picker = (ComboBox<Workspace>) root.lookup("#ComboBox_WorkSpace_StackPane");
                    Label status = (Label) root.lookup("#lb_WorkspaceLoadStatus");
                    assertTrue(picker.getItems().isEmpty());
                    assertTrue(status.getText().startsWith("Không tải được workspace."));
                    if (oldUrl == null) System.clearProperty("quizz.db.url"); else System.setProperty("quizz.db.url", oldUrl);
                    ((Button) root.lookup("#btn_ReloadWorkspaces")).fire();
                    assertEquals(expected, picker.getItems().stream().map(Workspace::getWorkspaceName).toList());
                    assertEquals("Đã tải " + expected.size() + " workspace.", status.getText());
                    picker.show();
                    for (Workspace workspace : picker.getItems()) {
                        picker.getSelectionModel().select(workspace);
                        assertEquals(workspace.getWorkspaceName(), picker.getConverter().toString(picker.getValue()));
                    }
                    picker.hide();
                } finally { stage.hide(); }
                return null;
            });
            Platform.runLater(work); work.get(20, TimeUnit.SECONDS);
        } finally {
            if (oldUrl == null) System.clearProperty("quizz.db.url"); else System.setProperty("quizz.db.url", oldUrl);
        }
    }
}

package utils;
import javafx.stage.Window;import javafx.collections.ListChangeListener;import javafx.scene.control.*;
/** Apply the Server stylesheet to native JavaFX dialogs as well as FXML scenes. */
public final class AdminTheme {
 private static boolean installed;private AdminTheme(){}
 public static void install(){if(installed)return;installed=true;Window.getWindows().addListener((ListChangeListener<Window>)change->{while(change.next())if(change.wasAdded())for(Window window:change.getAddedSubList())apply(window);});for(Window window:Window.getWindows())apply(window);}
 private static void apply(Window window){var scene=window.getScene();if(scene==null)return;String css=AdminTheme.class.getResource("/css/style.css").toExternalForm();if(!scene.getStylesheets().contains(css))scene.getStylesheets().add(css);
  if(scene.getRoot() instanceof DialogPane pane&&pane.getButtonTypes().contains(ButtonType.YES)&&pane.getButtonTypes().contains(ButtonType.CANCEL)){if(pane.lookupButton(ButtonType.YES) instanceof Button yes)yes.setDefaultButton(false);if(pane.lookupButton(ButtonType.CANCEL) instanceof Button cancel)cancel.setDefaultButton(true);}
 }
}

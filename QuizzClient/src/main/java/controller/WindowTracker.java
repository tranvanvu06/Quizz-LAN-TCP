package controller;

import java.util.*;
import java.util.function.BooleanSupplier;
import javafx.animation.PauseTransition;
import javafx.beans.value.ChangeListener;
import javafx.stage.Stage;
import javafx.util.Duration;
import services.StartClient;

/** Observations only. Cannot identify another application or prevent OS switching. */
public final class WindowTracker implements AutoCloseable {
 private final Stage stage;private final StartClient client;private final BooleanSupplier active;
 private final Set<String> pending=new LinkedHashSet<>();private final PauseTransition debounce=new PauseTransition(Duration.millis(500));
 private final PauseTransition settle=new PauseTransition(Duration.millis(350));private int dialogs;private boolean warming=true;
 private final ChangeListener<Boolean> focus=(o,a,b)->observe(b?"FOCUS_GAINED":"FOCUS_LOST");
 private final ChangeListener<Boolean> minimized=(o,a,b)->observe(b?"MINIMIZED":"RESTORED");
 private final ChangeListener<Boolean> fullscreen=(o,a,b)->observe(b?"FULLSCREEN_ENTER":"FULLSCREEN_EXIT");
 public WindowTracker(Stage stage,StartClient client,BooleanSupplier active) {
  this.stage=stage;this.client=client;this.active=active;
  debounce.setOnFinished(e->flush());settle.setOnFinished(e->dialogs=Math.max(0,dialogs-1));
  stage.focusedProperty().addListener(focus);stage.iconifiedProperty().addListener(minimized);stage.fullScreenProperty().addListener(fullscreen);
  PauseTransition warmup=new PauseTransition(Duration.millis(700));warmup.setOnFinished(e->warming=false);warmup.play();
 }
 private void observe(String event){if(warming || dialogs>0 || !active.getAsBoolean())return;pending.add(event);debounce.playFromStart();}
 private void flush(){if(!pending.isEmpty()){client.recordWindow(List.copyOf(pending));pending.clear();}}
 public void closeRequest(){if(active.getAsBoolean()){pending.add("CLOSE_REQUEST");debounce.stop();flush();}}
 public void beginDialog(){settle.stop();dialogs=1;debounce.stop();flush();}
 public void endDialog(){settle.playFromStart();}
 public void close(){debounce.stop();settle.stop();flush();stage.focusedProperty().removeListener(focus);stage.iconifiedProperty().removeListener(minimized);stage.fullScreenProperty().removeListener(fullscreen);}
}

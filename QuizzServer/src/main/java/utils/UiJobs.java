package utils;
import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicBoolean;import java.util.function.*;import javafx.application.Platform;import javafx.scene.Node;import javafx.scene.Scene;
/** Bounded I/O workers. Callbacks run on FX only while the originating view remains attached. */
public final class UiJobs {
 private static final ExecutorService IO=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"quizz-ui-io");t.setDaemon(true);return t;});
 private static final AtomicBoolean CLOSED=new AtomicBoolean();
 private static final Map<Node,Lease> BUSY=new WeakHashMap<>();
 private static final class Lease {int count;final boolean disabled;Lease(Node n){disabled=n.isDisable();}}
 private UiJobs(){}
 public static <T> void run(Node busy,Callable<T> task,Consumer<T> success,Consumer<Throwable> failure) {
  if(!Platform.isFxApplicationThread())throw new IllegalStateException("UI jobs must be submitted from JavaFX");
  if(CLOSED.get())return;
  Scene origin=busy==null?null:busy.getScene();
  if(busy!=null){Lease lease=BUSY.computeIfAbsent(busy,Lease::new);lease.count++;busy.setDisable(true);}
  CompletableFuture.supplyAsync(()->{try{return task.call();}catch(Exception e){throw new CompletionException(e);}},IO).whenComplete((result,error)->{
   if(CLOSED.get())return;
   Platform.runLater(()->{
    if(busy!=null){Lease lease=BUSY.get(busy);if(lease!=null && --lease.count==0){BUSY.remove(busy);busy.setDisable(lease.disabled);}}
    if(CLOSED.get() || (origin!=null && busy.getScene()!=origin))return;
    if(error==null)success.accept(result);else{Throwable cause=error;while(cause.getCause()!=null)cause=cause.getCause();failure.accept(cause);}
   });
  });
 }
 public static <T> void change(Callable<T> task,Consumer<T> success) {
  Node root=javafx.stage.Window.getWindows().stream().filter(w->w.isShowing() && w.getScene()!=null && !(w.getScene().getRoot() instanceof javafx.scene.control.DialogPane)).map(w->(Node)w.getScene().getRoot()).findFirst().orElse(null);
  run(root,()->{T value=task.call();AdminData.refresh();return value;},success);
 }
 public static <T> void run(Node busy,Callable<T> task,Consumer<T> success){run(busy,task,success,error->Notification.Error("Dữ liệu chưa được xác nhận","Chưa xác nhận được dữ liệu sau thao tác. Tải lại trước khi thử ghi lại; không coi đây là dữ liệu rỗng."));}
 public static void shutdown(){if(CLOSED.compareAndSet(false,true))IO.shutdownNow();}
}

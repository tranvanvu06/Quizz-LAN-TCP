package integration;
import exam.ExamRuntime;import java.nio.file.*;
/** Runs the actual application runtime in a distinct JVM, without any test-only engine hooks. */
public class ServerRecoveryProcess {
 public static void main(String[] args)throws Exception {
  Runtime.getRuntime().addShutdownHook(new Thread(ExamRuntime::shutdown));ExamRuntime.get();Files.writeString(Path.of(args[0]),"ready");
  for(;;)Thread.sleep(1000);
 }
}

package integration;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;import static org.junit.jupiter.api.Assertions.*;
import exam.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.*;import quizz.protocol.*;import static quizz.protocol.Protocol.*;

@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
class ProcessRecoveryTest {
 @Test void killedServerProcessRestoresListenerAndFinalizesExpiredOfflineAttemptBeforeAuthentication()throws Exception {
  var f=Phase2Fixture.create();int port;try(var reserve=new ServerSocket(0)){port=reserve.getLocalPort();}int host;long attempt,deadline;
  try(var engine=new ExamEngine(utils.SQLUtils.getDataSource())) {
   host=f.session(engine,port);engine.store().tx(c->{ExamStore.update(c,"UPDATE ExamSessions SET DurationSeconds=3 WHERE HostExamID=?",host);return null;});engine.startSession(f.admin,host);
  }
  Process first=start();
  try(Socket socket=new Socket("127.0.0.1",port);var frame=new FramedConnection(socket.getInputStream(),socket.getOutputStream())) {
   socket.setSoTimeout(5000);frame.write(request("AUTH",UUID.randomUUID().toString(),null,f.auth(host)));var auth=frame.read().payload().path("data");attempt=auth.path("attemptId").asLong();deadline=auth.path("deadlineAt").asLong();String token=auth.path("sessionToken").asText();
   var save=object().put("attemptId",attempt).put("revision",1).put("questionId",f.questions.get(0).getQuestionId()).put("answerId",11);frame.write(request("SAVE_ANSWER",UUID.randomUUID().toString(),token,save));
   assertTrue(frame.read().payload().path("ok").asBoolean());first.destroyForcibly();assertTrue(first.waitFor(5,TimeUnit.SECONDS));
  }finally{first.destroyForcibly();}
  Thread.sleep(Math.max(1,deadline-System.currentTimeMillis()+50));Process next=start();
  try(Socket socket=new Socket("127.0.0.1",port);var frame=new FramedConnection(socket.getInputStream(),socket.getOutputStream())) {
   socket.setSoTimeout(5000);frame.write(request("AUTH",UUID.randomUUID().toString(),null,f.auth(host)));var state=frame.read().payload().path("data");assertEquals(attempt,state.path("attemptId").asLong());assertEquals(deadline,state.path("deadlineAt").asLong());assertEquals("EXPIRED",state.path("attemptState").asText());assertEquals(3.33,state.path("score").asDouble());assertEquals(1,new data.SubmissionDAO().getByHostExamID(host).size());
  }finally{next.destroy();if(!next.waitFor(5,TimeUnit.SECONDS)){next.destroyForcibly();next.waitFor(5,TimeUnit.SECONDS);}new ExamStore(utils.SQLUtils.getDataSource()).tx(c->{ExamStore.update(c,"UPDATE ExamSessions SET ListenerEnabled=0 WHERE HostExamID=?",host);return null;});}
 }
 private Process start()throws Exception {
  Path ready=Files.createTempFile("quizz-server-restart-",".txt");var process=new ProcessBuilder("java","-cp",System.getProperty("java.class.path"),"integration.ServerRecoveryProcess",ready.toString()).redirectErrorStream(true).start();
  long until=System.nanoTime()+8_000_000_000L;while(Files.size(ready)==0 && process.isAlive() && System.nanoTime()<until)Thread.sleep(20);
  if(Files.size(ready)==0){process.destroyForcibly();throw new AssertionError("Runtime did not recover");}return process;
 }
}

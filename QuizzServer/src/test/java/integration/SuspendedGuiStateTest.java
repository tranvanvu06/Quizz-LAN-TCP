package integration;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;import static org.junit.jupiter.api.Assertions.*;
import javafx.application.Platform;import javafx.scene.Scene;import javafx.scene.control.*;import javafx.stage.Stage;
import java.util.*;import java.util.concurrent.*;import exam.*;import controllers.ExamSessionPane;import quizz.protocol.Protocol;import com.fasterxml.jackson.databind.node.ObjectNode;
@EnabledIfEnvironmentVariable(named="QUIZZ_SUSPENDED_GUI_TEST",matches="true")
@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="QUIZZ_GUI_TEST",matches="true")
class SuspendedGuiStateTest {
 static <T>T fx(Callable<T> work)throws Exception{FutureTask<T> f=new FutureTask<>(work);Platform.runLater(f);return f.get(10,TimeUnit.SECONDS);}
 @Test void realDeadlineLeavesSuspendedAttemptUngradedAndClearlyLabelsTheView()throws Exception {
  Phase2Fixture fixture=Phase2Fixture.create();ExamRuntime runtime=ExamRuntime.get();int host=runtime.open(fixture.admin,fixture.host(),0).getHostId();Stage[] window={null};
  try {
   var engine=runtime.engine;var transport=new ExamEngine.Transport(){public void event(ObjectNode event){}public void close(){}};
   var peer=new ExamEngine.Peer(host,"127.0.0.1",transport);var auth=engine.handle(peer,Protocol.request("AUTH",UUID.randomUUID().toString(),null,fixture.auth(host)));long id=auth.path("attemptId").asLong();String token=auth.path("sessionToken").asText();
   engine.startSession(fixture.admin,host);engine.handle(peer,Protocol.request("SAVE_ANSWER",UUID.randomUUID().toString(),token,Protocol.object().put("attemptId",id).put("revision",1).put("questionId",fixture.questions.get(0).getQuestionId()).put("answerId",11)));
   engine.suspend(fixture.admin,host,id,"DEMO: kiểm tra đình chỉ quá hạn");Platform.startup(()->Platform.setImplicitExit(false));
   fx(()->{window[0]=new Stage();window[0].setScene(new Scene(new ExamSessionPane(fixture.admin,fixture.workspace.getWorkspaceId(),host),1300,800));window[0].show();return null;});
   long deadline=engine.sessionInfo(host).path("deadlineAt").asLong();System.out.println("ISOLATED GUI: waiting for actual one-minute deadline; no clock/deadline change.");
   while(System.currentTimeMillis()<deadline+1500)Thread.sleep(200);
   var row=engine.store().tx(c->ExamStore.one(c,"SELECT State,Score,SubmissionID,Answers FROM ExamAttempts WHERE AttemptID=?",id));assertEquals("SUSPENDED",row.path("State").asText());assertTrue(row.path("Score").isNull());assertTrue(row.path("SubmissionID").isNull());assertEquals(1,Protocol.JSON.readTree(row.path("Answers").asText()).size());
   long until=System.nanoTime()+8_000_000_000L;boolean clear=false;
   while(!clear && System.nanoTime()<until){clear=fx(()->{@SuppressWarnings("unchecked")TableView<ObjectNode> table=(TableView<ObjectNode>)window[0].getScene().lookup("#liveClients");if(table.getItems().isEmpty())return false;ObjectNode r=table.getItems().get(0);String state="",score="";for(var col:table.getColumns()){if(col.getText().equals("Trạng thái bài"))state=String.valueOf(col.getCellData(r));if(col.getText().equals("Điểm /10"))score=String.valueOf(col.getCellData(r));}return state.contains("quá hạn") && state.contains("chưa chấm") && score.equals("Chưa chấm");});if(!clear)Thread.sleep(100);}
   assertTrue(clear);var denied=new ExamEngine.Peer(host,"127.0.0.1",transport);assertEquals("SUSPENDED",assertThrows(Protocol.Fault.class,()->engine.handle(denied,Protocol.request("AUTH",UUID.randomUUID().toString(),null,fixture.auth(host)))).code);
   engine.closeSession(fixture.admin,host);runtime.stopListener(fixture.admin,host);System.out.println("ISOLATED GUI PASS: overdue SUSPENDED retained answers, NULL score/result, clear label, login denied.");
  }finally{ExamRuntime.shutdown();if(window[0]!=null)fx(()->{window[0].hide();return null;});Platform.exit();}
 }
}

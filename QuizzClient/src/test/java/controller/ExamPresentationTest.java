package controller;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static quizz.protocol.Protocol.*;

class ExamPresentationTest {
 @Test void oldAckCannotConfirmNewChoiceOrClear() {
  var ui=new ExamPresentation();long first=ui.choose(91,7),second=ui.choose(91,3);
  ui.complete(91,first,true,object().put("91",7));assertEquals(3,ui.choice(91));assertTrue(ui.unconfirmed());
  ui.complete(91,second,true,object().put("91",3));assertFalse(ui.unconfirmed());assertEquals(3,ui.choice(91));
  long clear=ui.choose(91,null);ui.accept(object().put("91",3));assertNull(ui.choice(91));assertTrue(ui.unconfirmed());
  ui.complete(91,clear,true,object());assertNull(ui.choice(91));assertFalse(ui.unconfirmed());
 }
 @Test void failedSelectionSurvivesHeartbeatAndOldCompletion() {
  var ui=new ExamPresentation();ui.accept(object().put("8",2));long a=ui.choose(8,5);ui.complete(8,a,false,object().put("8",2));
  ui.accept(object().put("8",2));assertEquals(5,ui.choice(8));assertTrue(ui.failed());
  long b=ui.choose(8,6);ui.complete(8,a,false,object().put("8",2));assertFalse(ui.failed());assertEquals(6,ui.choice(8));
  ui.complete(8,b,true,object().put("8",6));assertFalse(ui.unconfirmed());
 }
 @Test void progressCountsActualQuestionIdsAndIndependentScreens() {
  var questions=JSON.createArrayNode().add(object().put("questionId",91)).add(object().put("questionId",8));
  var ui=new ExamPresentation();ui.accept(object().put("91",4).put("999",1));assertEquals(1,ui.answered(questions));
  ui.choose(8,3);assertEquals(2,ui.answered(questions));ui.choose(91,null);assertEquals(1,ui.answered(questions));
  assertEquals(0,new ExamPresentation().answered(questions));
 }
}

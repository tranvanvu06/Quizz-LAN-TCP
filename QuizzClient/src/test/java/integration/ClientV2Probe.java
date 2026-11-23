package integration;

import services.*;import java.util.concurrent.*;
/** Synthetic credential is supplied only in child environment, never command line or stdout. */
public class ClientV2Probe {
 public static void main(String[] args)throws Exception {
  String password=System.getenv("QUIZZ_PROBE_PASSWORD");int port=Integer.parseInt(args[0]),host=Integer.parseInt(args[1]);long attempt,deadline;
  try(var first=new StartClient(System.getenv("QUIZZ_PROBE_STUDENT"),password,"127.0.0.1",port,host)) {
   var state=first.whenReady().get(15,TimeUnit.SECONDS);attempt=state.path("attemptId").asLong();deadline=state.path("deadlineAt").asLong();
   if(state.toString().contains("correctAnswerId") || state.toString().contains("isCorrect"))throw new AssertionError("Answer key leaked");
   int q=state.path("questions").get(0).path("questionId").asInt();first.saveChoice(q,11).get(10,TimeUnit.SECONDS);first.leaveGracefully().get(5,TimeUnit.SECONDS);
  }
  Thread.sleep(150);
  try(var next=new StartClient(System.getenv("QUIZZ_PROBE_STUDENT"),password,"127.0.0.1",port,host)) {
   var state=next.whenReady().get(15,TimeUnit.SECONDS);if(state.path("attemptId").asLong()!=attempt || state.path("deadlineAt").asLong()!=deadline || state.path("answers").size()!=1)throw new AssertionError("Resume failed");
   for(int i=1;i<3;i++)next.saveChoice(state.path("questions").get(i).path("questionId").asInt(),(i+1)*11).get(10,TimeUnit.SECONDS);
   var result=next.submit().get(10,TimeUnit.SECONDS);if(result.path("score").asDouble()!=10 || !result.path("attemptState").asText().equals("SUBMITTED"))throw new AssertionError("Server result failed");
   next.leaveGracefully().get(5,TimeUnit.SECONDS);
  }
  System.out.println("Client JSON v2: authenticated, saved, reconnected with same deadline, submitted and received server result.");
 }
}

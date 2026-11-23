package integration;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.net.*;import java.io.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.*;
import exam.*;import services.StartServer;import quizz.protocol.*;import static quizz.protocol.Protocol.*;

@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
class NetworkV2Test {
 @Test void realClientProcessSavesResumesSubmitsAndPeerIpComesFromSocket()throws Exception {
  var f=Phase2Fixture.create();
  try(var engine=new ExamEngine(utils.SQLUtils.getDataSource());var socket=new ServerSocket(0)) {
   int host=f.session(engine,socket.getLocalPort());engine.startSession(f.admin,host);
   try(var server=new StartServer(engine,socket,host)) {
    server.startAccepting();Path client=Path.of("../QuizzClient").toAbsolutePath().normalize();
    var builder=new ProcessBuilder("java","-Dquizz.client.dataDir="+Files.createTempDirectory("quizz-client-probe-"),"-cp",client.resolve("target/test-classes")+File.pathSeparator+client.resolve("bin/QuizzClient.jar"),"integration.ClientV2Probe",Integer.toString(server.getPort()),Integer.toString(host));
    builder.environment().put("QUIZZ_PROBE_PASSWORD",f.password);builder.environment().put("QUIZZ_PROBE_STUDENT",f.student.getStudentId());builder.redirectErrorStream(true);Process process=builder.start();
    try{assertTrue(process.waitFor(40,TimeUnit.SECONDS));assertEquals(0,process.exitValue(),new String(process.getInputStream().readAllBytes()));}finally{process.destroyForcibly();}
    var rows=engine.monitor(f.admin,host);assertEquals(1,rows.size());assertEquals("127.0.0.1",rows.get(0).path("SourceIP").asText());assertEquals(10,rows.get(0).path("Score").asDouble());assertEquals(1,new data.SubmissionDAO().getByHostExamID(host).size());
    engine.closeSession(f.admin,host);engine.disableListener(f.admin,host);
   }
  }
 }
 @Test void frameBoundsTokenAndPortReuseAreEnforcedOnActualSockets()throws Exception {
  var f=Phase2Fixture.create();
  try(var engine=new ExamEngine(utils.SQLUtils.getDataSource());var reservation=new ServerSocket(0)) {
   int host=f.session(engine,reservation.getLocalPort());
   try(var server=new StartServer(engine,reservation,host)) {
    server.startAccepting();
    try(var socket=new Socket("127.0.0.1",server.getPort())){socket.setSoTimeout(3000);var out=new DataOutputStream(socket.getOutputStream());out.writeInt(MAX_FRAME+1);out.flush();assertEquals(-1,socket.getInputStream().read());}
    try(var socket=new Socket("127.0.0.1",server.getPort());var framed=new FramedConnection(socket.getInputStream(),socket.getOutputStream())) {
     socket.setSoTimeout(5000);String id=UUID.randomUUID().toString();framed.write(request("AUTH",id,null,f.auth(host).put("hostExamId",host+1)));var wrong=framed.read();assertEquals(id,wrong.requestId());assertEquals("HOST_MISMATCH",wrong.payload().path("errorCode").asText());
     framed.write(request("STATE",UUID.randomUUID().toString(),null,object().put("attemptId",1)));assertEquals("BAD_TOKEN",framed.read().payload().path("errorCode").asText());
    }
    engine.closeSession(f.admin,host);engine.disableListener(f.admin,host);
   }
  }
 }
}

package services;

import java.nio.file.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import quizz.protocol.Protocol;

/** Remembers which HostExamID was authenticated at an endpoint; no credentials are stored. */
public final class HostBinding {
 private HostBinding(){}
 private static Path file(String host,int port)throws Exception {
  Path directory=Path.of(System.getProperty("quizz.client.dataDir",Path.of(System.getProperty("user.home"),".local","share","Quizz").toString()));Files.createDirectories(directory);
  String key=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((host+":"+port).getBytes(StandardCharsets.UTF_8)));
  return directory.resolve(key+".host.json");
 }
 public static Integer load(String host,int port)throws Exception {Path p=file(host,port);if(!Files.exists(p))return null;return Protocol.JSON.readTree(Files.readAllBytes(p)).path("hostExamId").asInt();}
 public static void save(String host,int port,int id)throws Exception {
  Path p=file(host,port);Path temp=Files.createTempFile(p.getParent(),"host-",".tmp");
  try{try{Files.setPosixFilePermissions(temp,java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));}catch(UnsupportedOperationException ignored){}
   Files.write(temp,Protocol.JSON.writeValueAsBytes(Protocol.object().put("hostExamId",id)));Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);
  }finally{Files.deleteIfExists(temp);}
 }
}

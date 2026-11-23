package tools;

import java.sql.*;import java.nio.file.*;import java.security.SecureRandom;import java.util.*;
import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;
import exam.*;import quizz.protocol.Protocol;import utils.SQLUtils;

/** Explicit allowlist provisioning on COPY/TEST only, independent of mutable group/subject names. */
public final class ScopedDemoProvisioner {
 private ScopedDemoProvisioner(){}
 public static String identityHash(ObjectNode student)throws Exception {
  ArrayNode data=Protocol.JSON.createArrayNode();for(String k:List.of("UID","StudentID","GroupID","WorkspaceID","FirstName","LastName","Email","Phone"))data.add(student.path(k).asText());return DatabaseAudit.sha(data.toString());
 }
 public static void requireFake(ObjectNode row) {
  String id=row.path("StudentID").asText();if(!id.matches("DEMO[0-9]{6}"))throw new IllegalStateException("NOT_VERIFIED_DEMO");
  int n=Integer.parseInt(id.substring(4));if(n<1 || n>30 || !row.path("FirstName").asText().equals("DEMO") || !row.path("LastName").asText().equals(String.format("Sinh viên %02d",n))
    || !row.path("Email").asText().equals(id.toLowerCase(Locale.ROOT)+"@example.invalid") || !row.path("Phone").asText().equals("0000000000"))throw new IllegalStateException("NOT_VERIFIED_DEMO");
 }
 public static List<ObjectNode> validate(Connection c,JsonNode scope,boolean lock)throws Exception {
  String catalog=c.getCatalog();if(!catalog.matches("Quizz(?:Copy|Test)_[A-Za-z0-9_]+"))throw new IllegalStateException("COPY_OR_TEST_REQUIRED");
  return DemoScopeValidation.validate(c,scope,lock);
 }
 public static void run(String[] args)throws Exception {
  Map<String,String> options=new HashMap<>();boolean dry=false,apply=false;
  for(int i=0;i<args.length;i++){if(args[i].equals("--dry-run"))dry=true;else if(args[i].equals("--apply"))apply=true;else if(Set.of("--scope","--output").contains(args[i]) && i+1<args.length){if(options.put(args[i],args[++i])!=null)throw new IllegalArgumentException();}else throw new IllegalArgumentException();}
  if(dry==apply || !options.containsKey("--scope") || apply!=options.containsKey("--output"))throw new IllegalArgumentException();
  JsonNode scope=Protocol.JSON.readTree(Files.readAllBytes(Path.of(options.get("--scope"))));
  Path output=apply?PrivateFiles.outsideRepository(options.get("--output")):null;boolean created=false,commitAttempted=false;
  try(var c=SQLUtils.getDataSource().getConnection()) {
   if(dry)c.setReadOnly(true);new ExamStore(SQLUtils.getDataSource()).requireMigration();c.setAutoCommit(false);
   try {
    List<ObjectNode> students=validate(c,scope,apply);ArrayNode accounts=Protocol.JSON.createArrayNode();int added=0,reused=0;SecureRandom random=new SecureRandom();
    for(ObjectNode student:students){int uid=student.path("UID").asInt();
     var existing=ExamStore.rows(c,"SELECT PasswordHash FROM StudentCredentials WHERE UID=?"+(apply?" FOR UPDATE":""),uid);
     if(!existing.isEmpty()){if(!existing.get(0).path("PasswordHash").asText().matches("\\$2a\\$[0-9]{2}\\$[./A-Za-z0-9]{53}"))throw new IllegalStateException("EXISTING_CREDENTIAL_INVALID");reused++;continue;}
     added++;if(dry)continue;byte[] bytes=new byte[15];random.nextBytes(bytes);String password=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
     ExamStore.update(c,"INSERT INTO StudentCredentials(UID,PasswordHash,CreatedAt) VALUES(?,?,?)",uid,Passwords.hash(password),System.currentTimeMillis());
     accounts.add(Protocol.object().put("workspaceId",student.path("WorkspaceID").asInt()).put("groupId",student.path("GroupID").asInt()).put("uid",uid).put("studentId",student.path("StudentID").asText()).put("password",password));
    }
    if(apply){ObjectNode secret=Protocol.object().put("kind","QUIZZ_DEMO_ACCOUNTS_V1").put("catalog",c.getCatalog()).put("status","PREPARED").put("createdAt",System.currentTimeMillis());secret.set("accounts",accounts);
     PrivateFiles.create(output);created=true;Files.write(output,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(secret));
     commitAttempted=true;c.commit();secret.put("status","COMMITTED");Files.write(output,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(secret));
    }else c.rollback();
    System.out.println("Scoped DEMO "+(dry?"dry-run":"apply")+": verified="+students.size()+", "+(dry?"wouldAdd":"added")+"="+added+", reused="+reused+"; existing passwords unchanged.");
    if(apply)System.out.println("Private newly-issued credential file: "+output);
   }catch(Exception failure){try{c.rollback();}catch(Exception ignored){}if(created && !commitAttempted)Files.deleteIfExists(output);if(created && commitAttempted)System.err.println("Commit/file confirmation requires review; private PREPARED file retained. Do not reset existing passwords.");throw failure;}
  }
 }
}

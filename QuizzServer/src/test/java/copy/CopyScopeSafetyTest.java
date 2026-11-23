package copy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import quizz.protocol.Protocol;
import tools.*;
import exam.*;
import utils.SQLUtils;

/** Opt-in checks against verified COPY identities; never provisions an identity outside the allowlist. */
@EnabledIfEnvironmentVariable(named="QUIZZ_COPY_GUI_TEST", matches="true")
class CopyScopeSafetyTest {
 @Test void modifiedScopesAreRejectedBeforeProvisioning() throws Exception {
  Path directory=Path.of(System.getenv("QUIZZ_COPY_DIRECTORY"));
  ObjectNode scope=(ObjectNode)Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("demo-scope.json")));
  try(var c=SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);
   assertEquals(30,ScopedDemoProvisioner.validate(c,scope,false).size());
   List<ObjectNode> invalid=new ArrayList<>();
   ObjectNode wrongCatalog=scope.deepCopy();wrongCatalog.put("targetCatalog","QuizzDB");invalid.add(wrongCatalog);
   ObjectNode duplicate=scope.deepCopy();((ArrayNode)duplicate.path("students")).set(1,duplicate.path("students").get(0).deepCopy());invalid.add(duplicate);
   ObjectNode wrongGroup=scope.deepCopy();((ObjectNode)wrongGroup.path("students").get(0)).put("groupId",scope.path("groups").get(1).path("groupId").asInt());invalid.add(wrongGroup);
   ObjectNode wrongIdentity=scope.deepCopy();((ObjectNode)wrongIdentity.path("students").get(0)).put("identityHash","tampered");invalid.add(wrongIdentity);
   ObjectNode renamed=scope.deepCopy();((ObjectNode)renamed.path("groups").get(0)).put("groupName","unexpected");invalid.add(renamed);
   for(ObjectNode bad:invalid)assertThrows(IllegalStateException.class,()->ScopedDemoProvisioner.validate(c,bad,false));
  }
 }
 @Test void repeatApplyPreservesEveryHashAndIssuesNoNewPasswords() throws Exception {
  Path directory=Path.of(System.getenv("QUIZZ_COPY_DIRECTORY"));
  JsonNode scope=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("demo-scope.json")));
  JsonNode issued=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("copy-demo-accounts.json")));
  Map<Integer,String> before=new TreeMap<>();ObjectNode legacy;
  try(var c=SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);assertEquals("COMMITTED",issued.path("status").asText());
   for(ObjectNode student:ScopedDemoProvisioner.validate(c,scope,false)) {
    int uid=student.path("UID").asInt();String hash=ExamStore.one(c,"SELECT PasswordHash FROM StudentCredentials WHERE UID=?",uid).path("PasswordHash").asText();before.put(uid,hash);
    JsonNode account=null;for(JsonNode a:issued.path("accounts"))if(a.path("uid").asInt()==uid)account=a;
    assertNotNull(account);assertTrue(Passwords.verify(account.path("password").asText(),hash));
   }
   legacy=DatabaseAudit.snapshot(c);
  }
  Path output=directory.resolve("repeat-provision-"+UUID.randomUUID()+".json");
  ScopedDemoProvisioner.run(new String[]{"--scope",directory.resolve("demo-scope.json").toString(),"--apply","--output",output.toString()});
  assertEquals(0,Protocol.JSON.readTree(Files.readAllBytes(output)).path("accounts").size());
  try(var c=SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);boolean same=true;for(var e:before.entrySet())same &= e.getValue().equals(ExamStore.one(c,"SELECT PasswordHash FROM StudentCredentials WHERE UID=?",e.getKey()).path("PasswordHash").asText());
   assertTrue(same,"Existing credential hashes must be unchanged");DatabaseAudit.requireSameLegacy(legacy,DatabaseAudit.snapshot(c));
  }
 }
}

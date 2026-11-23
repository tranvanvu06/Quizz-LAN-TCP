package tools;

import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.security.*;import java.net.URI;import java.sql.*;import java.util.*;
import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;
import exam.*;import quizz.protocol.Protocol;import utils.*;

/** Explicit production deployment only. Never weakens the separate test/copy tools' guards. */
public final class DeployProductionV2 {
 private static final Set<String> TABLES=Set.of("QuizzSchemaVersion","StudentCredentials","ExamSessions","ExamAttempts","AttemptRequests","ExamConnections","ExamAudit");
 private DeployProductionV2(){}
 static void requireEndpoint(DatabaseConfig config,Connection c)throws Exception {
  URI uri=URI.create(config.url().substring(5));
  if(!"127.0.0.1".equals(uri.getHost()) || uri.getPort()!=3306 || !"/QuizzDB".equals(uri.getPath()) || !"quizz_app".equals(config.username()) || !"QuizzDB".equals(c.getCatalog()))throw new IllegalStateException("PRODUCTION_ENDPOINT_REFUSED");
  try(var s=c.createStatement();var r=s.executeQuery("SELECT @@port")){r.next();if(r.getInt(1)!=3306)throw new IllegalStateException("WRONG_MYSQL_INSTANCE");}
 }
 static Set<String> tables(Connection c)throws Exception {Set<String> names=new HashSet<>();try(var s=c.createStatement();var r=s.executeQuery("SHOW TABLES")){while(r.next())names.add(r.getString(1));}return names;}
 static void requireMaintenance(Connection c)throws Exception {
  if(tables(c).contains("ExamSessions")) {
   var rows=ExamStore.rows(c,"SELECT HostExamID FROM ExamSessions WHERE State IN ('WAITING','RUNNING')");
   if(!rows.isEmpty())throw new IllegalStateException("ACTIVE_SESSION_DEPLOYMENT_STOPPED");
  }
 }
 static ObjectNode evidence(Path dir)throws Exception {
  if(!dir.isAbsolute() || !dir.toRealPath().equals(dir.normalize()))throw new IllegalStateException("PRIVATE_EVIDENCE_DIRECTORY_REQUIRED");
  JsonNode meta=Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("deployment.json")));
  if(!meta.path("restoredVerified").asBoolean() || !meta.path("directory").asText().equals(dir.toString()))throw new IllegalStateException("RESTORE_NOT_VERIFIED");
  String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(dir.resolve("QuizzDB-before-v2.sql"))));
  if(!actual.equals(meta.path("backupSHA256").asText()))throw new IllegalStateException("BACKUP_CHECKSUM_CHANGED");
  ObjectNode source=(ObjectNode)Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("source-before.json")));
  DatabaseAudit.requireSameLegacy(source,Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("restored-before-migration.json"))));
  if(!source.path("catalog").asText().equals("QuizzDB"))throw new IllegalStateException("SOURCE_EVIDENCE_MISMATCH");
  // Canonical metadata is produced by applying the unchanged V002 to the freshly restored backup.
  JsonNode canonical=Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("restored-v002-schema.json")));
  if(!canonical.path("passed").asBoolean() || !canonical.path("catalog").asText().equals(meta.path("restoreCatalog").asText()))throw new IllegalStateException("CANONICAL_RESTORE_SCHEMA_REQUIRED");
  String sqlHash=DatabaseAudit.sha(migration());
  if(!sqlHash.equals(meta.path("migrationSHA256").asText()))throw new IllegalStateException("MIGRATION_CHANGED_SINCE_RESTORE_TEST");
  return source;
 }
 static String migration()throws Exception {try(var stream=DeployProductionV2.class.getResourceAsStream("/db/migration/V002__server_authoritative_exams.sql")){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}}
 static void requireCanonical(Connection c,Path dir)throws Exception {
  ObjectNode checked=V002SchemaCheck.check(c);JsonNode canonical=Protocol.JSON.readTree(Files.readAllBytes(dir.resolve("restored-v002-schema.json")));
  if(!checked.path("tables").equals(canonical.path("tables")))throw new IllegalStateException("SCHEMA_DIFFERS_FROM_CANONICAL_V002");
 }
 static void save(Path path,JsonNode data)throws Exception {PrivateFiles.create(PrivateFiles.outsideRepository(path.toString()));Files.write(path,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(data));}
 public static void main(String[] args) {
  try {
   if(args.length<3 || !args[1].equals("--directory") || !Set.of("--migrate","--prepare-demo-scope","--dry-run-demo","--provision-demo").contains(args[0]))throw new IllegalArgumentException("INVALID_DEPLOYMENT_ARGUMENTS");
   Path dir=Path.of(args[2]).toAbsolutePath().normalize();ObjectNode original=evidence(dir);
   try(var c=SQLUtils.getDataSource().getConnection()) {
    requireEndpoint(DatabaseConfig.load(),c);requireMaintenance(c);DatabaseAudit.requireSameLegacy(original,DatabaseAudit.snapshot(c));
    if(args[0].equals("--migrate")) {
     if(args.length!=3)throw new IllegalArgumentException();Set<String> present=tables(c);long found=TABLES.stream().filter(present::contains).count();
     if(found!=0 && found!=TABLES.size())throw new IllegalStateException("PARTIAL_V002_NO_REPAIR");
     if(found==0){c.setReadOnly(false);try(var statement=c.createStatement()){for(String part:migration().split(";"))if(!part.isBlank())statement.execute(part);}}
     requireCanonical(c,dir);ObjectNode after=DatabaseAudit.snapshot(c);DatabaseAudit.requireSameLegacy(original,after);
     save(dir.resolve("production-after-migration-"+System.currentTimeMillis()+".json"),after);
     System.out.println("QuizzDB: V002 canonical schema verified; all original rows/schema unchanged; "+(found==0?"migration applied":"already applied; SQL not rerun"));return;
    }
    requireCanonical(c,dir);
    Path scopeFile=dir.resolve("production-demo-scope.json");
    if(args[0].equals("--prepare-demo-scope")){if(args.length!=3)throw new IllegalArgumentException();ObjectNode scope=DemoScopeValidation.build(c);if(scope.path("students").size()!=30)throw new IllegalStateException("EXACT_30_DEMO_REQUIRED");save(scopeFile,scope);System.out.println("Production DEMO scope verified: 30 identities, 3 groups; private file="+scopeFile);return;}
    JsonNode scope=Protocol.JSON.readTree(Files.readAllBytes(scopeFile));
    if(!scope.path("targetCatalog").asText().equals("QuizzDB") || scope.path("students").size()!=30 || scope.path("groups").size()!=3)throw new IllegalStateException("EXPLICIT_PRODUCTION_SCOPE_REQUIRED");
    boolean apply=args[0].equals("--provision-demo");Path output=null;
    if(apply){if(args.length!=5 || !args[3].equals("--output"))throw new IllegalArgumentException();output=PrivateFiles.outsideRepository(args[4]);}
    else if(args.length!=3)throw new IllegalArgumentException();
    c.setReadOnly(!apply);c.setAutoCommit(false);boolean created=false,commitAttempted=false;
    try {
     var students=DemoScopeValidation.validate(c,scope,apply);ArrayNode issued=Protocol.JSON.createArrayNode();int added=0,reused=0;SecureRandom random=new SecureRandom();
     for(var student:students) {
      int uid=student.path("UID").asInt();var old=ExamStore.rows(c,"SELECT PasswordHash FROM StudentCredentials WHERE UID=?"+(apply?" FOR UPDATE":""),uid);
      if(!old.isEmpty()){if(!old.get(0).path("PasswordHash").asText().matches("\\$2a\\$[0-9]{2}\\$[./A-Za-z0-9]{53}"))throw new IllegalStateException("EXISTING_CREDENTIAL_INVALID_NO_RESET");reused++;continue;}
      added++;if(!apply)continue;byte[] bytes=new byte[15];random.nextBytes(bytes);String password=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
      ExamStore.update(c,"INSERT INTO StudentCredentials(UID,PasswordHash,CreatedAt) VALUES(?,?,?)",uid,Passwords.hash(password),System.currentTimeMillis());
      issued.add(Protocol.object().put("workspaceId",student.path("WorkspaceID").asInt()).put("groupId",student.path("GroupID").asInt()).put("uid",uid).put("studentId",student.path("StudentID").asText()).put("password",password));
     }
     if(apply){ObjectNode file=Protocol.object().put("kind","QUIZZ_PRODUCTION_DEMO_ACCOUNTS_V1").put("catalog","QuizzDB").put("status","PREPARED").put("createdAt",System.currentTimeMillis());file.set("accounts",issued);PrivateFiles.create(output);created=true;Files.write(output,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(file));commitAttempted=true;c.commit();file.put("status","COMMITTED");Files.write(output,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(file));}
     else c.rollback();
     System.out.println("QuizzDB DEMO "+(apply?"apply":"dry-run")+": verified=30, "+(apply?"added":"wouldAdd")+"="+added+", reused="+reused+"; existing hashes unchanged.");if(apply)System.out.println("Private account file="+output);
    }catch(Exception failure){try{c.rollback();}catch(Exception ignored){}if(created && !commitAttempted)Files.deleteIfExists(output);if(created && commitAttempted)System.err.println("Private PREPARED file retained: inspect commit/file status before any retry; never reset passwords automatically.");throw failure;}
   }
  }catch(Exception failure){System.err.println("Production deployment STOPPED: "+(failure instanceof IllegalStateException?failure.getMessage():failure.getClass().getSimpleName())+". No automatic DROP, reset, grant or restore. Inspect private evidence.");System.exit(1);}
 }
}

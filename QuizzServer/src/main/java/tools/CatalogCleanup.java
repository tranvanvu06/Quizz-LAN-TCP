package tools;
import java.nio.file.*;import java.sql.*;import java.net.URI;import java.security.*;import java.util.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.Protocol;import exam.ExamStore;import data.*;

/** Explicit user-approved six-object maintenance plan. No seed/migration, credentials or cascading changes. */
public final class CatalogCleanup {
 public record Target(boolean group,int id,int workspace,String name,boolean archive){}
 public static final List<Target> TARGETS=List.of(new Target(true,1,1,"Nhom 1 - DSTT",true),new Target(true,4,1,"Nhom 7 - XSTK",true),new Target(false,4,1,"anh van",true),new Target(false,1,1,"Văn",false),new Target(false,2,2,"Sử",false),new Target(false,3,3,"Địa Lí",false));
 private CatalogCleanup(){}
 private static void guard(Connection c)throws Exception {URI uri=URI.create(utils.DatabaseConfig.load().url().substring(5));if(!uri.getHost().equals("127.0.0.1") || uri.getPort()!=3306 || !uri.getPath().equals("/QuizzDB") || !c.getCatalog().equals("QuizzDB"))throw new IllegalStateException("QUIZZDB3306_REQUIRED");try(var statement=c.createStatement();var r=statement.executeQuery("SELECT @@port")){r.next();if(r.getInt(1)!=3306)throw new IllegalStateException("WRONG_INSTANCE");}}
 private static String table(Target t){return t.group?"SGroups":"Subjects";}private static String key(Target t){return t.group?"GroupID":"SubjectID";}private static String name(Target t){return t.group?"GroupName":"SubjectName";}
 private static ObjectNode identity(Connection c,Target t,boolean lock)throws Exception {var rows=ExamStore.rows(c,"SELECT "+key(t)+",WorkspaceID,"+name(t)+",Archived FROM "+table(t)+" WHERE "+key(t)+"=?"+(lock?" FOR UPDATE":""),t.id);return rows.isEmpty()?null:rows.get(0);}
 private static boolean matches(ObjectNode row,Target t){return row!=null && row.path("WorkspaceID").asInt()==t.workspace && row.path(name(t)).asText().equals(t.name);}
 private static ObjectNode report(Connection c,Target t,CatalogReferences refs)throws Exception {
  ObjectNode out=Protocol.object().put("table",table(t)).put("id",t.id).put("workspaceId",t.workspace).put("expectedName",t.name).put("requestedAction",t.archive?"ARCHIVE":"DELETE_IF_EMPTY");ObjectNode row=identity(c,t,false);out.set("before",row);out.put("identityMatches",matches(row,t));var dep=t.group?refs.group(t.id):refs.subject(t.id);out.set("dependencies",Protocol.JSON.valueToTree(dep.counts()));out.set("activeHosts",Protocol.JSON.valueToTree(dep.activeHosts()));out.set("unknownJson",Protocol.JSON.valueToTree(dep.unknownJson()));return out;
 }
 public static void main(String[] args) {
  try {
   if(args.length!=2 || !Set.of("--inspect","--apply").contains(args[0]))throw new IllegalArgumentException();Path directory=Path.of(args[1]).toRealPath();boolean apply=args[0].equals("--apply");
   if(apply){JsonNode previous=Protocol.JSON.readTree(Files.readAllBytes(directory.resolve("inspection.json")));String sha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(directory.resolve("QuizzDB-before-catalog-cleanup.sql"))));if(!sha.equals(previous.path("backupSHA256").asText()))throw new IllegalStateException("BACKUP_CHECKSUM_CHANGED");}
   try(var c=utils.SQLUtils.getDataSource().getConnection()){
    guard(c);c.setReadOnly(!apply);c.setAutoCommit(false);c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
    try {
     ObjectNode before=CatalogWitness.capture(c),result=Protocol.object().put("catalog",c.getCatalog()).put("transactionStatus",apply?"PREPARED":"READ_ONLY");ArrayNode rows=result.putArray("targets");Map<String,String> expected=new LinkedHashMap<>();
     for(Target t:TARGETS) {
      Savepoint point=apply?c.setSavepoint():null;var refs=new CatalogReferences(c,apply);ObjectNode entry=report(c,t,refs);rows.add(entry);
      if(!apply)continue;
      ObjectNode row=identity(c,t,true);entry.set("before",row);String archivedHash=t.archive && row!=null?CatalogWitness.archiveHash(c,table(t),key(t),t.id):null;String outcome;
      if(row==null)outcome="NOT_FOUND";
      else if(!matches(row,t))outcome="IDENTITY_MISMATCH";
      else if(t.archive && row.path("Archived").asBoolean())outcome="ALREADY_ARCHIVED";
      else if(!entry.path("activeHosts").isEmpty())outcome="ACTIVE_SESSION";
      else if(t.archive){CatalogArchive.Outcome archived=t.group?new GroupDAO().archiveExpected(c,t.id,t.workspace,t.name):new SubjectDAO().archiveExpected(c,t.id,t.workspace,t.name);outcome=archived.name();if(archived==CatalogArchive.Outcome.ARCHIVED)expected.put(table(t)+"/"+CatalogWitness.key(t.id),archivedHash);}
      else{try{var deleted=new SubjectDAO().permanentlyDeleteEmptyExpected(c,t.id,t.workspace,t.name);outcome=deleted.name();if(deleted==SubjectDAO.DeleteOutcome.DELETED)expected.put(table(t)+"/"+CatalogWitness.key(t.id),null);}catch(SQLException failure){c.rollback(point);outcome="DELETE_REFUSED_SQLSTATE_"+failure.getSQLState();}}
      entry.put("outcome",outcome);entry.set("after",identity(c,t,true));
     }
     if(!apply){result.put("backupSHA256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(directory.resolve("QuizzDB-before-catalog-cleanup.sql")))));CatalogWitness.save(directory.resolve("before.json"),before);CatalogWitness.save(directory.resolve("inspection.json"),result);c.rollback();}
     else {
      ObjectNode after=CatalogWitness.capture(c);CatalogWitness.requireOnlyExpected(before,after,expected);result.put("onlyExpectedRowsChanged",true);result.set("changedRows",Protocol.JSON.valueToTree(expected));CatalogWitness.save(directory.resolve("apply-result.json"),result);CatalogWitness.save(directory.resolve("after.json"),after);c.commit();result.put("transactionStatus","COMMITTED");Files.write(directory.resolve("apply-result.json"),Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
     }
     for(JsonNode e:rows)System.out.println(e.path("table").asText()+" #"+e.path("id").asInt()+" workspace="+e.path("workspaceId").asInt()+" "+(apply?e.path("outcome").asText():"dependencies="+e.path("dependencies")+" active="+e.path("activeHosts")+" unknown="+e.path("unknownJson")));
    }catch(Exception failure){c.rollback();throw failure;}
   }
  }catch(Exception failure){System.err.println("Catalog maintenance STOPPED: "+failure.getClass().getSimpleName()+(failure instanceof SQLException sql?" SQLState="+sql.getSQLState()+" code="+sql.getErrorCode():"")+". Inspect private evidence; no automatic DROP/reset/restore.");System.exit(1);}
 }
}

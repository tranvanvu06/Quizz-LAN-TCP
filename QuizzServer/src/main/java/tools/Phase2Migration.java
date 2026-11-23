package tools;

import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import exam.ExamStore;
import utils.SQLUtils;

/** Explicit migration runner is deliberately restricted to disposable test/copy catalogs. */
public final class Phase2Migration {
 private static final Set<String> TABLES=Set.of("QuizzSchemaVersion","StudentCredentials","ExamSessions","ExamAttempts","AttemptRequests","ExamConnections","ExamAudit");
 public static void applyToTest(Connection c)throws Exception {
  if(!c.getCatalog().matches("Quizz(?:Test|Copy)_[A-Za-z0-9_]+"))throw new IllegalStateException("Migration runner refuses QuizzDB. Review/apply SQL manually only after explicit production approval.");
  Set<String> present=new HashSet<>();try(var p=c.prepareStatement("SHOW TABLES");var r=p.executeQuery()){while(r.next())present.add(r.getString(1));}
  if(present.containsAll(TABLES)){try(var p=c.prepareStatement("SELECT Version FROM QuizzSchemaVersion WHERE Version=2");var r=p.executeQuery()){if(r.next())return;}throw new IllegalStateException("Incomplete schema version; review manually.");}
  if(TABLES.stream().anyMatch(present::contains))throw new IllegalStateException("Partial migration detected; no automatic DROP/repair. Review failed DDL and restore/reconcile on the copy.");
  String sql;try(var stream=Phase2Migration.class.getResourceAsStream("/db/migration/V002__server_authoritative_exams.sql")){sql=new String(stream.readAllBytes(),StandardCharsets.UTF_8);}
  try(var statement=c.createStatement()){for(String part:sql.split(";"))if(!part.isBlank())statement.execute(part);}
 }
 public static void main(String[] args) {
  try(var c=SQLUtils.getDataSource().getConnection()) {
   if(args.length!=1 || !Set.of("--check","--apply-test").contains(args[0]))throw new IllegalArgumentException("Use --check or --apply-test");
   if(args[0].equals("--apply-test"))applyToTest(c);
   new ExamStore(SQLUtils.getDataSource()).requireMigration();System.out.println("Schema V002 ready; no legacy row was converted.");
  }catch(Exception failure){System.err.println("Migration check failed; inspect/review V002. No production migration was applied.");System.exit(1);}
 }
}

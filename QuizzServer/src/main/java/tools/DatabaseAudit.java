package tools;

import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import quizz.protocol.Protocol;
import utils.SQLUtils;

/** Read-only inventory and private SHA-256 row manifests; never exports row contents to logs. */
public final class DatabaseAudit {
 public static final Map<String,String> LEGACY;
 static {var keys=new LinkedHashMap<String,String>();keys.put("Workspaces","WorkspaceID");keys.put("SGroups","GroupID");keys.put("Students","UID");keys.put("Subjects","SubjectID");keys.put("Questions","QuestionID");keys.put("Exams","ExamID");keys.put("HostExams","HostExamID");keys.put("Submissions","SubmissionsID");LEGACY=Collections.unmodifiableMap(keys);}
 private DatabaseAudit(){}
 public static String sha(String text)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
 private static ArrayNode query(Connection c,String sql,Object...values)throws Exception {
  ArrayNode rows=Protocol.JSON.createArrayNode();try(var p=c.prepareStatement(sql)){for(int i=0;i<values.length;i++)p.setObject(i+1,values[i]);try(var r=p.executeQuery()){var m=r.getMetaData();while(r.next()){var row=Protocol.object();for(int i=1;i<=m.getColumnCount();i++){String v=r.getString(i);if(v==null)row.putNull(m.getColumnLabel(i));else row.put(m.getColumnLabel(i),v);}rows.add(row);}}}return rows;
 }
 public static ObjectNode tableSchema(Connection c,String table)throws Exception {
  ObjectNode s=Protocol.object();String catalog=c.getCatalog();
  s.set("columns",query(c,"SELECT COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COLUMN_DEFAULT,EXTRA,CHARACTER_SET_NAME,COLLATION_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? ORDER BY ORDINAL_POSITION",catalog,table));
  s.set("indexes",query(c,"SELECT INDEX_NAME,NON_UNIQUE,SEQ_IN_INDEX,COLUMN_NAME,SUB_PART FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=? AND TABLE_NAME=? ORDER BY INDEX_NAME,SEQ_IN_INDEX",catalog,table));
  s.set("foreignKeys",query(c,"SELECT k.CONSTRAINT_NAME,k.COLUMN_NAME,k.REFERENCED_TABLE_NAME,k.REFERENCED_COLUMN_NAME,r.UPDATE_RULE,r.DELETE_RULE FROM information_schema.KEY_COLUMN_USAGE k JOIN information_schema.REFERENTIAL_CONSTRAINTS r ON r.CONSTRAINT_SCHEMA=k.CONSTRAINT_SCHEMA AND r.CONSTRAINT_NAME=k.CONSTRAINT_NAME WHERE k.TABLE_SCHEMA=? AND k.TABLE_NAME=? ORDER BY k.CONSTRAINT_NAME,k.ORDINAL_POSITION",catalog,table));
  s.set("table",query(c,"SELECT ENGINE,TABLE_COLLATION FROM information_schema.TABLES WHERE TABLE_SCHEMA=? AND TABLE_NAME=?",catalog,table));return s;
 }
 public static ObjectNode snapshot(Connection c)throws Exception {
  c.setReadOnly(true);c.setAutoCommit(false);c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
  ObjectNode result=Protocol.object().put("catalog",c.getCatalog()).put("capturedAt",System.currentTimeMillis());ObjectNode tables=result.putObject("tables");ArrayNode relationships=result.putArray("relationships");
  try {
   for(var key:LEGACY.entrySet()) {
    String table=key.getKey();ObjectNode record=tables.putObject(table);record.set("schema",tableSchema(c,table));
    ObjectNode hashes=record.putObject("rowHashes");
    try(var p=c.prepareStatement("SELECT * FROM `"+table+"` ORDER BY `"+key.getValue()+"`");var rows=p.executeQuery()) {
     int count=rows.getMetaData().getColumnCount();while(rows.next()){ArrayNode cells=Protocol.JSON.createArrayNode();for(int i=1;i<=count;i++){String value=rows.getString(i);if(value==null)cells.addNull();else cells.add(value);}hashes.put(rows.getString(key.getValue()),sha(cells.toString()));}
    }
    record.put("count",hashes.size()).put("dataHash",sha(hashes.toString()));
    for(JsonNode fk:record.path("schema").path("foreignKeys")) {
     String column=fk.path("COLUMN_NAME").asText(),parent=fk.path("REFERENCED_TABLE_NAME").asText(),pk=fk.path("REFERENCED_COLUMN_NAME").asText();
     if(!column.matches("[A-Za-z0-9_]+") || !LEGACY.containsKey(parent) || !pk.matches("[A-Za-z0-9_]+"))throw new IllegalStateException("Unexpected relationship");
     String sql="SELECT COUNT(*) FROM `"+table+"` a LEFT JOIN `"+parent+"` b ON a.`"+column+"`=b.`"+pk+"` WHERE a.`"+column+"` IS NOT NULL AND b.`"+pk+"` IS NULL";
     try(var p=c.prepareStatement(sql);var r=p.executeQuery()){r.next();relationships.add(Protocol.object().put("table",table).put("column",column).put("parent",parent).put("orphans",r.getLong(1)));}
    }
   }
   result.set("existingTables",query(c,"SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=? ORDER BY TABLE_NAME",c.getCatalog()));
   result.set("server",query(c,"SELECT VERSION() AS version,@@lower_case_table_names AS lowerCaseTableNames,@@sql_mode AS sqlMode"));
   c.commit();return result;
  }finally{c.rollback();c.setAutoCommit(true);}
 }
 /** Compares the eight original tables only, intentionally ignoring the database name and capture time. */
 public static void requireSameLegacy(JsonNode expected,JsonNode actual) {
  for(String table:LEGACY.keySet())if(!expected.path("tables").path(table).equals(actual.path("tables").path(table)))throw new IllegalStateException("Legacy schema/data differs in "+table);
 }
 /** After rehearsal appends new DEMO sessions, every original PK must still retain the original row hash. */
 public static void requireOriginalRows(JsonNode expected,JsonNode actual) {
  for(String table:LEGACY.keySet()){
   if(!expected.path("tables").path(table).path("schema").equals(actual.path("tables").path(table).path("schema")))throw new IllegalStateException("Legacy schema changed in "+table);
   var before=expected.path("tables").path(table).path("rowHashes");var after=actual.path("tables").path(table).path("rowHashes");
   before.fields().forEachRemaining(row->{if(!row.getValue().equals(after.path(row.getKey())))throw new IllegalStateException("Original row changed in "+table);});
  }
 }
 public static void main(String[] args) {
  try {
   if(args.length!=2 || !args[0].equals("--snapshot"))throw new IllegalArgumentException();Path file=PrivateFiles.outsideRepository(args[1]);
   try(var c=SQLUtils.getDataSource().getConnection()){ObjectNode result=snapshot(c);PrivateFiles.create(file);Files.write(file,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(result));
    System.out.println("Read-only legacy snapshot: catalog="+c.getCatalog()+"; private manifest="+file);for(String table:LEGACY.keySet())System.out.println(table+"="+result.path("tables").path(table).path("count").asInt());}
  }catch(Exception failure){System.err.println("Database audit failed: "+failure.getClass().getSimpleName()+". No row data or credentials are printed.");System.exit(1);}
 }
}

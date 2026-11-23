package tools;
import java.sql.*;import java.nio.file.*;import java.util.*;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import quizz.protocol.Protocol;import exam.ExamStore;
/** Private schema + per-PK hashes of every table; never exports personal column values. Caller owns transaction. */
public final class CatalogWitness {
 private CatalogWitness(){}
 public static ObjectNode capture(Connection c)throws Exception {
  ObjectNode result=Protocol.object().put("catalog",c.getCatalog()).put("capturedAt",System.currentTimeMillis());ObjectNode tables=result.putObject("tables");
  for(var table:ExamStore.rows(c,"SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() ORDER BY TABLE_NAME")){
   String name=table.path("TABLE_NAME").asText();ObjectNode schema=DatabaseAudit.tableSchema(c,name);List<String> pk=new ArrayList<>();for(JsonNode index:schema.path("indexes"))if(index.path("INDEX_NAME").asText().equals("PRIMARY"))pk.add(index.path("COLUMN_NAME").asText());
   if(pk.isEmpty())throw new IllegalStateException("TABLE_WITHOUT_PRIMARY_KEY");ObjectNode target=tables.putObject(name);target.set("schema",schema);ObjectNode hashes=target.putObject("rowHashes");
   try(var s=c.prepareStatement("SELECT * FROM "+q(name)+" ORDER BY "+String.join(",",pk.stream().map(CatalogWitness::q).toList()));var rows=s.executeQuery()){
    while(rows.next()){ArrayNode key=Protocol.JSON.createArrayNode(),cells=cells(rows);for(String col:pk)key.add(rows.getString(col));hashes.put(key.toString(),DatabaseAudit.sha(cells.toString()));}
   }target.put("count",hashes.size());
  }return result;
 }
 public static ArrayNode cells(ResultSet row)throws SQLException{ArrayNode cells=Protocol.JSON.createArrayNode();for(int i=1;i<=row.getMetaData().getColumnCount();i++){String value=row.getString(i);if(value==null)cells.addNull();else cells.add(value);}return cells;}
 public static String archiveHash(Connection c,String table,String idColumn,int id)throws Exception{try(var s=c.prepareStatement("SELECT * FROM "+q(table)+" WHERE "+q(idColumn)+"=?")){s.setInt(1,id);try(var row=s.executeQuery()){if(!row.next())throw new IllegalStateException("MISSING_TARGET");ArrayNode cells=cells(row);for(int i=1;i<=row.getMetaData().getColumnCount();i++)if(row.getMetaData().getColumnName(i).equals("Archived"))cells.set(i-1,Protocol.JSON.getNodeFactory().textNode("1"));return DatabaseAudit.sha(cells.toString());}}}
 public static String key(int id){return Protocol.JSON.createArrayNode().add(Integer.toString(id)).toString();}
 private static String q(String name){return "`"+name.replace("`","``")+"`";}
 public static void requireOnlyExpected(JsonNode before,JsonNode after,Map<String,String> expected) {
  Set<String> beforeTables=new HashSet<>(),afterTables=new HashSet<>();before.path("tables").fieldNames().forEachRemaining(beforeTables::add);after.path("tables").fieldNames().forEachRemaining(afterTables::add);if(!beforeTables.equals(afterTables))throw new IllegalStateException("TABLE_SET_CHANGED");
  for(var entries=before.path("tables").fields();entries.hasNext();){var entry=entries.next();
   String table=entry.getKey();JsonNode a=entry.getValue(),b=after.path("tables").path(table);if(!a.path("schema").equals(b.path("schema")))throw new IllegalStateException("SCHEMA_CHANGED");
   Set<String> keys=new HashSet<>();a.path("rowHashes").fieldNames().forEachRemaining(keys::add);b.path("rowHashes").fieldNames().forEachRemaining(keys::add);
   for(String pk:keys){String tag=table+"/"+pk;JsonNode old=a.path("rowHashes").path(pk),now=b.path("rowHashes").path(pk);if(expected.containsKey(tag)){String want=expected.get(tag);if(want==null?!now.isMissingNode():!now.asText().equals(want))throw new IllegalStateException("TARGET_RESULT_MISMATCH");}else if(!old.equals(now))throw new IllegalStateException("OUT_OF_SCOPE_ROW_CHANGED:"+table);}
  }
 }
 public static void save(Path path,JsonNode value)throws Exception {PrivateFiles.create(PrivateFiles.outsideRepository(path.toString()));Files.write(path,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(value));}
 public static void main(String[] args)throws Exception{try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setReadOnly(true);c.setAutoCommit(false);save(Path.of(args[0]),capture(c));c.commit();System.out.println("All-table private witness saved; no row content printed.");}}
}

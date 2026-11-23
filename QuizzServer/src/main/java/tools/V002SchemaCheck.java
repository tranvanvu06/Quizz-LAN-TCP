package tools;

import java.sql.*;import java.nio.file.*;import java.util.*;
import exam.ExamStore;import quizz.protocol.Protocol;import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.databind.node.*;import utils.SQLUtils;

/** Checks every V002 column/type/nullability, required PK/UNIQUE/FK and marker, without DDL/DML. */
public final class V002SchemaCheck {
 private static final Map<String,String> COLUMNS=Map.of(
  "QuizzSchemaVersion","Version:int:N AppliedAt:timestamp:N",
  "StudentCredentials","UID:int:N PasswordHash:char(60):N CreatedAt:bigint:N",
  "ExamSessions","HostExamID:int:N WorkspaceID:int:N Port:int:N DurationSeconds:int:N State:varchar(16):N StartedAt:bigint:Y DeadlineAt:bigint:Y ListenerEnabled:tinyint(1):N Snapshot:json:N",
  "ExamAttempts","AttemptID:bigint:N HostExamID:int:N UID:int:N State:varchar(16):N Answers:json:N Revision:bigint:N JoinedAt:bigint:N ActiveConnectionID:char(36):Y SuspensionReason:varchar(500):Y Score:decimal(4,2):Y FinalReason:varchar(32):Y FinalizedAt:bigint:Y SubmissionID:int:Y",
  "AttemptRequests","AttemptID:bigint:N RequestID:char(36):N PayloadHash:char(64):N AcceptedRevision:bigint:N AcceptedAt:bigint:N",
  "ExamConnections","ConnectionID:char(36):N ConnectionSeq:bigint:N AttemptID:bigint:N SourceIP:varchar(45):N ConnectedAt:bigint:N LastSeen:bigint:N DisconnectedAt:bigint:Y DisconnectReason:varchar(32):Y",
  "ExamAudit","AuditID:bigint:N HostExamID:int:N AttemptID:bigint:Y UID:int:Y ConnectionID:char(36):Y Actor:varchar(160):N EventType:varchar(32):N EventKey:char(36):Y ClientAt:bigint:Y ReceivedAt:bigint:N Detail:varchar(1000):N");
 private static final Map<String,String> PRIMARY=Map.of("QuizzSchemaVersion","Version","StudentCredentials","UID","ExamSessions","HostExamID","ExamAttempts","AttemptID","AttemptRequests","AttemptID,RequestID","ExamConnections","ConnectionID","ExamAudit","AuditID");
 private static final Map<String,Set<String>> FOREIGN=Map.of(
  "QuizzSchemaVersion",Set.of(),"StudentCredentials",Set.of("UID:Students:UID"),"ExamSessions",Set.of("HostExamID:HostExams:HostExamID","WorkspaceID:Workspaces:WorkspaceID"),
  "ExamAttempts",Set.of("HostExamID:ExamSessions:HostExamID","UID:Students:UID","SubmissionID:Submissions:SubmissionsID"),"AttemptRequests",Set.of("AttemptID:ExamAttempts:AttemptID"),
  "ExamConnections",Set.of("AttemptID:ExamAttempts:AttemptID"),"ExamAudit",Set.of("HostExamID:ExamSessions:HostExamID","AttemptID:ExamAttempts:AttemptID"));
 public static ObjectNode check(Connection c)throws Exception {
  c.setReadOnly(true);ObjectNode report=Protocol.object().put("catalog",c.getCatalog());ObjectNode tables=report.putObject("tables");int count=0,fks=0;
  for(String name:new TreeSet<>(COLUMNS.keySet())) {
   ObjectNode schema=DatabaseAudit.tableSchema(c,name);tables.set(name,schema);Map<String,JsonNode> columns=new HashMap<>();for(JsonNode col:schema.path("columns"))columns.put(col.path("COLUMN_NAME").asText(),col);
   String[] specs=COLUMNS.get(name).split(" ");if(columns.size()!=specs.length)throw new IllegalStateException("COLUMN_COUNT:"+name);
   for(String spec:specs){String[] parts=spec.split(":");JsonNode col=columns.get(parts[0]);if(col==null || !col.path("COLUMN_TYPE").asText().equalsIgnoreCase(parts[1]) || !col.path("IS_NULLABLE").asText().equals(parts[2].equals("Y")?"YES":"NO"))throw new IllegalStateException("COLUMN_TYPE_OR_NULLABILITY:"+name+"."+parts[0]);
    boolean auto=Set.of("ExamAttempts.AttemptID","ExamConnections.ConnectionSeq","ExamAudit.AuditID").contains(name+"."+parts[0]);if(col.path("EXTRA").asText().toLowerCase(Locale.ROOT).contains("auto_increment")!=auto)throw new IllegalStateException("AUTO_INCREMENT:"+name);count++;
   }
   Map<String,List<String>> unique=new HashMap<>();for(JsonNode index:schema.path("indexes"))if(index.path("NON_UNIQUE").asText().equals("0"))unique.computeIfAbsent(index.path("INDEX_NAME").asText(),k->new ArrayList<>()).add(index.path("COLUMN_NAME").asText());
   if(!String.join(",",unique.getOrDefault("PRIMARY",List.of())).equals(PRIMARY.get(name)))throw new IllegalStateException("PRIMARY_KEY:"+name);
   Set<String> signatures=new HashSet<>();unique.values().forEach(cols->signatures.add(String.join(",",cols)));
   if(name.equals("ExamAttempts") && !signatures.containsAll(Set.of("HostExamID,UID","SubmissionID")))throw new IllegalStateException("ATTEMPT_UNIQUE");
   if(name.equals("ExamConnections") && !signatures.contains("ConnectionSeq"))throw new IllegalStateException("CONNECTION_SEQUENCE_UNIQUE");
   if(name.equals("ExamAudit") && !signatures.contains("AttemptID,EventKey"))throw new IllegalStateException("EVENT_UNIQUE");
   Set<String> refs=new HashSet<>();for(JsonNode fk:schema.path("foreignKeys")){refs.add(fk.path("COLUMN_NAME").asText()+":"+fk.path("REFERENCED_TABLE_NAME").asText()+":"+fk.path("REFERENCED_COLUMN_NAME").asText());
    if(!Set.of("RESTRICT","NO ACTION").contains(fk.path("DELETE_RULE").asText()) || !Set.of("RESTRICT","NO ACTION").contains(fk.path("UPDATE_RULE").asText()))throw new IllegalStateException("UNEXPECTED_CASCADE:"+name);fks++;
   }
   if(!refs.equals(FOREIGN.get(name)))throw new IllegalStateException("FOREIGN_KEYS:"+name);
   if(!schema.path("table").get(0).path("ENGINE").asText().equals("InnoDB"))throw new IllegalStateException("ENGINE:"+name);
   if(name.equals("StudentCredentials") && (!columns.get("PasswordHash").path("CHARACTER_SET_NAME").asText().equals("ascii") || !columns.get("PasswordHash").path("COLLATION_NAME").asText().equals("ascii_bin")))throw new IllegalStateException("PASSWORD_HASH_CHARSET");
  }
  var marker=ExamStore.rows(c,"SELECT Version FROM QuizzSchemaVersion");if(marker.size()!=1 || marker.get(0).path("Version").asInt()!=2)throw new IllegalStateException("VERSION_MARKER");
  return report.put("passed",true).put("checkedTables",7).put("checkedColumns",count).put("checkedForeignKeys",fks);
 }
 public static void main(String[] args){try{
  if(args.length!=2 || !args[0].equals("--output"))throw new IllegalArgumentException();Path output=PrivateFiles.outsideRepository(args[1]);try(var c=SQLUtils.getDataSource().getConnection()){ObjectNode report=check(c);PrivateFiles.create(output);Files.write(output,Protocol.JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(report));System.out.println("V002 metadata verified: tables=7 columns="+report.path("checkedColumns").asInt()+" foreignKeys="+report.path("checkedForeignKeys").asInt()+" PK/UNIQUE/marker=PASS; private report="+output);}
 }catch(Exception failure){System.err.println("V002 schema validation failed: "+failure.getClass().getSimpleName()+"; no row data is printed.");System.exit(1);}}
}

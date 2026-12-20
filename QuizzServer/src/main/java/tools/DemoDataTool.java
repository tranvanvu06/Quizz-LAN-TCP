package tools;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import utils.DatabaseConfig;
import utils.SQLUtils;

/** Scoped, transactional DEMO seed. Never changes schema, existing rows, PINs or submissions. */
public final class DemoDataTool {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,String> KEYS = Map.of("Workspaces","WorkspaceID","SGroups","GroupID",
            "Students","UID","Subjects","SubjectID","Questions","QuestionID","Exams","ExamID",
            "HostExams","HostExamID","Submissions","SubmissionsID");
    private final Connection connection;
    private final boolean apply;
    private final Map<String,Integer> added = new TreeMap<>(), reused = new TreeMap<>();
    private DemoDataTool(Connection connection, boolean apply) { this.connection=connection; this.apply=apply; }

    /** Reuses the reviewed DEMO content only for a dedicated local test catalog; no production shortcut. */
    public static void seedForTest(Connection c)throws Exception {
        if(!c.getCatalog().matches("QuizzTest_[A-Za-z0-9_]+"))throw new IllegalStateException("Test DEMO seeding requires QuizzTest_*.");
        var original=fingerprint(c);new DemoDataTool(c,true).seed();verifyOriginal(c,original);
    }

    public static void main(String[] args) {
        try {
            if (args.length!=1 || !Set.of("--apply","--verify","--inspect").contains(args[0]))
                throw new IllegalArgumentException("Use --inspect, --apply or --verify");
            DatabaseConfig config=DatabaseConfig.load();
            URI endpoint=URI.create(config.url().substring("jdbc:".length()));
            if (!"127.0.0.1".equals(endpoint.getHost()) || endpoint.getPort()!=3306 || !"/QuizzDB".equals(endpoint.getPath()))
                throw new IllegalStateException("This seed is restricted to QuizzDB at 127.0.0.1:3306.");
            try(Connection c=SQLUtils.getDataSource().getConnection()) {
                if (!"QuizzDB".equals(c.getCatalog())) throw new IllegalStateException("Unexpected database");
                if (args[0].equals("--inspect")) { c.setReadOnly(true); inspect(c); return; }
                Path backup=null;
                if (args[0].equals("--apply")) backup=backup(config);
                else c.setReadOnly(true);
                DemoDataTool tool=new DemoDataTool(c,args[0].equals("--apply"));
                Map<String,Map<String,String>> original=fingerprint(c);
                c.setAutoCommit(false);
                boolean locked=false;
                try {
                    try(var p=c.prepareStatement("SELECT GET_LOCK('QuizzDB.DEMO.seed.v1',10)");var r=p.executeQuery()) {
                        if (!r.next() || r.getInt(1)!=1) throw new IllegalStateException("Another DEMO seed is running.");
                        locked=true;
                    }
                    tool.seed();
                    verifyOriginal(c,original);
                    c.commit();
                    if (backup!=null) Files.writeString(backup.resolveSibling(backup.getFileName()+".old-row-hashes.json"),JSON.toJson(original),StandardOpenOption.CREATE_NEW);
                    System.out.println("DEMO workspace: DHSG; added="+tool.added+"; reused="+tool.reused+"; existingRowsUnchanged=true");
                    if (backup!=null) System.out.println("BACKUP="+backup);
                } catch(Exception failure) { c.rollback(); throw failure; }
                finally {
                    if (locked) try(var p=c.prepareStatement("SELECT RELEASE_LOCK('QuizzDB.DEMO.seed.v1')")){p.executeQuery().close();}
                }
            }
        } catch(Exception e) {
            // Never dump SQL rows, connection strings with credentials, or exception messages from JDBC.
            if (e instanceof SQLException sql) System.err.println("DEMO failed: SQLState="+sql.getSQLState()+", code="+sql.getErrorCode());
            else System.err.println("DEMO failed: "+(e instanceof IllegalStateException || e instanceof IllegalArgumentException ? e.getMessage() : e.getClass().getSimpleName()));
            System.exit(1);
        }
    }

    private void seed() throws Exception {
        JsonObject data;
        try(var stream=DemoDataTool.class.getResourceAsStream("/demo/quiz-data.json");var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
            data=JsonParser.parseReader(reader).getAsJsonObject();
        }
        List<Map<String,Object>> workspaces=rows("SELECT WorkspaceID,Name,Archived FROM Workspaces WHERE Name=?",data.get("workspace").getAsString());
        if (workspaces.size()!=1 || !"DHSG".equals(workspaces.get(0).get("Name")) || truth(workspaces.get(0).get("Archived")))
            throw new IllegalStateException("Expected one active DHSG workspace; no data changed.");
        int workspace=((Number)workspaces.get(0).get("WorkspaceID")).intValue();
        int[] groups=new int[3];
        for(int i=0;i<3;i++) groups[i]=ensure("SGroups",Map.of("GroupName",data.getAsJsonArray("groups").get(i).getAsString()),
                map("GroupName",data.getAsJsonArray("groups").get(i).getAsString(),"WorkspaceID",workspace,"Archived",false,"DateCreated",Timestamp.valueOf(LocalDateTime.now())));
        for(int i=1;i<=30;i++) {
            String id=String.format("DEMO%06d",i);
            ensure("Students",Map.of("StudentID",id),map("StudentID",id,"GroupID",groups[(i-1)/10],
                    "FirstName","DEMO","LastName",String.format("Sinh viên %02d",i),"Email",id.toLowerCase(Locale.ROOT)+"@example.invalid","Phone","0000000000"));
        }
        for(JsonElement entry:data.getAsJsonArray("subjects")) {
            JsonObject subject=entry.getAsJsonObject(); String name=subject.get("name").getAsString();
            int subjectId=ensure("Subjects",Map.of("SubjectName",name),map("SubjectName",name,"WorkspaceID",workspace,
                    "Archived",false,"DateCreated",Timestamp.valueOf(LocalDateTime.now())));
            List<Integer> ids=new ArrayList<>();
            for(JsonElement item:subject.getAsJsonArray("questions")) {
                JsonObject question=item.getAsJsonObject();
                String originalContent=question.get("content").getAsString();
                String normalizedContent=QuestionPrefix.normalize(originalContent);
                List<Map<String,Object>> existing=rows("SELECT * FROM Questions WHERE SubjectID=? AND (Content=? OR Content=?)",subjectId,originalContent,normalizedContent);
                if(existing.size()>1) throw new IllegalStateException("Duplicate DEMO question identity.");
                Map<String,Object> fields=map("SubjectID",subjectId,"Chapter",question.get("chapter").getAsString(),"Difficulty",question.get("difficulty").getAsInt(),
                        "Content",question.get("content").getAsString(),"Archived",false);
                int id;
                if(existing.isEmpty()) {
                    if(!apply) throw new IllegalStateException("Missing DEMO question; run --apply after reviewing scope.");
                    fields.put("Answers",answers(question,0).toString()); id=insert("Questions",fields);
                    try(var p=connection.prepareStatement("UPDATE Questions SET Answers=? WHERE QuestionID=?")) {
                        p.setString(1,answers(question,id).toString()); p.setInt(2,id); p.executeUpdate();
                    }
                    added.merge("Questions",1,Integer::sum);
                } else {
                    id=((Number)existing.get(0).get("QuestionID")).intValue();
                    // A reviewed prefix-only cleanup preserves identity. Reuse it without
                    // reverting Content or creating a second question with the old label.
                    if(normalizedContent.equals(existing.get(0).get("Content")))fields.put("Content",normalizedContent);
                    check("Questions",existing.get(0),fields);
                    if(!JsonParser.parseString(existing.get(0).get("Answers").toString()).equals(answers(question,id)))
                        throw new IllegalStateException("DEMO answer content differs; existing rows were not overwritten.");
                    reused.merge("Questions",1,Integer::sum);
                }
                ids.add(id);
            }
            if(ids.size()!=20) throw new IllegalStateException("Each DEMO subject must have 20 questions.");
            for(int number=1;number<=2;number++) {
                String examName=name+" - Đề "+String.format("%02d",number);
                ensure("Exams",Map.of("Name",examName),map("SubjectID",subjectId,"Name",examName,
                        "Description","DEMO: 10 câu trắc nghiệm về "+name.substring(7)+". Mỗi câu có 4 lựa chọn và 1 đáp án đúng. Dùng học và thực hành TCP qua LAN.",
                        "QuestionIDs",JSON.toJson(ids.subList((number-1)*10,number*10)),"Archived",false));
            }
            // Scope and cardinality checks also detect extra DEMO records instead of quietly reusing a partial set.
            if(rows("SELECT QuestionID FROM Questions WHERE SubjectID=?",subjectId).size()!=20
                    || rows("SELECT ExamID FROM Exams WHERE SubjectID=?",subjectId).size()!=2)
                throw new IllegalStateException("Unexpected records inside a DEMO subject; review manually.");
        }
        for(int group:groups) if(rows("SELECT UID FROM Students WHERE GroupID=?",group).size()!=10)
            throw new IllegalStateException("Unexpected student count inside a DEMO group.");
    }

    private static JsonArray answers(JsonObject question,int questionId) {
        JsonArray result=new JsonArray(); JsonArray options=question.getAsJsonArray("options");
        if(options.size()!=4 || question.get("correctIndex").getAsInt()<0 || question.get("correctIndex").getAsInt()>3)
            throw new IllegalStateException("Invalid DEMO question specification.");
        for(int i=0;i<4;i++) { JsonObject answer=new JsonObject();answer.addProperty("answerId",i+1);answer.addProperty("questionId",questionId);
            answer.addProperty("content",options.get(i).getAsString());answer.addProperty("isCorrect",i==question.get("correctIndex").getAsInt());result.add(answer); }
        return result;
    }
    private int ensure(String table,Map<String,Object> identity,Map<String,Object> values) throws Exception {
        String where=String.join(" AND ",identity.keySet().stream().map(k->k+"=?").toList());
        List<Map<String,Object>> found=rows("SELECT * FROM "+table+" WHERE "+where,identity.values().toArray());
        if(found.size()>1) throw new IllegalStateException("Duplicate DEMO identity in "+table+".");
        if(found.size()==1) { check(table,found.get(0),values);reused.merge(table,1,Integer::sum);return ((Number)found.get(0).get(KEYS.get(table))).intValue(); }
        if(!apply) throw new IllegalStateException("Missing DEMO record in "+table+".");
        int id=insert(table,values);added.merge(table,1,Integer::sum);return id;
    }
    private int insert(String table,Map<String,Object> fields) throws SQLException {
        String sql="INSERT INTO "+table+" ("+String.join(",",fields.keySet())+") VALUES ("+String.join(",",Collections.nCopies(fields.size(),"?"))+")";
        try(var p=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            bind(p,fields.values().toArray());if(p.executeUpdate()!=1) throw new SQLException("Insert failed");
            try(var keys=p.getGeneratedKeys()){if(!keys.next())throw new SQLException("No generated key");return keys.getInt(1);}
        }
    }
    private static void check(String table,Map<String,Object> row,Map<String,Object> expected) {
        for(var entry:expected.entrySet()) {
            String key=entry.getKey();Object actual=row.get(key),wanted=entry.getValue();
            if(key.equals("DateCreated")) { if(actual==null)throw new IllegalStateException("Missing DEMO creation time.");continue; }
            boolean same=wanted instanceof Boolean b ? truth(actual)==b : wanted instanceof Number n ? actual instanceof Number a && n.longValue()==a.longValue()
                    : key.equals("QuestionIDs") ? JsonParser.parseString(String.valueOf(actual)).equals(JsonParser.parseString(wanted.toString())) : Objects.equals(actual,wanted);
            if(!same) throw new IllegalStateException("DEMO scope/content mismatch in "+table+"."+key+"; existing data was not changed.");
        }
    }
    private static boolean truth(Object value) { return value instanceof Boolean b ? b : value instanceof Number n && n.intValue()!=0; }
    private List<Map<String,Object>> rows(String sql,Object...values) throws SQLException {
        List<Map<String,Object>> result=new ArrayList<>();
        try(var p=connection.prepareStatement(sql)) {bind(p,values);try(var r=p.executeQuery()) {var meta=r.getMetaData();while(r.next()) {Map<String,Object> row=new LinkedHashMap<>();for(int i=1;i<=meta.getColumnCount();i++)row.put(meta.getColumnLabel(i),r.getObject(i));result.add(row);}}}
        return result;
    }
    private static Map<String,Object> map(Object...pairs) {Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)map.put(pairs[i].toString(),pairs[i+1]);return map;}
    private static void bind(PreparedStatement p,Object[] values)throws SQLException{for(int i=0;i<values.length;i++)p.setObject(i+1,values[i]);}
    private static Map<String,Map<String,String>> fingerprint(Connection c)throws Exception {
        Map<String,Map<String,String>> result=new TreeMap<>();
        for(var table:KEYS.entrySet()) {
            Map<String,String> hashes=new TreeMap<>();
            try(var p=c.prepareStatement("SELECT * FROM "+table.getKey()+" ORDER BY "+table.getValue());var r=p.executeQuery()) {
                int count=r.getMetaData().getColumnCount();while(r.next()) {List<String> cells=new ArrayList<>();for(int i=1;i<=count;i++)cells.add(r.getString(i));
                    hashes.put(r.getString(table.getValue()),HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(JSON.toJson(cells).getBytes(StandardCharsets.UTF_8))));}
            }
            result.put(table.getKey(),hashes);
        }
        return result;
    }
    private static void verifyOriginal(Connection c,Map<String,Map<String,String>> original)throws Exception {
        var after=fingerprint(c);for(var table:original.entrySet())for(var row:table.getValue().entrySet())
            if(!Objects.equals(after.get(table.getKey()).get(row.getKey()),row.getValue()))throw new IllegalStateException("An existing row changed; DEMO transaction rolled back.");
    }
    private static Path backup(DatabaseConfig config)throws Exception {
        Path directory=Path.of(System.getProperty("user.home"),"QuizzBackups");Files.createDirectories(directory);
        Files.setPosixFilePermissions(directory,java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        Path target=directory.resolve("QuizzDB-before-DEMO-"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+"-"+UUID.randomUUID().toString().substring(0,8)+".sql");
        Path partial=target.resolveSibling(target.getFileName()+".partial");Files.createFile(partial);Files.setPosixFilePermissions(partial,java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        ProcessBuilder builder=new ProcessBuilder("mysqldump","--no-defaults","--protocol=TCP","--host=127.0.0.1","--port=3306","--user="+config.username(),
                "--single-transaction","--no-tablespaces","--skip-lock-tables","--set-gtid-purged=OFF","--skip-add-drop-table","--databases","QuizzDB","--result-file="+partial);
        builder.environment().put("MYSQL_PWD",config.password());Process process=builder.start();
        process.getInputStream().transferTo(OutputStream.nullOutputStream());process.getErrorStream().transferTo(OutputStream.nullOutputStream());
        if(process.waitFor()!=0 || Files.size(partial)==0)throw new IllegalStateException("Backup failed; no DEMO data was written.");
        Files.move(partial,target);System.out.println("Verified backup created before writes: "+target);return target;
    }
    private static void inspect(Connection c)throws SQLException {
        System.out.println("Database=QuizzDB at 127.0.0.1:3306");
        try(var p=c.prepareStatement("SELECT w.WorkspaceID,w.Name,(SELECT COUNT(*) FROM SGroups g WHERE g.WorkspaceID=w.WorkspaceID AND g.Archived=0),(SELECT COUNT(*) FROM Subjects s WHERE s.WorkspaceID=w.WorkspaceID AND s.Archived=0),(SELECT COUNT(*) FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE s.WorkspaceID=w.WorkspaceID AND e.Archived=0) FROM Workspaces w WHERE w.Archived=0 ORDER BY w.WorkspaceID");var r=p.executeQuery()) {
            while(r.next())System.out.printf("Workspace #%d %s: groups=%d subjects=%d exams=%d%n",r.getInt(1),r.getString(2),r.getInt(3),r.getInt(4),r.getInt(5));
        }
    }
}

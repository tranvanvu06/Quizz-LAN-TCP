package integration;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import utils.SQLUtils;

final class TestDatabase {
    private static boolean initialized;

    static synchronized void prepare() throws Exception {
        if (initialized) return;
        String url = System.getenv("QUIZZ_TEST_DB_URL");
        if (url == null || !url.matches("jdbc:mysql://(?:127\\.0\\.0\\.1|localhost):[0-9]+/QuizzTest_[A-Za-z0-9_]+(?:\\?.*)?"))
            throw new IllegalStateException("Integration tests require a dedicated local QuizzTest_* database.");
        System.setProperty("quizz.db.url", url);
        System.setProperty("quizz.db.user", System.getenv("QUIZZ_TEST_DB_USER"));
        System.setProperty("quizz.db.password", System.getenv("QUIZZ_TEST_DB_PASSWORD"));
        try (Connection connection = SQLUtils.getConnection(); Statement statement = connection.createStatement()) {
            if (!connection.getCatalog().startsWith("QuizzTest_")) throw new IllegalStateException("Unsafe test catalog");
            try (var tables = statement.executeQuery("SHOW TABLES")) {
                if (tables.next()) throw new IllegalStateException("Use a NEW empty test database; existing data is never reset.");
            }
            String schema;
            try (var stream = TestDatabase.class.getResourceAsStream("/schema.sql")) {
                schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            for (String sql : schema.split(";")) if (!sql.isBlank()) statement.execute(sql);
        }
        try(Connection c=SQLUtils.getDataSource().getConnection()){
            // A nonempty v1 fixture proves migration does not infer credentials/times or rewrite old results.
            var w=new model.Workspace(0,String.format("%06d",new java.security.SecureRandom().nextInt(1000000)),"LEGACY v1 preserved",false);
            if(!new data.WorkspaceDAO().create(w))throw new IllegalStateException("Legacy fixture failed");
            var g=new model.Group(0,w.getWorkspaceId(),"LEGACY group",java.time.LocalDateTime.now(),false);new data.GroupDAO().create(g);
            var student=new model.Student(0,g.getGroupId(),"LEGACY0001","LEGACY","Fixture",null,"0000000000");new data.StudentDAO().create(student);
            var subject=new model.Subject(0,w.getWorkspaceId(),"LEGACY subject",java.time.LocalDateTime.now(),false);new data.SubjectDAO().create(subject);
            var choices=new java.util.ArrayList<model.Answer>();choices.add(new model.Answer(1,0,"A",true));choices.add(new model.Answer(2,0,"B",false));
            var q=new model.Question(0,subject.getSubjectId(),"Legacy",1,"Legacy two-choice snapshot",choices,false);new data.QuestionDAO().create(q);
            var legacyExam=new model.Exam(0,subject.getSubjectId(),"LEGACY exam","Not converted",java.util.List.of(q.getQuestionId()),false);new data.ExamDAO().create(legacyExam);
            var questions=new java.util.ArrayList<model.Question>();questions.add(q);
            var legacyHost=new model.HostExam(0,legacyExam.getExamId(),g.getGroupId(),30,20,false,questions);new data.HostExamDAO().create(legacyHost);
            new data.SubmissionDAO().create(new model.Submission(0,legacyHost.getHostExamId(),student.getUid(),7,6.75f,java.util.Map.of(q.getQuestionId(),java.util.List.of(1,0))));
            java.util.Map<String,java.util.List<com.fasterxml.jackson.databind.node.ObjectNode>> before=new java.util.TreeMap<>();
            for(String table:java.util.List.of("Workspaces","SGroups","Students","Subjects","Questions","Exams","HostExams","Submissions"))before.put(table,exam.ExamStore.rows(c,"SELECT * FROM "+table));
            tools.Phase2Migration.applyToTest(c);
            for(var entry:before.entrySet())if(!entry.getValue().equals(exam.ExamStore.rows(c,"SELECT * FROM "+entry.getKey())))throw new IllegalStateException("Migration changed legacy rows");
            if(exam.ExamStore.one(c,"SELECT COUNT(*) AS n FROM ExamSessions").path("n").asInt()!=0)throw new IllegalStateException("Migration inferred sessions");
        }
        initialized = true;
    }
}

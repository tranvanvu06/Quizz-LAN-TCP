package integration;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import data.*;
import model.*;

final class ExamFixture {
    final Workspace workspace = new Workspace(0, "111111", "Stage 1 demo workspace", false);
    Group group;
    Student student;
    Subject subject;
    ArrayList<Question> questions = new ArrayList<>();
    Exam exam;
    Exam otherExam;
    HostExam first;
    HostExam second;
    HostExam unrelated;

    static ExamFixture create() throws Exception {
        TestDatabase.prepare();
        ExamFixture fixture = new ExamFixture();
        Workspace archived = new Workspace(0, "111111", "Archived fixture", false);
        WorkspaceDAO workspaces = new WorkspaceDAO();
        assertTrue(workspaces.create(archived));
        assertTrue(workspaces.delete(archived.getWorkspaceId()));
        assertTrue(workspaces.create(fixture.workspace));
        assertTrue(fixture.workspace.getWorkspaceId() > 1);
        fixture.group = new Group(0, fixture.workspace.getWorkspaceId(), "Demo group", LocalDateTime.now(), false);
        assertTrue(new GroupDAO().create(fixture.group));
        fixture.student = new Student(0, fixture.group.getGroupId(), "ST001", "Demo", "Nhóm và sinh viên", "demo@example.invalid", "0000000000");
        assertTrue(new StudentDAO().create(fixture.student));
        fixture.subject = new Subject(0, fixture.workspace.getWorkspaceId(), "Demo subject", LocalDateTime.now(), false);
        assertTrue(new SubjectDAO().create(fixture.subject));
        assertTrue(new QuestionDAO().getAllBySubject(fixture.subject.getSubjectId()).isEmpty());
        for (int i = 0; i < 2; i++) {
            ArrayList<Answer> answers = new ArrayList<>();
            answers.add(new Answer(1, 0, "Option A", i == 0));
            answers.add(new Answer(2, 0, "Option B", i == 1));
            Question question = new Question(0, fixture.subject.getSubjectId(), "Chapter 1", 1, "Demo question " + i, answers, false);
            assertTrue(new QuestionDAO().create(question));
            fixture.questions.add(question);
        }
        var ids = fixture.questions.stream().map(Question::getQuestionId).toList();
        fixture.otherExam = new Exam(0, fixture.subject.getSubjectId(), "Other exam", "", ids, false);
        assertTrue(new ExamDAO().create(fixture.otherExam));
        fixture.exam = new Exam(0, fixture.subject.getSubjectId(), "Demo exam", "", ids, false);
        assertTrue(new ExamDAO().create(fixture.exam));
        fixture.first = fixture.host(fixture.exam);
        if (fixture.first.getHostExamId() == fixture.exam.getExamId()) fixture.first = fixture.host(fixture.exam);
        fixture.unrelated = fixture.host(fixture.otherExam);
        fixture.second = fixture.host(fixture.exam);
        assertNotEquals(fixture.exam.getExamId(), fixture.first.getHostExamId());
        return fixture;
    }

    private HostExam host(Exam source) {
        HostExam host = new HostExam(0, source.getExamId(), group.getGroupId(), 10, 10, false, questions);
        assertTrue(new HostExamDAO().create(host));
        assertTrue(host.getHostExamId() > 0);
        return host;
    }
}

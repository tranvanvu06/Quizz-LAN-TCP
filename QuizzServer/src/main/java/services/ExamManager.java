package services;

import java.util.ArrayList;

import data.ExamDAO;
import model.Exam;

public class ExamManager {
    private static ExamManager examManager = null;

    public static ExamManager getInstance() {
        if (examManager == null) {
            examManager = new ExamManager();
        }
        return examManager;
    }

    public boolean createExam(Exam exam) {
        return new ExamDAO().create(exam);
    }

    public ArrayList<Exam> getAllExams() {
        if(utils.AdminData.onFx())return utils.AdminData.select(Exam.class,v->true);
        return new ExamDAO().getAll();
    }

    public ArrayList<Exam> getAllExamsBySubject(int subjectId) {
        if(utils.AdminData.onFx())return utils.AdminData.select(Exam.class,v->v.getSubjectId()==subjectId && !v.isArchive());
        return new ExamDAO().getAllBySubject(subjectId);
    }

    public Exam getExam(int examId) {
        if(utils.AdminData.onFx())return utils.AdminData.find(Exam.class,v->v.getExamId()==examId);
        return new ExamDAO().getByID(examId);
    }

    public boolean updateExam(Exam exam) {
        return new ExamDAO().update(exam);
    }

    public boolean deleteExam(int examId) {
        return new ExamDAO().delete(examId);
    }

    public ArrayList<Exam> getAllExams_UnHosted() {
        if(utils.AdminData.onFx())return utils.AdminData.select(Exam.class,v->!v.isArchive() && !utils.AdminData.hosted(0).contains(v.getExamId()));
        return new ExamDAO().getAllExamsUnHosted();
    }

    public ArrayList<Exam> getAllExams_Hosted() {
        if(utils.AdminData.onFx())return utils.AdminData.select(Exam.class,v->!v.isArchive() && utils.AdminData.hosted(0).contains(v.getExamId()));
        return new ExamDAO().getAllExamsHosted();
    }
    public ArrayList<Exam> getAllExamsInWorkspace(int workspaceId) {
        if(utils.AdminData.onFx())return utils.AdminData.select(Exam.class,v->!v.isArchive() && utils.AdminData.activeExamSubject(v.getExamId()) && utils.AdminData.examInWorkspace(v.getExamId(),workspaceId)); return new ExamDAO().getForWorkspace(workspaceId); }
    public java.util.Set<Integer> getHostedExamIdsInWorkspace(int workspaceId) {
        if(utils.AdminData.onFx())return utils.AdminData.hosted(workspaceId); return new ExamDAO().getHostedIdsForWorkspace(workspaceId); }

}

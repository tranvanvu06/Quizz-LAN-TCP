package services;

import java.util.ArrayList;

import data.HostExamDAO;
import data.SubmissionDAO;
import model.HostExam;
import model.Submission;

public class HostExamManager {
    private static HostExamManager instance = null;

    public static HostExamManager getInstance() {
        if (instance == null) {
            instance = new HostExamManager();
        }
        return instance;
    }

    public boolean createHostExam(HostExam hostExam) {
        return new HostExamDAO().create(hostExam);
    }

    public boolean updateHostExam(HostExam hostExam) {
        return new HostExamDAO().update(hostExam);
    }

    public boolean deleteHostExam(int hostExamId) {
        return new HostExamDAO().delete(hostExamId);
    }

    public HostExam getHostExamById(int hostExamId) {
        if(utils.AdminData.onFx())return utils.AdminData.find(HostExam.class,v->v.getHostExamId()==hostExamId);
        return new HostExamDAO().getByID(hostExamId);
    }

    public ArrayList<HostExam> getAllHostExams() {
        if(utils.AdminData.onFx())return utils.AdminData.select(HostExam.class,v->true);
        return new HostExamDAO().getAll();
    }

    public ArrayList<Submission> getSubmissionsByExamId(int examId) {
        if(utils.AdminData.onFx())return utils.AdminData.submissionsForExam(examId);
        return new SubmissionDAO().getByExamID(examId);
    }

    public ArrayList<Submission> getSubmissionsByHostExamId(int hostExamId) {
        if(utils.AdminData.onFx())return utils.AdminData.select(Submission.class,v->v.getHostExamId()==hostExamId);
        return new SubmissionDAO().getByHostExamID(hostExamId);
    }

}

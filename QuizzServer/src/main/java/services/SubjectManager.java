package services;

import java.util.ArrayList;

import data.SubjectDAO;
import model.Subject;

public class SubjectManager {
    private static SubjectManager instance = null;

    public static SubjectManager getInstance() {
        if (instance == null) {
            instance = new SubjectManager();
        }
        return instance;
    }

    public ArrayList<Subject> getAllSubject(int workspaceId) {
        if(utils.AdminData.onFx())return utils.AdminData.select(Subject.class,v->v.getWorkspaceId()==workspaceId && !v.isArchive());
        return new SubjectDAO().getAllSubjectInWorkSpace(workspaceId);
    }

    public boolean createSubject(Subject subject) {
        return new SubjectDAO().create(subject);
    }

    public boolean updateSubject(Subject subject) {
        return new SubjectDAO().update(subject);
    }

    public boolean deleteSubject(int subjectId) {
        return new SubjectDAO().delete(subjectId);
    }

    public Subject getSubject(int subjectId) {
        if(utils.AdminData.onFx())return utils.AdminData.find(Subject.class,v->v.getSubjectId()==subjectId);
        return new SubjectDAO().getByID(subjectId);
    }
}

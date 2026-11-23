package data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;

import model.Subject;
import utils.SQLUtils;

public class SubjectDAO implements interfaceDAO<Subject> {
    private ArrayList<Subject> list;
    private Subject subject;
    Connection con;

    public ArrayList<Subject> getAllSubjectInWorkSpace(int workspaceId) {
        ArrayList<Subject> result=new ArrayList<>();
        try (Connection connection=SQLUtils.getDataSource().getConnection();
             PreparedStatement ps=connection.prepareStatement("SELECT * FROM Subjects WHERE WorkspaceID=? AND Archived=0 ORDER BY SubjectID")) {
            ps.setInt(1,workspaceId); ps.setQueryTimeout(5);
            try (ResultSet rs=ps.executeQuery()) { while(rs.next()) result.add(new Subject(rs.getInt("SubjectID"),rs.getInt("WorkspaceID"),rs.getString("SubjectName"),rs.getTimestamp("DateCreated").toLocalDateTime(),rs.getBoolean("Archived"))); }
        } catch(Exception failure) { SQLUtils.reportFailure(failure);throw new IllegalStateException("Không tải được dữ liệu của workspace/môn. Kiểm tra database."); }
        return result;
    }

    @Override
    public ArrayList<Subject> getAll() {
        list = new ArrayList<Subject>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM Subjects WHERE Archived = 0";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            Subject subject = new Subject();
                            subject.setSubjectId(rs.getInt("SubjectID"));
                            subject.setWorkspaceId(rs.getInt("WorkspaceID"));
                            subject.setSubjectName(rs.getString("SubjectName"));
                            subject.setCreateDate(rs.getTimestamp("DateCreated").toLocalDateTime());
                            subject.setArchive(rs.getBoolean("Archived"));
                            list.add(subject);
                        }
                    }
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return list;
    }

    @Override
    public boolean create(Subject subject) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "INSERT INTO Subjects (WorkspaceID, SubjectName, DateCreated, Archived) VALUES (?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, subject.getWorkspaceId());
                    ps.setString(2, subject.getSubjectName());
                    ps.setTimestamp(3, Timestamp.valueOf(subject.getCreateDate()));
                    ps.setBoolean(4, subject.isArchive());
                    b = ps.executeUpdate() > 0;
                    if (b) {
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            subject.setSubjectId(keys.getInt(1));
                        }
                    }
                }
            } catch (Exception e) {
                b = false;
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public Subject getByID(int t) {
        subject = null;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM Subjects WHERE SubjectID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            subject = new Subject();
                            subject.setSubjectId(rs.getInt("SubjectID"));
                            subject.setWorkspaceId(rs.getInt("WorkspaceID"));
                            subject.setSubjectName(rs.getString("SubjectName"));
                            subject.setCreateDate(rs.getTimestamp("DateCreated").toLocalDateTime());
                            subject.setArchive(rs.getBoolean("Archived"));
                        }
                    }
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return subject;
    }

    @Override
    public boolean update(Subject subject) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE Subjects SET WorkspaceID = ?, SubjectName = ?, DateCreated = ?, Archived = ? WHERE SubjectID = ? AND Archived=0";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, subject.getWorkspaceId());
                    ps.setString(2, subject.getSubjectName());
                    ps.setTimestamp(3, Timestamp.valueOf(subject.getCreateDate()));
                    ps.setBoolean(4, subject.isArchive());
                    ps.setInt(5, subject.getSubjectId());
                    b = ps.executeUpdate() > 0;
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public boolean delete(int id) {return CatalogArchive.archive(false,id);}

    public CatalogArchive.Outcome archiveExpected(Connection connection,int id,int workspace,String name)throws Exception {
        return CatalogArchive.archiveExpected(connection,false,id,workspace,name);
    }
    public enum DeleteOutcome {DELETED,NOT_FOUND,IDENTITY_MISMATCH,ACTIVE_SESSION,DEPENDENCIES}
    /** Explicit maintenance-only deletion: exact identity, current references, no cascading. Caller owns transaction. */
    public DeleteOutcome permanentlyDeleteEmptyExpected(Connection connection,int id,int workspace,String expectedName)throws Exception {
        var rows=exam.ExamStore.rows(connection,"SELECT WorkspaceID,SubjectName FROM Subjects WHERE SubjectID=? FOR UPDATE",id);
        if(rows.isEmpty())return DeleteOutcome.NOT_FOUND;
        if(rows.get(0).path("WorkspaceID").asInt()!=workspace || !rows.get(0).path("SubjectName").asText().equals(expectedName))return DeleteOutcome.IDENTITY_MISMATCH;
        var refs=new CatalogReferences(connection,true).subject(id);
        if(!refs.activeHosts().isEmpty())return DeleteOutcome.ACTIVE_SESSION;
        if(refs.hasDependencies())return DeleteOutcome.DEPENDENCIES;
        int changed=exam.ExamStore.update(connection,"DELETE FROM Subjects WHERE SubjectID=? AND WorkspaceID=? AND BINARY SubjectName=BINARY ?",id,workspace,expectedName);
        if(changed!=1)throw new IllegalStateException("SUBJECT_DELETE_ROW_COUNT");return DeleteOutcome.DELETED;
    }

}

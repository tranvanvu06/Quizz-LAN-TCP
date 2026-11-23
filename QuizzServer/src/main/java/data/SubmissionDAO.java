package data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import model.Submission;

import java.lang.reflect.Type;

import utils.SQLUtils;

public class SubmissionDAO implements interfaceDAO<Submission> {
    private ArrayList<Submission> list;
    private Submission submission;
    private Gson gson = new Gson();
    Connection con;

    public ArrayList<Submission> getByExamID(int examId) {
        return querySubmissions("SELECT s.* FROM Submissions s JOIN HostExams h ON h.HostExamID=s.HostExamID WHERE h.ExamID=? ORDER BY s.SubmissionsID", examId);
    }

    public ArrayList<Submission> getByHostExamID(int hostExamId) {
        return querySubmissions("SELECT s.* FROM Submissions s WHERE s.HostExamID=? ORDER BY s.SubmissionsID", hostExamId);
    }

    private ArrayList<Submission> querySubmissions(String query, int id) {
        ArrayList<Submission> result = new ArrayList<>();
        try (Connection connection = SQLUtils.getConnection()) {
            if (connection == null) return result;
            try (PreparedStatement ps = connection.prepareStatement(query)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Submission value = new Submission();
                        value.setSubmissionId(rs.getInt("SubmissionsID"));
                        value.setHostExamId(rs.getInt("HostExamID"));
                        value.setStudentId(rs.getInt("UID"));
                        value.setTimeTaken(rs.getInt("TimeTaken"));
                        value.setScore(rs.getFloat("Score"));
                        value.setAnswerSelectedMap(gson.fromJson(rs.getString("AnswerSelecteds"),
                        new TypeToken<Map<Integer, List<Integer>>>() { }.getType()));
                        result.add(value);
                    }
                }
            }
        } catch (SQLException e) { SQLUtils.printSQLException(e); }
        return result;
    }

    @Override
    public ArrayList<Submission> getAll() {
        list = new ArrayList<Submission>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM Submissions";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            Submission submission = new Submission();
                            submission.setSubmissionId(rs.getInt("SubmissionsID"));
                            submission.setHostExamId(rs.getInt("HostExamID"));
                            submission.setStudentId(rs.getInt("UID"));
                            submission.setTimeTaken(rs.getInt("TimeTaken"));
                            submission.setScore(rs.getFloat("Score"));

                            String answerJson = rs.getString("AnswerSelecteds");
                            if (answerJson != null && !answerJson.isEmpty()) {
                                Type answerMapType = new TypeToken<Map<Integer, List<Integer>>>() {
                                }.getType();
                                Map<Integer, List<Integer>> answerMap = gson.fromJson(answerJson, answerMapType);
                                submission.setAnswerSelectedMap(answerMap);
                            }

                            list.add(submission);
                        }
                    }
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return list;
    }

    @Override
    public boolean create(Submission submission) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "INSERT INTO Submissions (HostExamID, UID, TimeTaken, Score, AnswerSelecteds) VALUES (?, ?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, submission.getHostExamId());
                    ps.setInt(2, submission.getStudentId());
                    ps.setInt(3, submission.getTimeTaken());
                    ps.setFloat(4, submission.getScore());

                    String answerJson = gson.toJson(submission.getAnswerSelectedMap());

                    ps.setString(5, answerJson);

                    b = ps.executeUpdate() > 0;
                    if (b) {
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            submission.setSubmissionId(keys.getInt(1));
                        }
                    }
                }
            } catch (SQLException e) {
                b = false;
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public Submission getByID(int t) {
        submission = null;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM Submissions WHERE SubmissionsID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            submission = new Submission();
                            submission.setSubmissionId(rs.getInt("SubmissionsID"));
                            submission.setHostExamId(rs.getInt("HostExamID"));
                            submission.setStudentId(rs.getInt("UID"));
                            submission.setTimeTaken(rs.getInt("TimeTaken"));
                            submission.setScore(rs.getFloat("Score"));

                            String answerJson = rs.getString("AnswerSelecteds");
                            if (answerJson != null && !answerJson.isEmpty()) {
                                Type answerMapType = new TypeToken<Map<Integer, List<Integer>>>() {
                                }.getType();
                                Map<Integer, List<Integer>> answerMap = gson.fromJson(answerJson, answerMapType);
                                submission.setAnswerSelectedMap(answerMap);
                            }
                        }
                    }
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return submission;
    }

    @Override
    public boolean update(Submission submission) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE Submissions SET TimeTaken = ?, Score = ?, AnswerSelecteds = ? WHERE HostExamID = ? AND UID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, submission.getTimeTaken());
                    ps.setFloat(2, submission.getScore());

                    // Convert answerSelectedMap to JSON
                    String answerJson = gson.toJson(submission.getAnswerSelectedMap());
                    ps.setString(3, answerJson);
                    ps.setInt(4, submission.getHostExamId());
                    ps.setInt(5, submission.getStudentId());

                    b = ps.executeUpdate() > 0;
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    public enum DeleteOutcome { DELETED, REFERENCED_BY_ATTEMPT, NOT_FOUND, FAILED }

    /** The FK is the authority; do not use a racy precheck and never cascade an exam result. */
    public DeleteOutcome deleteWithOutcome(int id) {
        try(Connection connection=SQLUtils.getDataSource().getConnection();
            PreparedStatement statement=connection.prepareStatement("DELETE FROM Submissions WHERE SubmissionsID=?")) {
            statement.setInt(1,id);return statement.executeUpdate()>0?DeleteOutcome.DELETED:DeleteOutcome.NOT_FOUND;
        } catch(SQLException failure) {
            if("23000".equals(failure.getSQLState()) && failure.getErrorCode()==1451)return DeleteOutcome.REFERENCED_BY_ATTEMPT;
            SQLUtils.reportFailure(failure);return DeleteOutcome.FAILED;
        }
    }
    @Override public boolean delete(int id) { return deleteWithOutcome(id)==DeleteOutcome.DELETED; }
}

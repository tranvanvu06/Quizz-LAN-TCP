package data;

import java.lang.reflect.Type;
import java.math.BigDecimal;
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

import model.HostExam;
import model.Question;
import model.Submission;
import utils.SQLUtils;

public class HostExamDAO implements interfaceDAO<HostExam> {
    private ArrayList<HostExam> list;
    private HostExam hostExam;
    private Gson gson = new Gson();
    Connection con;

    @Override
    public ArrayList<HostExam> getAll() {
        list = new ArrayList<HostExam>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM HostExams "; // Assuming you have an archived field
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            hostExam = new HostExam();
                            hostExam.setHostExamId(rs.getInt("HostExamID"));
                            hostExam.setTimeLimit(rs.getInt("TimeLimit"));
                            hostExam.setMaxScore((rs.getBigDecimal("MaxScore").intValue()));
                            hostExam.setShuffle(rs.getBoolean("isShuffled"));
                            hostExam.setExamId(rs.getInt("ExamID"));
                            hostExam.setGroupId(rs.getInt("GroupID"));

                            String questionsJson = rs.getString("ExamQuestions");
                            Type questionListType = new TypeToken<ArrayList<Question>>() {
                            }.getType();
                            if (questionsJson != null && !questionsJson.isEmpty()) {
                                hostExam.setExamQuestions(gson.fromJson(questionsJson, questionListType));
                            } else {
                                hostExam.setExamQuestions(new ArrayList<>());
                            }
                            list.add(hostExam);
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
    public boolean create(HostExam hostExam) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                con.setAutoCommit(false);CatalogArchive.activeExam(con,hostExam.getExamId());CatalogArchive.activeGroup(con,hostExam.getGroupId());
                String query = "INSERT INTO HostExams (TimeLimit, MaxScore, isShuffled, ExamQuestions, ExamID, GroupID) VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, hostExam.getTimeLimit());
                    ps.setBigDecimal(2, new BigDecimal(hostExam.getMaxScore()));
                    ps.setBoolean(3, hostExam.isShuffle());
                    ps.setString(4, gson.toJson(hostExam.getExamQuestions()));
                    ps.setInt(5, hostExam.getExamId());
                    ps.setInt(6, hostExam.getGroupId());
                    b = ps.executeUpdate() > 0;
                    if (b) {
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            hostExam.setHostExamId(keys.getInt(1));
                        }
                    }
                }
                con.commit();
            } catch (Exception e) {
                try{con.rollback();}catch(SQLException ignored){}
                b = false;
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    public ArrayList<Submission> getByHostExamID(int ExamID) {
        ArrayList<Submission> list = new ArrayList<Submission>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "select * from Submissions where HostExamID=?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, ExamID);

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
    public HostExam getByID(int t) {
        hostExam = null;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM HostExams WHERE HostExamID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            hostExam = new HostExam();
                            hostExam.setHostExamId(rs.getInt("HostExamID"));
                            hostExam.setTimeLimit(rs.getInt("TimeLimit"));
                            hostExam.setMaxScore(rs.getBigDecimal("MaxScore").intValue());
                            hostExam.setShuffle(rs.getBoolean("isShuffled"));
                            hostExam.setExamId(rs.getInt("ExamID"));
                            hostExam.setGroupId(rs.getInt("GroupID"));

                            // Deserialize the JSON array of questions
                            String questionsJson = rs.getString("ExamQuestions");
                            Type questionListType = new TypeToken<ArrayList<Question>>() {
                            }.getType();
                            if (questionsJson != null && !questionsJson.isEmpty()) {
                                hostExam.setExamQuestions(gson.fromJson(questionsJson, questionListType));
                            } else {
                                hostExam.setExamQuestions(new ArrayList<>());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return hostExam;
    }

    @Override
    public boolean update(HostExam hostExam) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE HostExams SET TimeLimit = ?, MaxScore = ?, isShuffled = ?, ExamQuestions = ?, ExamID = ?, GroupID = ? WHERE HostExamID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, hostExam.getTimeLimit());
                    ps.setBigDecimal(2, new BigDecimal(hostExam.getMaxScore()));
                    ps.setBoolean(3, hostExam.isShuffle());
                    ps.setString(4, gson.toJson(hostExam.getExamQuestions())); // Serialize questions to JSON
                    ps.setInt(5, hostExam.getExamId());
                    ps.setInt(6, hostExam.getGroupId());
                    ps.setInt(7, hostExam.getHostExamId());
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
    public boolean delete(int t) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE HostExams SET Archived = 1 WHERE HostExamID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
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

}

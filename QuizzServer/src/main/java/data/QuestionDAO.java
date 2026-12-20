package data;
import java.sql.SQLException;

import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import model.*;
import utils.SQLUtils;

public class QuestionDAO implements interfaceDAO<Question> {
    private ArrayList<Question> list;
    private Question question;
    private Gson gson = new Gson();
    Connection con;

    public ArrayList<Question> getAllBySubject(int subjectId) {
        ArrayList<Question> result=new ArrayList<>();
        try (Connection connection=SQLUtils.getDataSource().getConnection();
             PreparedStatement ps=connection.prepareStatement("SELECT q.* FROM Questions q JOIN Subjects s ON s.SubjectID=q.SubjectID WHERE q.SubjectID=? AND q.Archived=0 AND s.Archived=0 ORDER BY q.QuestionID")) {
            ps.setInt(1,subjectId); ps.setQueryTimeout(5);
            try (ResultSet rs=ps.executeQuery()) { while(rs.next()) result.add(new Question(rs.getInt("QuestionID"),rs.getInt("SubjectID"),rs.getString("Chapter"),rs.getInt("Difficulty"),rs.getString("Content"),gson.fromJson(rs.getString("Answers"),new TypeToken<ArrayList<Answer>>() {}.getType()),rs.getBoolean("Archived"))); }
        } catch(Exception failure) { SQLUtils.reportFailure(failure);throw new IllegalStateException("Không tải được dữ liệu của workspace/môn. Kiểm tra database."); }
        return result;
    }

    @Override
    public ArrayList<Question> getAll() {
        list = new ArrayList<Question>();

        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "Select * from Questions ";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            Type answerListType = new TypeToken<List<Answer>>() {
                            }.getType();
                            question = new Question();
                            question.setQuestionId(rs.getInt(1));
                            question.setSubjectId(rs.getInt(2));
                            question.setChapter(rs.getString(3));
                            question.setDifficulty(rs.getInt(4));
                            question.setContent(rs.getString(5));

                            String answersJson = rs.getString(6);
                            if (answersJson != null && !answersJson.isEmpty()) {
                                question.setAnswers(gson.fromJson(answersJson, answerListType));
                            }

                            question.setArchive(rs.getBoolean(7));
                            list.add(question);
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
    public boolean create(Question question) {
        boolean b = false;
        String answers = gson.toJson(question.getAnswers());
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                con.setAutoCommit(false);CatalogArchive.activeSubject(con,question.getSubjectId());
                try (PreparedStatement pStatement = con.prepareStatement(
                "INSERT INTO Questions"
                + " ( SubjectID, Chapter, Difficulty, Content, Answers, Archived)"
                + " VALUES (?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {

                    pStatement.setInt(1, question.getSubjectId());
                    pStatement.setString(2, question.getChapter());
                    pStatement.setInt(3, question.getDifficulty());
                    pStatement.setString(4, question.getContent());
                    pStatement.setString(5, answers);
                    pStatement.setBoolean(6, question.isArchive());
                    b = pStatement.executeUpdate() >= 1;
                    if (b) {
                        try (ResultSet keys = pStatement.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            question.setQuestionId(keys.getInt(1));
                        }
                    }
                }
                QuestionAnswers.bind(question);
                try (PreparedStatement ps=con.prepareStatement("UPDATE Questions SET Answers=? WHERE QuestionID=?")) {
                    ps.setString(1,gson.toJson(question.getAnswers()));ps.setInt(2,question.getQuestionId());
                    if(ps.executeUpdate()!=1)throw new SQLException("Cannot bind generated question identity");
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

    @Override
    public Question getByID(int t) {
        question = null;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "Select * from Questions where questionid=?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            Type answerListType = new TypeToken<List<Answer>>() {
                            }.getType();
                            question = new Question();
                            question.setQuestionId(rs.getInt(1));
                            question.setSubjectId(rs.getInt(2));
                            question.setChapter(rs.getString(3));
                            question.setDifficulty(rs.getInt(4));
                            question.setContent(rs.getString(5));

                            String answersJson = rs.getString(6);
                            if (answersJson != null && !answersJson.isEmpty()) {
                                question.setAnswers(gson.fromJson(answersJson, answerListType));
                            }

                            question.setArchive(rs.getBoolean(7));
                        }
                    }
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return question;
    }

    @Override
    public boolean update(Question t) {

        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                QuestionAnswers.bind(t);
                String query = "UPDATE Questions SET Chapter = ?, Difficulty = ?, Content = ?, Answers = ? WHERE QuestionID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setString(1, t.getChapter());
                    ps.setInt(2, t.getDifficulty());
                    ps.setString(3, t.getContent());
                    String answerJson = gson.toJson(t.getAnswers());
                    ps.setString(4, answerJson);
                    ps.setInt(5, t.getQuestionId());

                    if (ps.executeUpdate() > 0)
                    b = true;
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
                String query = "UPDATE Questions SET archived = 1 WHERE QuestionID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    if (ps.executeUpdate() > 0)
                    b = true;
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;

    }

    public ArrayList<Question> searchQuestions(int subjectId, String keyWord) {
        ArrayList<Question> list = new ArrayList<Question>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "Select * from Questions where archived = 0 and subjectid = ? and content like ? ";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, subjectId);
                    ps.setString(2, "%" + keyWord + "%");
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            Type answerListType = new TypeToken<List<Answer>>() {
                            }.getType();
                            question = new Question();
                            question.setQuestionId(rs.getInt(1));
                            question.setSubjectId(rs.getInt(2));
                            question.setChapter(rs.getString(3));
                            question.setDifficulty(rs.getInt(4));
                            question.setContent(rs.getString(5));

                            String answersJson = rs.getString(6);
                            if (answersJson != null && !answersJson.isEmpty()) {
                                question.setAnswers(gson.fromJson(answersJson, answerListType));
                            }

                            question.setArchive(rs.getBoolean(7));
                            list.add(question);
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

}

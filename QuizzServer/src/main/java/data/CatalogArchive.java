package data;
import java.sql.*;import java.util.*;import exam.ExamStore;import com.fasterxml.jackson.databind.node.ObjectNode;
/** Archival changes one flag only. Parent row locks also serialize new business records against archival. */
public final class CatalogArchive {
 public enum Outcome {ARCHIVED,ALREADY_ARCHIVED,ACTIVE_SESSION,UNVERIFIED_REFERENCES,IDENTITY_MISMATCH,NOT_FOUND}
 private CatalogArchive(){}
 public static Outcome archiveExpected(Connection c,boolean group,int id,Integer workspace,String name)throws Exception {
  String table=group?"SGroups":"Subjects",key=group?"GroupID":"SubjectID",label=group?"GroupName":"SubjectName";
  var rows=ExamStore.rows(c,"SELECT * FROM "+table+" WHERE "+key+"=? FOR UPDATE",id);if(rows.isEmpty())return Outcome.NOT_FOUND;var row=rows.get(0);
  if((workspace!=null && row.path("WorkspaceID").asInt()!=workspace) || (name!=null && !row.path(label).asText().equals(name)))return Outcome.IDENTITY_MISMATCH;
  if(row.path("Archived").asBoolean())return Outcome.ALREADY_ARCHIVED;
  var refs=new CatalogReferences(c,true);var report=group?refs.group(id):refs.subject(id);
  if(!report.activeHosts().isEmpty())return Outcome.ACTIVE_SESSION;
  if(!report.unknownJson().isEmpty())return Outcome.UNVERIFIED_REFERENCES;
  int changed=ExamStore.update(c,"UPDATE "+table+" SET Archived=1 WHERE "+key+"=? AND WorkspaceID=? AND BINARY "+label+"=BINARY ? AND Archived=0",id,row.path("WorkspaceID").asInt(),row.path(label).asText());
  if(changed!=1)throw new IllegalStateException("ARCHIVE_ROW_COUNT");return Outcome.ARCHIVED;
 }
 public static boolean archive(boolean group,int id) {
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setAutoCommit(false);try{var outcome=archiveExpected(c,group,id,null,null);c.commit();return outcome==Outcome.ARCHIVED || outcome==Outcome.ALREADY_ARCHIVED;}catch(Exception failure){c.rollback();throw failure;}}
  catch(Exception failure){utils.SQLUtils.reportFailure(failure);return false;}
 }
 public static void activeGroup(Connection c,int group)throws SQLException{active(c,"SELECT GroupID FROM SGroups WHERE GroupID=? AND Archived=0 FOR SHARE",group);}
 public static void activeSubject(Connection c,int subject)throws SQLException{active(c,"SELECT SubjectID FROM Subjects WHERE SubjectID=? AND Archived=0 FOR SHARE",subject);}
 public static void activeExam(Connection c,int exam)throws SQLException{active(c,"SELECT e.ExamID FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE e.ExamID=? AND e.Archived=0 AND s.Archived=0 FOR SHARE",exam);}
 private static void active(Connection c,String sql,int id)throws SQLException {try(var p=c.prepareStatement(sql)){p.setInt(1,id);p.setQueryTimeout(10);try(var r=p.executeQuery()){if(!r.next())throw new SQLException("Parent is archived or missing","45000");}}}
 public static void examQuestions(Connection c,int subject,List<Integer> ids)throws SQLException {
  activeSubject(c,subject);if(ids==null || ids.isEmpty() || new HashSet<>(ids).size()!=ids.size())throw new SQLException("Invalid question list","45000");
  try(var p=c.prepareStatement("SELECT SubjectID FROM Questions WHERE QuestionID=? AND Archived=0 FOR SHARE")){p.setQueryTimeout(10);for(Integer id:ids){if(id==null)throw new SQLException("Invalid question id","45000");p.setInt(1,id);try(var r=p.executeQuery()){if(!r.next() || r.getInt(1)!=subject)throw new SQLException("Question is archived, missing or from another subject","45000");}}}
 }
}

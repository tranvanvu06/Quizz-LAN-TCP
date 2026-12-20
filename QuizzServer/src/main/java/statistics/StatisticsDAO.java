package statistics;

import exam.WorkspaceAuthority;
import exam.ExamStore;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;

/** Workspace predicates belong to every query, not to the view. No runtime/row locks. */
public final class StatisticsDAO {
 public record Data(List<ObjectNode> groups,List<ObjectNode> students,List<ObjectNode> subjects,List<ObjectNode> questions,List<ObjectNode> exams,List<ObjectNode> sessions,List<ObjectNode> attempts,List<ObjectNode> audit){}
 public Data load(WorkspaceAuthority.Admin admin,int workspace)throws Exception {return load(admin,workspace,null);}
 public Data load(WorkspaceAuthority.Admin admin,int workspace,Integer snapshotHost)throws Exception {
  WorkspaceAuthority.require(admin,workspace);
  try(var c=utils.SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);c.setTransactionIsolation(java.sql.Connection.TRANSACTION_REPEATABLE_READ);c.setAutoCommit(false);
   try {
   var groups=ExamStore.rows(c,"SELECT GroupID,GroupName,Archived FROM SGroups WHERE WorkspaceID=?",workspace);
   var students=ExamStore.rows(c,"SELECT st.UID,st.StudentID,CONCAT(st.FirstName,' ',st.LastName) FullName,st.GroupID FROM Students st JOIN SGroups g ON g.GroupID=st.GroupID WHERE g.WorkspaceID=?",workspace);
   var subjects=ExamStore.rows(c,"SELECT SubjectID,SubjectName,Archived FROM Subjects WHERE WorkspaceID=?",workspace);
   var questions=ExamStore.rows(c,"SELECT q.QuestionID,q.SubjectID,q.Archived FROM Questions q JOIN Subjects s ON s.SubjectID=q.SubjectID WHERE s.WorkspaceID=?",workspace);
   var exams=ExamStore.rows(c,"SELECT e.ExamID,e.SubjectID,e.Name,e.QuestionIDs,e.Archived FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE s.WorkspaceID=?",workspace);
   var sessions=ExamStore.rows(c,"SELECT h.HostExamID,h.ExamID,h.GroupID,h.MaxScore,h.StartDateTime OpenedRaw,s.HostExamID V2Host,s.State SessionState,s.StartedAt,s.DeadlineAt,CASE WHEN h.HostExamID=? THEN s.Snapshot ELSE NULL END Snapshot FROM HostExams h JOIN Exams e ON e.ExamID=h.ExamID JOIN Subjects su ON su.SubjectID=e.SubjectID LEFT JOIN ExamSessions s ON s.HostExamID=h.HostExamID WHERE su.WorkspaceID=?",snapshotHost,workspace);
   var attempts=ExamStore.rows(c,"SELECT a.AttemptID,a.HostExamID,a.UID,a.State,a.Answers,a.Score,a.JoinedAt,a.FinalizedAt,a.FinalReason,a.SubmissionID FROM ExamAttempts a JOIN ExamSessions s ON s.HostExamID=a.HostExamID WHERE s.WorkspaceID=?",workspace);
   // Historical submissions not linked to v2 attempts remain visible, never counted twice.
   attempts.addAll(ExamStore.rows(c,"SELECT NULL AttemptID,b.HostExamID,b.UID,'LEGACY' State,b.Score,NULL JoinedAt,NULL FinalizedAt,'LEGACY' FinalReason,b.SubmissionsID SubmissionID FROM Submissions b JOIN HostExams h ON h.HostExamID=b.HostExamID JOIN Exams e ON e.ExamID=h.ExamID JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE s.WorkspaceID=? AND NOT EXISTS(SELECT 1 FROM ExamAttempts a WHERE a.SubmissionID=b.SubmissionsID)",workspace));
   var audit=ExamStore.rows(c,"SELECT a.HostExamID,a.AttemptID,a.EventType,a.ReceivedAt,a.Detail FROM ExamAudit a JOIN ExamSessions s ON s.HostExamID=a.HostExamID WHERE s.WorkspaceID=? AND (a.EventType='RECONNECT' OR a.HostExamID=?)",workspace,snapshotHost);
   WorkspaceAuthority.require(admin,workspace);c.commit();return new Data(groups,students,subjects,questions,exams,sessions,attempts,audit);
   }catch(Exception failure){c.rollback();throw failure;}
  }
 }
}

package tools;

import exam.*;
import utils.SQLUtils;
import java.nio.file.*;
import java.util.*;
import java.security.SecureRandom;

/** Password output goes to a new private file outside the repository, never stdout/logs. Existing hashes stay unchanged. */
public final class ProvisionDemoAccounts {
 public static void main(String[] args) {
  try {
   if(java.util.Arrays.asList(args).contains("--scope")){ScopedDemoProvisioner.run(args);return;}
   if(args.length!=2 || !args[0].equals("--output"))throw new IllegalArgumentException();
   Path output=PrivateFiles.outsideRepository(args[1]);
   try(var c=SQLUtils.getDataSource().getConnection()) {
    new ExamStore(SQLUtils.getDataSource()).requireMigration();c.setAutoCommit(false);
    List<String> lines=new ArrayList<>();lines.add("StudentID,GroupName,Password");int added=0,reused=0;SecureRandom random=new SecureRandom();
    boolean created=false;
    try {
     var students=ExamStore.rows(c,"SELECT s.UID,s.StudentID,g.GroupName FROM Students s JOIN SGroups g ON g.GroupID=s.GroupID JOIN Workspaces w ON w.WorkspaceID=g.WorkspaceID WHERE w.Name='DHSG' AND w.Archived=0 AND g.GroupName IN ('DEMO - Nhóm 01','DEMO - Nhóm 02','DEMO - Nhóm 03') ORDER BY s.UID");
     if(students.size()!=30)throw new IllegalStateException();
     for(var student:students) {
      String id=student.path("StudentID").asText();if(!id.matches("DEMO[0-9]{6}"))throw new IllegalStateException();
      if(!ExamStore.rows(c,"SELECT UID FROM StudentCredentials WHERE UID=?",student.path("UID").asInt()).isEmpty()){reused++;continue;}
      byte[] bytes=new byte[15];random.nextBytes(bytes);String password=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
      ExamStore.update(c,"INSERT INTO StudentCredentials(UID,PasswordHash,CreatedAt) VALUES(?,?,?)",student.path("UID").asInt(),Passwords.hash(password),System.currentTimeMillis());
      lines.add(id+","+student.path("GroupName").asText()+","+password);added++;
     }
     PrivateFiles.create(output);created=true;
     Files.write(output,lines);c.commit();System.out.println("DEMO accounts added="+added+", reused="+reused+"; private credential file="+output);
    }catch(Exception failure){c.rollback();if(created)Files.deleteIfExists(output);throw failure;}
   }
  }catch(Exception failure){System.err.println("DEMO provisioning refused/failed. Check migration, exact DEMO scope and a NEW output file outside the repository. No password is printed.");System.exit(1);}
 }
}

package integration;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.*;import exam.*;

@EnabledIfEnvironmentVariable(named="QUIZZ_TEST_DB_URL",matches=".+")
class DemoToolsTest {
 @TempDir Path directory;
 @Test void demoSeedProvisioningAndReadOnlyBackupWorkWithoutRewritingPasswordsOrOldRows()throws Exception {
  TestDatabase.prepare();var workspace=new model.Workspace(0,String.format("%06d",new java.security.SecureRandom().nextInt(1000000)),"DHSG",false);assertTrue(new data.WorkspaceDAO().create(workspace));
  try(var c=utils.SQLUtils.getDataSource().getConnection()){c.setAutoCommit(false);tools.DemoDataTool.seedForTest(c);c.commit();tools.DemoDataTool.seedForTest(c);c.commit();}
  Path first=directory.resolve("accounts-first.csv"),next=directory.resolve("accounts-next.csv");assertTrue(run("tools.ProvisionDemoAccounts","--output",first.toString()).contains("added=30, reused=0"));
  assertEquals(31,Files.readAllLines(first).size());assertTrue(run("tools.ProvisionDemoAccounts","--output",next.toString()).contains("added=0, reused=30"));assertEquals(1,Files.readAllLines(next).size());
  try(var c=utils.SQLUtils.getDataSource().getConnection()) {
   for(String line:Files.readAllLines(first).subList(1,31)){String[] cells=line.split(",");var row=ExamStore.one(c,"SELECT PasswordHash FROM StudentCredentials cr JOIN Students s ON s.UID=cr.UID JOIN SGroups g ON g.GroupID=s.GroupID WHERE g.WorkspaceID=? AND s.StudentID=?",workspace.getWorkspaceId(),cells[0]);assertTrue(Passwords.verify(cells[2],row.path("PasswordHash").asText()));}
   assertEquals(6,ExamStore.one(c,"SELECT COUNT(*) AS n FROM Exams e JOIN Subjects s ON s.SubjectID=e.SubjectID WHERE s.WorkspaceID=?",workspace.getWorkspaceId()).path("n").asInt());
  }
  Path dump=directory.resolve("before-migration-review.sql");assertTrue(run("tools.BackupDatabase","--output",dump.toString()).contains("Backup completed outside Git"));assertTrue(Files.size(dump)>1000);
  String data=Files.readString(dump);assertTrue(data.contains("CREATE TABLE `ExamAttempts`"));assertFalse(java.util.regex.Pattern.compile("(?im)^\\s*(?:/\\*!\\d+\\s*)?DROP\\s+DATABASE\\b").matcher(data).find());
  if(Files.getFileStore(dump).supportsFileAttributeView("posix"))assertEquals("rw-------",java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(dump)));
 }
 private String run(String tool,String...args)throws Exception {
  List<String> command=new ArrayList<>(List.of("java","-cp",System.getProperty("java.class.path"),tool));command.addAll(List.of(args));var process=new ProcessBuilder(command).redirectErrorStream(true).start();
  try{assertTrue(process.waitFor(20,TimeUnit.SECONDS));String output=new String(process.getInputStream().readAllBytes());assertEquals(0,process.exitValue(),"Tool failed; credential output is intentionally hidden");return output;}finally{process.destroyForcibly();}
 }
}

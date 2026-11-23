package tools;

import java.nio.file.*;import java.util.*;import utils.SQLUtils;
/** Prepares a NEW empty test catalog only. Never resets/reuses a populated catalog. */
public final class PrepareTestDemo {
 public static void main(String[] args) {
  try {
   if(args.length!=4 || !args[0].equals("--schema") || !args[2].equals("--directory"))throw new IllegalArgumentException();
   Path dir=Path.of(args[3]).toAbsolutePath();Path access=PrivateFiles.outsideRepository(dir.resolve("workspace-access.txt").toString());
   try(var c=SQLUtils.getDataSource().getConnection()) {
    if(!c.getCatalog().matches("QuizzTest_[A-Za-z0-9_]+"))throw new IllegalStateException();
    try(var p=c.prepareStatement("SHOW TABLES");var r=p.executeQuery()){if(r.next())throw new IllegalStateException("Use a new empty test database");}
    String schema=Files.readString(Path.of(args[1]));    try(var statement=c.createStatement()) {for(String part:schema.split(";")) {
     String cleaned=part.replaceAll("(?m)--[^\\n]*","").strip();if(cleaned.isBlank())continue;if(!cleaned.startsWith("CREATE TABLE "))throw new IllegalStateException("Only the reviewed CREATE TABLE baseline is allowed");statement.execute(cleaned);
    }}
    Phase2Migration.applyToTest(c);c.setAutoCommit(false);
    String pin=String.format("%06d",new java.security.SecureRandom().nextInt(1000000));
    exam.ExamStore.update(c,"INSERT INTO Workspaces(Name,Pin,Archived) VALUES('DHSG',?,0)",pin);DemoDataTool.seedForTest(c);
    PrivateFiles.create(access);Files.writeString(access,"Workspace: DHSG\nPIN: "+pin+"\nNhập tên giám thị tự chọn trên GUI.\n");c.commit();
   }
   ProvisionDemoAccounts.main(new String[]{"--output",dir.resolve("demo-accounts.csv").toString()});System.out.println("Test DEMO prepared. Private access files are in "+dir+"; no secret is printed.");
  }catch(Exception failure){System.err.println("Test DEMO preparation refused/failed. Requires a NEW EMPTY QuizzTest_* database and an output directory outside Git.");System.exit(1);}
 }
}

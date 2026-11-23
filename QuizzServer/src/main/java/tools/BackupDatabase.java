package tools;

import java.nio.file.*;import java.net.URI;import utils.DatabaseConfig;
/** Read-only dump using Server configuration. Credentials only enter the child environment. */
public final class BackupDatabase {
 public static void main(String[] args) {
  Path output=null;boolean created=false;
  try {
   if(args.length!=2 || !args[0].equals("--output"))throw new IllegalArgumentException();
   output=PrivateFiles.outsideRepository(args[1]);DatabaseConfig config=DatabaseConfig.load();URI uri=URI.create(config.url().substring(5));
   String catalog=uri.getPath().substring(1);if(!java.util.Set.of("127.0.0.1","localhost").contains(uri.getHost()) || !catalog.matches("[A-Za-z0-9_]+"))throw new IllegalArgumentException();
   PrivateFiles.create(output);created=true;
   ProcessBuilder builder=new ProcessBuilder("mysqldump","--no-defaults","--protocol=TCP","--host="+uri.getHost(),"--port="+(uri.getPort()<0?3306:uri.getPort()),"--user="+config.username(),
    "--single-transaction","--no-tablespaces","--skip-lock-tables","--set-gtid-purged=OFF","--skip-add-drop-table","--default-character-set=utf8mb4","--databases",catalog,"--result-file="+output);
   builder.environment().put("MYSQL_PWD",config.password());builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);builder.redirectError(ProcessBuilder.Redirect.DISCARD);
   if(builder.start().waitFor()!=0 || Files.size(output)==0)throw new IllegalStateException();System.out.println("Backup completed outside Git: "+output);
  }catch(Exception failure){try{if(created)Files.deleteIfExists(output);}catch(Exception ignored){}System.err.println("Backup failed/refused. Use a new file outside Git and check the prepared Server config and existing mysqldump.");System.exit(1);}
 }
}

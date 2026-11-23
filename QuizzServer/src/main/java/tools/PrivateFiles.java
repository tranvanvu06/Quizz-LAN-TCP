package tools;

import java.nio.file.*;
/** Prevents generated password/dump output from being placed inside this Git repository, including symlink parents. */
final class PrivateFiles {
 private PrivateFiles(){}
 static Path outsideRepository(String name)throws Exception {
  Path requested=Path.of(name).toAbsolutePath().normalize();Path parent=requested.getParent().toRealPath();Path output=parent.resolve(requested.getFileName());
  for(Path p=parent;p!=null;p=p.getParent())if(Files.exists(p.resolve(".git")))throw new IllegalArgumentException("Output must be outside Git");
  Path code=Path.of(PrivateFiles.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
  for(Path p=code;p!=null;p=p.getParent())if(Files.exists(p.resolve(".git")) && output.startsWith(p.toRealPath()))throw new IllegalArgumentException("Output must be outside Git");
  if(Files.exists(output,LinkOption.NOFOLLOW_LINKS))throw new IllegalArgumentException("Output must be a new file");return output;
 }
 static void create(Path path)throws Exception {
  try{Files.createFile(path,java.nio.file.attribute.PosixFilePermissions.asFileAttribute(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));}
  catch(UnsupportedOperationException windows){Files.createFile(path);}
 }
}

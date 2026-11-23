package services;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.io.TempDir;import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;import java.util.*;
class WindowJournalTest {
 @TempDir Path path;
 @Test void survivesNewProcessInstanceAndKeepsAttemptsSeparateWithoutCredentials()throws Exception {
  String old=System.getProperty("quizz.client.dataDir");System.setProperty("quizz.client.dataDir",path.toString());
  try {
   var first=new WindowJournal("DEMO000001",42);first.add(List.of("FOCUS_LOST","MINIMIZED","FOCUS_LOST"),1000);
   var restored=new WindowJournal("DEMO000001",42);assertEquals(1,restored.pending().size());assertEquals(2,restored.pending().get(0).path("observations").size());
   assertTrue(new WindowJournal("DEMO000001",43).pending().isEmpty());String id=restored.pending().get(0).path("eventId").asText();restored.acknowledge(id);assertTrue(first.pending().isEmpty());
   HostBinding.save("127.0.0.1",2000,42);assertEquals(42,HostBinding.load("127.0.0.1",2000));assertNull(HostBinding.load("127.0.0.1",2001));
   try(var files=Files.list(path)){for(Path p:files.filter(p->p.toString().endsWith(".json")).toList()){String json=Files.readString(p);assertFalse(json.contains("sessionToken"));assertFalse(json.contains("password"));}}
  }finally{if(old==null)System.clearProperty("quizz.client.dataDir");else System.setProperty("quizz.client.dataDir",old);}
 }
}

package services;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ReaderLimitTest {
 @Test void validatesConfiguredReaderBoundAndPreservesDefault() {
  String old=System.getProperty("quizz.socket.maxReaders");
  try {
   System.clearProperty("quizz.socket.maxReaders");assertEquals(64,StartServer.readerLimit());
   System.setProperty("quizz.socket.maxReaders","24");assertEquals(24,StartServer.readerLimit());
   for(String value:new String[]{"0","65","bad",""}) {
    System.setProperty("quizz.socket.maxReaders",value);
    assertThrows(IllegalArgumentException.class,StartServer::readerLimit);
   }
  }finally{if(old==null)System.clearProperty("quizz.socket.maxReaders");else System.setProperty("quizz.socket.maxReaders",old);}
 }
}

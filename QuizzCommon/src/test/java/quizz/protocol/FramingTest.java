package quizz.protocol;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

class FramingTest {
 private static Protocol.Message message(){return Protocol.request("HELLO",UUID.randomUUID().toString(),null,Protocol.object().put("text","Tiếng Việt — câu hỏi mạng LAN"));}
 @Test void fragmentedAndCoalescedFramesPreserveUtf8AndNetworkByteOrder()throws Exception {
  var output=new ByteArrayOutputStream();try(var connection=new FramedConnection(new ByteArrayInputStream(new byte[0]),output)){connection.write(message());connection.write(message());}
  byte[] bytes=output.toByteArray();int length=ByteBuffer.wrap(bytes).getInt();assertTrue(length>0 && length<Protocol.MAX_FRAME);
  InputStream fragments=new FilterInputStream(new ByteArrayInputStream(bytes)){@Override public int read(byte[] b,int off,int len)throws IOException{return super.read(b,off,Math.min(1,len));}};
  try(var connection=new FramedConnection(fragments,new ByteArrayOutputStream())){assertEquals("Tiếng Việt — câu hỏi mạng LAN",connection.read().payload().path("text").asText());assertEquals("HELLO",connection.read().type());assertThrows(EOFException.class,connection::read);}
 }
 @Test void rejectsNegativeZeroOversizeAndTruncatedLengths() {
  for(int n:new int[]{-1,0,Protocol.MAX_FRAME+1,Integer.MAX_VALUE})assertFault("BAD_LENGTH",ByteBuffer.allocate(4).putInt(n).array());
  assertThrows(EOFException.class,()->read(new byte[]{0,0,0,9,'{'}));
 }
 @Test void rejectsMalformedUtf8JsonDuplicatesUnknownFieldsVersionsAndDeepTrees()throws Exception {
  assertFault("BAD_UTF8",frame(new byte[]{(byte)0xc3,0x28}));assertFault("BAD_JSON",frame("{oops"));
  String valid=new String(Protocol.encode(message()),StandardCharsets.UTF_8);
  assertThrows(Protocol.Fault.class,()->Protocol.decode(valid.replace("\"protocolVersion\":2","\"protocolVersion\":2,\"protocolVersion\":2").getBytes(StandardCharsets.UTF_8)));
  assertThrows(Protocol.Fault.class,()->Protocol.decode(valid.replace("\"protocolVersion\":2","\"protocolVersion\":1").getBytes(StandardCharsets.UTF_8)));
  assertThrows(Protocol.Fault.class,()->Protocol.decode((valid+" {}").getBytes(StandardCharsets.UTF_8)));
  assertThrows(Protocol.Fault.class,()->Protocol.decode(valid.replace("\"payload\":{","\"extra\":true,\"payload\":{").getBytes(StandardCharsets.UTF_8)));
  assertThrows(Protocol.Fault.class,()->Protocol.decode(valid.replace("HELLO","ADMIN_KICK").getBytes(StandardCharsets.UTF_8)));
  assertThrows(Protocol.Fault.class,()->Protocol.decode(valid.replace("\"payload\":{","\"payload\":{\"nested\":"+"[".repeat(30)+"0"+"]".repeat(30)+",").getBytes(StandardCharsets.UTF_8)));
 }
 @Test void eventAndResponseAreDistinctAndToStringIsRedacted() {
  assertNull(Protocol.event(Protocol.object()).requestId());assertNotNull(Protocol.response(UUID.randomUUID().toString(),Protocol.object()).requestId());
  assertFalse(Protocol.request("AUTH",UUID.randomUUID().toString(),null,Protocol.object().put("password",UUID.randomUUID().toString())).toString().contains("password"));
 }
 private static byte[] frame(String value){return frame(value.getBytes(StandardCharsets.UTF_8));}
 private static byte[] frame(byte[] bytes){return ByteBuffer.allocate(bytes.length+4).putInt(bytes.length).put(bytes).array();}
 private static void read(byte[] bytes)throws Exception{new FramedConnection(new ByteArrayInputStream(bytes),new ByteArrayOutputStream()).read();}
 private static void assertFault(String code,byte[] bytes){assertEquals(code,assertThrows(Protocol.Fault.class,()->read(bytes)).code);}
}

package services;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class ServerClockTest {
 @Test void usesMonotonicElapsedTimeAndFormatsBoundaries()throws Exception {
  var clock=new ServerClock();long nanos=System.nanoTime();clock.sync(900000,nanos,nanos);Thread.sleep(20);
  assertTrue(clock.now()>=900010 && clock.now()<900500);assertEquals(0,clock.remaining(1));
  assertEquals("00:00",ServerClock.format(0));assertEquals("01:01",ServerClock.format(61));assertEquals("01:00:01",ServerClock.format(3601));
 }
}

package utils;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.sql.Connection;import java.lang.reflect.Proxy;import quizz.protocol.Protocol;
class ScopedProvisionGuardTest {
 @Test void productionCatalogIsRejectedBeforeAnyStatement() {
  Connection fake=(Connection)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Connection.class},(o,m,a)->{if(m.getName().equals("getCatalog"))return "QuizzDB";throw new AssertionError("Unexpected SQL on production");});
  assertThrows(IllegalStateException.class,()->tools.ScopedDemoProvisioner.validate(fake,Protocol.object(),true));
 }
 @Test void aDemoLookingCodeAloneDoesNotIdentifyADemoPerson() {
  var row=Protocol.object().put("StudentID","DEMO000001").put("FirstName","Someone").put("LastName","Else").put("Email","someone@example.invalid").put("Phone","0000000000");
  assertThrows(IllegalStateException.class,()->tools.ScopedDemoProvisioner.requireFake(row));
 }
}

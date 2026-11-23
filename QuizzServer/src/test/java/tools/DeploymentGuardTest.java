package tools;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.sql.*;import java.lang.reflect.Proxy;import utils.DatabaseConfig;
class DeploymentGuardTest {
 @Test void copyOrRemoteEndpointCannotUseProductionDeployment() {
  for(String url:new String[]{"jdbc:mysql://127.0.0.1:3310/QuizzDB","jdbc:mysql://127.0.0.1:3306/QuizzCopy_example","jdbc:mysql://192.0.2.1:3306/QuizzDB"}) {
   Connection c=(Connection)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Connection.class},(o,m,a)->{throw new AssertionError("No SQL on refused endpoint");});
   assertThrows(IllegalStateException.class,()->DeployProductionV2.requireEndpoint(new DatabaseConfig(url,"quizz_app",""),c));
  }
 }
 @Test void testCopyMigrationGuardStillRefusesQuizzDB() {
  Connection c=(Connection)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Connection.class},(o,m,a)->{if(m.getName().equals("getCatalog"))return "QuizzDB";throw new AssertionError("No SQL before production refusal");});
  assertThrows(IllegalStateException.class,()->Phase2Migration.applyToTest(c));
  assertThrows(IllegalStateException.class,()->ScopedDemoProvisioner.validate(c,quizz.protocol.Protocol.object(),true));
 }
}

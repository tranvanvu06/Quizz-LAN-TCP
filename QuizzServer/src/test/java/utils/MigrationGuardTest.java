package utils;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.sql.Connection;import java.lang.reflect.Proxy;
class MigrationGuardTest {
 @Test void runnerRefusesProductionBeforeExecutingAnySql() {
  Connection fake=(Connection)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{Connection.class},(o,m,a)->{if(m.getName().equals("getCatalog"))return "QuizzDB";throw new AssertionError("Must not execute SQL on production");});
  assertThrows(IllegalStateException.class,()->tools.Phase2Migration.applyToTest(fake));
 }
}

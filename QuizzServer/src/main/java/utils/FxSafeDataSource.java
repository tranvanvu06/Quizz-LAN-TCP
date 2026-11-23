package utils;
import javax.sql.DataSource;import java.sql.*;import java.io.PrintWriter;import java.util.logging.Logger;
/** Fail fast on accidental JDBC opens from the JavaFX thread, including the exam runtime. */
final class FxSafeDataSource implements DataSource {
 private final DataSource delegate;FxSafeDataSource(DataSource delegate){this.delegate=delegate;}
 private void guard(){if(javafx.application.Platform.isFxApplicationThread())throw new IllegalStateException("JDBC phải chạy trên luồng nền, không chạy trên JavaFX Application Thread.");}
 public Connection getConnection()throws SQLException{guard();return delegate.getConnection();}
 public Connection getConnection(String user,String password)throws SQLException{guard();return delegate.getConnection(user,password);}
 public PrintWriter getLogWriter()throws SQLException{return delegate.getLogWriter();}
 public void setLogWriter(PrintWriter writer)throws SQLException{delegate.setLogWriter(writer);}
 public void setLoginTimeout(int seconds)throws SQLException{delegate.setLoginTimeout(seconds);}
 public int getLoginTimeout()throws SQLException{return delegate.getLoginTimeout();}
 public Logger getParentLogger()throws SQLFeatureNotSupportedException{return delegate.getParentLogger();}
 public <T>T unwrap(Class<T> type)throws SQLException{return delegate.unwrap(type);}
 public boolean isWrapperFor(Class<?> type)throws SQLException{return delegate.isWrapperFor(type);}
}

package utils;
import java.net.URI;import java.sql.*;
/** Safe runtime identity, derived from the actual connection; never includes URL parameters or credentials. */
public final class DatabaseStatus {
 private DatabaseStatus(){}
 public static String read() {
  try(var c=SQLUtils.getDataSource().getConnection()) {
   c.setReadOnly(true);URI uri=URI.create(c.getMetaData().getURL().substring(5));int port;
   try(var s=c.createStatement();var r=s.executeQuery("SELECT @@port")){r.next();port=r.getInt(1);}
   String version="chưa có V002";
   try(var p=c.prepareStatement("SELECT Version FROM QuizzSchemaVersion WHERE Version=2");var r=p.executeQuery()){if(r.next())version="V002";}
   catch(SQLException missing){if(!"42S02".equals(missing.getSQLState()))throw missing;}
   return "Database: "+c.getCatalog()+"\nMySQL: "+uri.getHost()+":"+port+"\nSchema: "+version;
  }catch(Exception unavailable){return "Không đọc được database đang dùng. Kiểm tra cấu hình Server; không có dữ liệu kết nối đã xác nhận.";}
 }
}

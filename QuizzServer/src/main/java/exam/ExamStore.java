package exam;

import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import quizz.protocol.Protocol;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** One transaction per accepted mutation. Always locks session before attempt. */
public final class ExamStore {
    private final DataSource source;
    public ExamStore(DataSource source){this.source=source;}
    public DataSource source(){return source;}
    @FunctionalInterface public interface Work<T>{T run(Connection c)throws Exception;}
    public <T>T tx(Work<T> work) {
        try(Connection c=source.getConnection()) {
            c.setAutoCommit(false);
            try {T result=work.run(c);c.commit();return result;}
            catch(Exception failure){c.rollback();throw failure;}
        }catch(Protocol.Fault failure){throw failure;}
        catch(Exception failure){throw new Protocol.Fault("DB_UNAVAILABLE");}
    }
    public void requireMigration() {
        try(Connection c=source.getConnection();var p=c.prepareStatement("SELECT Version FROM QuizzSchemaVersion WHERE Version=2");var r=p.executeQuery()) {
            if(!r.next())throw new IllegalStateException();
        }catch(Exception failure){throw new IllegalStateException("Schema V002 chưa sẵn sàng. Kiểm tra database đang dùng và quy trình triển khai đã duyệt; Server không tự migration.");}
    }
    public static List<ObjectNode> rows(Connection c,String sql,Object...args)throws SQLException {
        List<ObjectNode> result=new ArrayList<>();
        try(var p=c.prepareStatement(sql)){bind(p,args);p.setQueryTimeout(10);try(var r=p.executeQuery()) {
            var meta=r.getMetaData();while(r.next()){ObjectNode row=Protocol.object();for(int i=1;i<=meta.getColumnCount();i++) {
                String key=meta.getColumnLabel(i);Object value=r.getObject(i);
                if(value==null)row.putNull(key);else if(value instanceof Number n)row.set(key,Protocol.JSON.valueToTree(n));
                else if(value instanceof Boolean b)row.put(key,b);else row.put(key,r.getString(i));
            }result.add(row);}
        }}return result;
    }
    public static ObjectNode one(Connection c,String sql,Object...args)throws SQLException {
        var result=rows(c,sql,args);if(result.size()!=1)throw new Protocol.Fault("NOT_FOUND");return result.get(0);
    }
    public static int update(Connection c,String sql,Object...args)throws SQLException {
        try(var p=c.prepareStatement(sql)){bind(p,args);p.setQueryTimeout(10);return p.executeUpdate();}
    }
    public static long insert(Connection c,String sql,Object...args)throws SQLException {
        try(var p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            bind(p,args);p.executeUpdate();try(var r=p.getGeneratedKeys()){if(!r.next())throw new SQLException("Missing key");return r.getLong(1);}
        }
    }
    private static void bind(PreparedStatement p,Object[] args)throws SQLException{for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);}
}

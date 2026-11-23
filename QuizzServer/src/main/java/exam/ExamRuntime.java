package exam;

import services.StartServer;
import utils.SQLUtils;
import model.HostExam;
import java.net.*;
import java.util.*;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Lifetime belongs to the application, never a view/controller. */
public final class ExamRuntime implements AutoCloseable {
    private static ExamRuntime instance;
    private static boolean stopping;
    public final ExamEngine engine;private final Map<Integer,StartServer> listeners=new HashMap<>();
    private final List<String> recoveryErrors=new ArrayList<>();
    private ExamRuntime() {
        engine=new ExamEngine(SQLUtils.getDataSource());
        for(ObjectNode row:engine.listeners())try {
            int host=row.path("HostExamID").asInt();var socket=new ServerSocket(row.path("Port").asInt());var listener=new StartServer(engine,socket,host);listeners.put(host,listener);listener.startAccepting();
        }catch(Exception failure){recoveryErrors.add("Ca #"+row.path("HostExamID").asInt()+": không khôi phục được cổng "+row.path("Port").asInt()+"; kiểm tra cổng bận.");}
    }
    public static synchronized ExamRuntime get(){if(stopping)throw new quizz.protocol.Protocol.Fault("SERVER_CLOSED");if(instance==null)instance=new ExamRuntime();return instance;}
    public static synchronized boolean exists(){return instance!=null;}
    public static synchronized void shutdown(){stopping=true;if(instance!=null){instance.close();instance=null;}}
    public synchronized StartServer open(WorkspaceAuthority.Admin admin,HostExam host,int port)throws java.io.IOException {
        ServerSocket socket=new ServerSocket(port);
        try {
            int id=engine.createSession(admin,host,socket.getLocalPort());host.setHostExamId(id);host.setMaxScore(10);
            StartServer server=new StartServer(engine,socket,id);listeners.put(id,server);server.startAccepting();return server;
        }catch(RuntimeException failure){socket.close();throw failure;}
    }
    public synchronized List<StartServer> forWorkspace(int workspace){return listeners.values().stream().filter(s->engine.sessionInfo(s.getHostId()).path("hostExamId").asInt()>0)
        .filter(s->engine.store().tx(c->ExamStore.one(c,"SELECT WorkspaceID FROM ExamSessions WHERE HostExamID=?",s.getHostId())).path("WorkspaceID").asInt()==workspace).sorted(Comparator.comparingInt(StartServer::getHostId).reversed()).toList();}
    public synchronized void stopListener(WorkspaceAuthority.Admin admin,int host)throws java.io.IOException{engine.disableListener(admin,host);var server=listeners.remove(host);if(server!=null)server.close();}
    public List<String> recoveryErrors(){return List.copyOf(recoveryErrors);}
    public synchronized void close(){for(StartServer s:listeners.values())try{s.close();}catch(Exception ignored){}listeners.clear();engine.close();}
}

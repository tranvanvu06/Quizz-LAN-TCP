package services;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import exam.*;
import quizz.protocol.*;
import static quizz.protocol.Protocol.*;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** JSON v2 only. One reader and one bounded, serialized writer per socket. No Object Streams. */
public final class StartServer implements AutoCloseable {
    private final ExamEngine engine;private final ServerSocket listener;private final int hostId;
    private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
    private final ExecutorService workers=new ThreadPoolExecutor(0,readerLimit(),30,TimeUnit.SECONDS,new SynchronousQueue<>(),r->{Thread t=new Thread(r,"quizz-socket-reader");t.setDaemon(true);return t;});
    private final Thread acceptThread;
    /** Per-listener concurrent socket readers; default remains 64. */
    static int readerLimit() {
        String value=System.getProperty("quizz.socket.maxReaders","64");
        try {
            int limit=Integer.parseInt(value);
            if(limit>=1 && limit<=64)return limit;
        }catch(NumberFormatException ignored){}
        throw new IllegalArgumentException("quizz.socket.maxReaders must be an integer between 1 and 64");
    }
    public StartServer(ExamEngine engine,ServerSocket listener,int hostId) {
        this.engine=engine;this.listener=listener;this.hostId=hostId;
        acceptThread=new Thread(this::accept,"quizz-accept-"+listener.getLocalPort());acceptThread.setDaemon(true);
    }
    public void startAccepting(){acceptThread.start();}
    private void accept() {
        while(!listener.isClosed())try {
            Socket socket=listener.accept();socket.setSoTimeout(15000);socket.setTcpNoDelay(true);
            sockets.add(socket);
            try{workers.execute(()->serve(socket));}catch(RejectedExecutionException full){sockets.remove(socket);socket.close();}
        }catch(IOException stopped){if(!listener.isClosed())System.err.println("Exam listener unavailable.");break;}
    }
    private void serve(Socket socket) {
        WirePeer wire=null;ExamEngine.Peer peer=null;
        try {
            wire=new WirePeer(socket);peer=new ExamEngine.Peer(hostId,socket.getInetAddress().getHostAddress(),wire);wire.start();
            while(!socket.isClosed()) {
                Message request=wire.connection.read();if(!REQUESTS.contains(request.type()))throw new Fault("BAD_SCHEMA");
                ObjectNode response=object();
                try {
                    ObjectNode data=engine.handle(peer,request);response.put("ok",true).set("data",data);
                    if(request.type().equals("AUTH"))socket.setSoTimeout((int)engine.timeoutMillis()+1000);
                }catch(Fault failure){response.put("ok",false).put("errorCode",failure.code).put("message",Errors.message(failure.code));}
                response.put("serverNow",engine.now());var sent=wire.send(Protocol.response(request.requestId(),response));
                if(request.type().equals("GOODBYE")){try{sent.get(500,TimeUnit.MILLISECONDS);}catch(Exception ignored){}break;}
            }
        }catch(EOFException|SocketException|SocketTimeoutException disconnected){
            // Heartbeat is observational: do not infer intentional exit.
        }catch(Exception malformed){System.err.println("Exam socket ended: "+malformed.getClass().getSimpleName());}
        finally {
            if(peer!=null)try{engine.disconnect(peer,"SOCKET_CLOSED");}catch(Exception unavailable){System.err.println("Disconnect persistence pending; restart reconciliation will mark offline.");}
            if(wire!=null)wire.close();try{socket.close();}catch(IOException ignored){}sockets.remove(socket);
        }
    }
    private static final class WirePeer implements ExamEngine.Transport {
        final Socket socket;final FramedConnection connection;final BlockingQueue<Outgoing> outbound=new ArrayBlockingQueue<>(8);
        private record Outgoing(Message message,CompletableFuture<Void> sent){}
        final AtomicBoolean closed=new AtomicBoolean();Thread writer;
        WirePeer(Socket socket)throws IOException{this.socket=socket;connection=new FramedConnection(socket.getInputStream(),socket.getOutputStream());}
        void start(){writer=new Thread(()->{try{while(!closed.get()){Outgoing item=outbound.take();connection.write(item.message());item.sent().complete(null);}}catch(Exception stopped){}finally{close();}},"quizz-socket-writer");writer.setDaemon(true);writer.start();}
        CompletableFuture<Void> send(Message message){var sent=new CompletableFuture<Void>();if(closed.get() || !outbound.offer(new Outgoing(message,sent))){sent.completeExceptionally(new IOException("Connection closed"));close();}return sent;}
        public void event(ObjectNode data){send(Protocol.event(data));}
        public void close(){if(closed.compareAndSet(false,true)){try{socket.close();}catch(IOException ignored){}if(writer!=null)writer.interrupt();}}
    }
    public int getHostId(){return hostId;}
    public int getPort(){return listener.getLocalPort();}
    public int getActiveConnectionCount(){return sockets.size();}
    public boolean isClosed(){return listener.isClosed();}
    public void shutdownServer()throws IOException{close();}
    public void close()throws IOException{listener.close();for(Socket s:sockets)try{s.close();}catch(IOException ignored){}workers.shutdownNow();}
    public static String getIPAddress(){return utils.LanAddresses.candidates().stream().findFirst().map(v->v.split(" ")[0]).orElse("127.0.0.1");}
}

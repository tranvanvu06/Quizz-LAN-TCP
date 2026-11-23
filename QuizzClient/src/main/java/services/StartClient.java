package services;

import static quizz.protocol.Protocol.*;
import quizz.protocol.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

/** v2 RPC + asynchronous events, a single reader and serialized writes. No grading or answer key at Client. */
public final class StartClient implements AutoCloseable {
    public static final class RemoteFailure extends IOException {
        public final String code;public RemoteFailure(String code){super(Errors.message(code));this.code=code;}
    }
    private record Pending(CompletableFuture<ObjectNode> future,long sent){}
    private final Socket socket=new Socket();private FramedConnection wire;
    private final ConcurrentMap<String,Pending> requests=new ConcurrentHashMap<>();
    private final ExecutorService writer=Executors.newSingleThreadExecutor(daemon("quizz-client-writer"));
    private final ExecutorService changes=Executors.newSingleThreadExecutor(daemon("quizz-answer-outbox"));
    private final ScheduledExecutorService scheduler=Executors.newSingleThreadScheduledExecutor(daemon("quizz-client-heartbeat"));
    private final CompletableFuture<ObjectNode> ready=new CompletableFuture<>();
    private final List<Consumer<ObjectNode>> stateListeners=new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> statusListeners=new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed=new AtomicBoolean();private final AtomicInteger saving=new AtomicInteger();
    private volatile ObjectNode state;private volatile String token,connectionId;private volatile WindowJournal journal;
    private final AtomicLong localSequence=new AtomicLong();
    private final ConcurrentMap<Integer,Long> dirtyQuestions=new ConcurrentHashMap<>();
    private final AtomicBoolean flushingEvents=new AtomicBoolean();public final ServerClock clock=new ServerClock();
    public StartClient(String student,String password,String host,int port,Integer expectedHostId) {
        Thread connection=new Thread(()->{
            try {
                socket.connect(new InetSocketAddress(host,port),5000);socket.setTcpNoDelay(true);
                wire=new FramedConnection(socket.getInputStream(),socket.getOutputStream());
                Thread reader=new Thread(this::read,"quizz-client-reader");reader.setDaemon(true);reader.start();
                ObjectNode hello=request("HELLO",object()).get(10,TimeUnit.SECONDS);int actual=hello.path("hostExamId").asInt();
                if(expectedHostId!=null && expectedHostId!=actual)throw new RemoteFailure("HOST_MISMATCH");
                ObjectNode login=request("AUTH",object().put("hostExamId",actual).put("studentId",student).put("password",password)).get(15,TimeUnit.SECONDS);
                token=login.path("sessionToken").asText();connectionId=login.path("connectionId").asText();login.remove("sessionToken");
                journal=new WindowJournal(student,actual);setState(login);ready.complete(login.deepCopy());flushEvents();
                scheduler.scheduleWithFixedDelay(()->{
                    if(closed.get() || state==null)return;
                    request("HEARTBEAT",identity()).whenComplete((data,failure)->{if(failure!=null)failed(failure);else{setState(data);flushEvents();}});
                },5,5,TimeUnit.SECONDS);
            }catch(Exception failure){failed(unwrap(failure));}
        },"quizz-client-connect");connection.setDaemon(true);connection.start();
    }
    private static ThreadFactory daemon(String name){return r->{Thread t=new Thread(r,name);t.setDaemon(true);return t;};}
    public CompletableFuture<ObjectNode> whenReady(){return ready;}
    public ObjectNode state(){return state==null?null:state.deepCopy();}
    public String connectionId(){return connectionId;}
    public boolean online(){return !closed.get() && token!=null;}
    public int pendingSaves(){return saving.get();}
    public void onState(Consumer<ObjectNode> listener){stateListeners.add(listener);if(state!=null)listener.accept(state());}
    public void removeStateListener(Consumer<ObjectNode> listener){stateListeners.remove(listener);}
    public void onStatus(Consumer<String> listener){statusListeners.add(listener);}
    private void status(String message){for(var listener:statusListeners)try{listener.accept(message);}catch(Exception ignored){}}
    private synchronized void setState(ObjectNode value){
        if(state!=null && value.path("attemptId").asLong()==state.path("attemptId").asLong()
            && (value.path("revision").asLong()<state.path("revision").asLong() || (!state.path("attemptState").asText().equals("ACTIVE") && value.path("attemptState").asText().equals("ACTIVE"))))return;
        state=value.deepCopy();for(var listener:stateListeners)try{listener.accept(state());}catch(Exception ignored){}}
    private void read() {
        try {while(!closed.get()) {
            Message message=wire.read();
            if(message.type().equals("RESPONSE")) {
                Pending pending=requests.remove(message.requestId());if(pending==null)continue;
                var p=message.payload();
                if(!p.path("ok").isBoolean() || !p.path("serverNow").isIntegralNumber())throw new Fault("BAD_SCHEMA");
                clock.sync(p.path("serverNow").asLong(),pending.sent,System.nanoTime());
                if(p.path("ok").asBoolean()){if(!p.path("data").isObject())throw new Fault("BAD_SCHEMA");pending.future.complete((ObjectNode)p.get("data"));}
                else pending.future.completeExceptionally(new RemoteFailure(text(p,"errorCode",40)));
            } else if(message.type().equals("EVENT")) {
                String type=message.payload().path("event").asText();
                if(type.equals("STATE"))setState((ObjectNode)message.payload().path("state"));
                else if(type.equals("SUSPENDED")){ObjectNode current=state();if(current!=null){current.put("attemptState","SUSPENDED").put("suspensionReason",message.payload().path("reason").asText());setState(current);}status(Errors.message("SUSPENDED"));}
                else throw new Fault("BAD_SCHEMA");
            }else throw new Fault("BAD_SCHEMA");
        }}catch(Exception failure){failed(failure);}
    }
    public CompletableFuture<ObjectNode> request(String type,ObjectNode payload){return request(type,UUID.randomUUID().toString(),payload);}
    public CompletableFuture<ObjectNode> request(String type,String id,ObjectNode payload) {
        CompletableFuture<ObjectNode> future=new CompletableFuture<>();if(closed.get())return CompletableFuture.failedFuture(new IOException("Mất kết nối. Chỉ đáp án đã nhận ACK được khôi phục."));
        Pending pending=new Pending(future,System.nanoTime());if(requests.putIfAbsent(id,pending)!=null)return CompletableFuture.failedFuture(new IOException("Request already pending"));
        try {writer.execute(()->{try{wire.write(Protocol.request(type,id,token,payload));}catch(Exception failure){future.completeExceptionally(failure);failed(failure);}});}
        catch(RejectedExecutionException stopped){future.completeExceptionally(stopped);}
        future.orTimeout(8,TimeUnit.SECONDS).whenComplete((v,e)->requests.remove(id,pending));return future;
    }
    private ObjectNode identity(){return object().put("attemptId",state.path("attemptId").asLong());}
    public CompletableFuture<ObjectNode> refresh(){return request("STATE",identity()).thenApply(value->{setState(value);return value;});}
    public CompletableFuture<ObjectNode> saveChoice(int question,Integer answer) {
        long sequence=localSequence.incrementAndGet();dirtyQuestions.put(question,sequence);
        saving.incrementAndGet();status("Đang lưu ("+saving.get()+")");CompletableFuture<ObjectNode> result=new CompletableFuture<>();
        try{changes.execute(()->{
            try {
                ObjectNode p=identity().put("revision",state.path("revision").asLong()+1).put("questionId",question);if(answer==null)p.putNull("answerId");else p.put("answerId",answer);
                String id=UUID.randomUUID().toString();ObjectNode accepted=null;
                for(int retry=0;retry<2;retry++)try{accepted=request("SAVE_ANSWER",id,p).get(10,TimeUnit.SECONDS);break;}catch(ExecutionException failure){if(!(unwrap(failure) instanceof TimeoutException) || retry==1)throw failure;}
                ObjectNode canonical=(ObjectNode)accepted.path("state");setState(canonical);dirtyQuestions.remove(question,sequence);result.complete(canonical.deepCopy());
            }catch(Exception failure){result.completeExceptionally(unwrap(failure));status("Chưa gửi/lưu được; chỉ dữ liệu Server xác nhận mới được tính.");}
            finally{if(saving.decrementAndGet()==0 && !result.isCompletedExceptionally())status("Đã lưu — Server đã xác nhận");}
        });}catch(RejectedExecutionException stopped){saving.decrementAndGet();result.completeExceptionally(stopped);}
        return result;
    }
    /** Barrier: all earlier answer changes must be ACKed before manual submission. */
    public CompletableFuture<ObjectNode> submit() {
        CompletableFuture<ObjectNode> result=new CompletableFuture<>();
        try{changes.execute(()->{try {if(!dirtyQuestions.isEmpty())throw new IOException("Còn đáp án chưa được Server xác nhận. Chọn lại để gửi hoặc khôi phục trạng thái trước khi nộp.");ObjectNode value=request("SUBMIT",identity()).get(10,TimeUnit.SECONDS);setState(value);result.complete(value);}catch(Exception failure){result.completeExceptionally(unwrap(failure));}});}catch(RejectedExecutionException stopped){result.completeExceptionally(stopped);}return result;
    }
    public void recordWindow(Collection<String> observations) {
        if(journal==null)return;
        try{journal.add(observations,System.currentTimeMillis());if(online())flushEvents();}
        catch(Exception failure){status("Không lưu được nhật ký cửa sổ cục bộ. Báo giám thị.");}
    }
    public CompletableFuture<Void> flushEvents() {
        if(!online() || journal==null || !flushingEvents.compareAndSet(false,true))return CompletableFuture.completedFuture(null);
        return CompletableFuture.runAsync(()->{
            try{for(ObjectNode event:journal.pending()) {event.put("attemptId",state.path("attemptId").asLong());request("WINDOW_EVENT",event).get(10,TimeUnit.SECONDS);journal.acknowledge(event.path("eventId").asText());}}
            catch(Exception failure){status("Nhật ký cửa sổ chưa gửi được; sẽ gửi sau xác thực lại.");}
            finally{flushingEvents.set(false);}
        });
    }
    public CompletableFuture<Void> leaveGracefully() {
        CompletableFuture<Void> result=new CompletableFuture<>();
        try{changes.execute(()->flushEvents().orTimeout(2,TimeUnit.SECONDS).handle((v,e)->null)
            .thenCompose(v->online()?request("GOODBYE",identity()).handle((a,b)->null):CompletableFuture.completedFuture(null)).orTimeout(3,TimeUnit.SECONDS)
            .whenComplete((v,e)->{close();result.complete(null);}));}
        catch(RejectedExecutionException stopped){close();result.complete(null);}return result.orTimeout(4,TimeUnit.SECONDS).exceptionally(e->{close();return null;});
    }
    private static Throwable unwrap(Throwable failure){while((failure instanceof ExecutionException || failure instanceof CompletionException) && failure.getCause()!=null)failure=failure.getCause();return failure;}
    private void failed(Throwable failure) {
        Throwable cause=unwrap(failure);ready.completeExceptionally(cause instanceof RemoteFailure?cause:new IOException(connectionMessage(cause)));
        if(!closed.get())status(connectionMessage(cause));close();
    }
    private static String connectionMessage(Throwable cause) {
        if(cause instanceof RemoteFailure)return cause.getMessage();
        if(cause instanceof ConnectException)return "Chưa kết nối được Server. Kiểm tra IP/cổng và ca đã mở cổng.";
        if(cause instanceof UnknownHostException)return "Địa chỉ Server không hợp lệ.";
        return "Mất liên lạc/chưa nhận ACK. Đáp án đã được Server xác nhận vẫn còn; thời gian tiếp tục chạy. Xác thực lại đúng ca để khôi phục.";
    }
    public void close() {
        if(!closed.compareAndSet(false,true))return;
        token=null;try{socket.close();}catch(IOException ignored){}
        requests.forEach((id,p)->p.future.completeExceptionally(new IOException("Connection closed")));requests.clear();
        scheduler.shutdownNow();writer.shutdownNow();changes.shutdown();
    }
}

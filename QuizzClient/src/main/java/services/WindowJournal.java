package services;

import java.nio.file.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.io.*;
import com.fasterxml.jackson.databind.node.*;
import quizz.protocol.Protocol;

/** Disk outbox stores observations/claimed Client timestamps only: never passwords, session tokens or keys. */
public final class WindowJournal {
    private final Path file,lock;
    private static final java.util.concurrent.ConcurrentMap<Path,Object> JVM_LOCKS=new java.util.concurrent.ConcurrentHashMap<>();
    public WindowJournal(String student,int host)throws Exception {
        Path directory=Path.of(System.getProperty("quizz.client.dataDir",Path.of(System.getProperty("user.home"),".local","share","Quizz").toString()));
        Files.createDirectories(directory);privateMode(directory,true);
        String name=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((student+":"+host).getBytes(StandardCharsets.UTF_8)));
        file=directory.resolve(name+".events.json");lock=directory.resolve(name+".lock");
    }
    @FunctionalInterface private interface Operation<T>{T run(ArrayNode entries)throws Exception;}
    private synchronized <T>T locked(Operation<T> operation)throws Exception {
        synchronized(JVM_LOCKS.computeIfAbsent(lock,k->new Object())) {
        try(var channel=FileChannel.open(lock,StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lease=channel.lock()) {
            privateMode(lock,false);ArrayNode entries;
            if(Files.exists(file)){if(Files.size(file)>1024*1024)throw new IOException("Event journal too large");var parsed=Protocol.JSON.readTree(Files.readAllBytes(file));if(!parsed.isArray())throw new IOException("Invalid event journal");entries=(ArrayNode)parsed;}
            else entries=Protocol.JSON.createArrayNode();return operation.run(entries);
        }}
    }
    public void add(Collection<String> observations,long clientAt)throws Exception {
        locked(entries->{if(entries.size()>=1000)throw new IOException("Event queue full; contact invigilator");
            ObjectNode event=Protocol.object().put("eventId",UUID.randomUUID().toString()).put("clientAt",clientAt);ArrayNode flags=event.putArray("observations");new LinkedHashSet<>(observations).forEach(flags::add);entries.add(event);write(entries);return null;});
    }
    public List<ObjectNode> pending()throws Exception{return locked(entries->{List<ObjectNode> result=new ArrayList<>();for(var e:entries)result.add((ObjectNode)e.deepCopy());return result;});}
    public void acknowledge(String id)throws Exception{locked(entries->{for(int i=entries.size()-1;i>=0;i--)if(entries.get(i).path("eventId").asText().equals(id))entries.remove(i);write(entries);return null;});}
    private void write(ArrayNode entries)throws Exception {
        Path temp=Files.createTempFile(file.getParent(),"events-",".tmp");privateMode(temp,false);
        try {Files.write(temp,Protocol.JSON.writeValueAsBytes(entries));try(var channel=FileChannel.open(temp,StandardOpenOption.WRITE)){channel.force(true);}
            try{Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException unsupported){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    private static void privateMode(Path path,boolean directory)throws IOException{try{Files.setPosixFilePermissions(path,java.nio.file.attribute.PosixFilePermissions.fromString(directory?"rwx------":"rw-------"));}catch(UnsupportedOperationException windows){/* Desktop OS ACLs apply. */}}
}

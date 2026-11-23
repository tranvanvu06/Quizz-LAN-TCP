package quizz.protocol;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;

/** Exactly one caller reads; all writes are serialized across requests and asynchronous events. */
public final class FramedConnection implements AutoCloseable {
    private final DataInputStream input;private final DataOutputStream output;
    public FramedConnection(InputStream input,OutputStream output){this.input=new DataInputStream(input);this.output=new DataOutputStream(output);}
    public Protocol.Message read()throws IOException {
        int length=input.readInt();if(length<1 || length>Protocol.MAX_FRAME)throw new Protocol.Fault("BAD_LENGTH");
        byte[] bytes=new byte[length];input.readFully(bytes);
        try {StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes));}
        catch(CharacterCodingException e){throw new Protocol.Fault("BAD_UTF8");}
        return Protocol.decode(bytes);
    }
    public synchronized void write(Protocol.Message message)throws IOException {
        byte[] bytes=Protocol.encode(message);if(bytes.length<1 || bytes.length>Protocol.MAX_FRAME)throw new Protocol.Fault("BAD_LENGTH");
        output.writeInt(bytes.length);output.write(bytes);output.flush();
    }
    public void close()throws IOException{try{input.close();}finally{output.close();}}
}

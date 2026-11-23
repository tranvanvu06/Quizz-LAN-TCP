package quizz.protocol;

import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Wire contract shared by both applications. Never serializes domain models. */
public final class Protocol {
    public static final int VERSION=2, MAX_FRAME=1024*1024;
    public static final ObjectMapper JSON=new ObjectMapper(JsonFactory.builder()
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(16).maxStringLength(65536).maxNumberLength(20).build())
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build()).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    public static final Set<String> REQUESTS=Set.of("HELLO","AUTH","STATE","SAVE_ANSWER","SUBMIT","HEARTBEAT","WINDOW_EVENT","GOODBYE");
    private Protocol() { }
    public record Message(int protocolVersion,String type,String requestId,String sessionToken,ObjectNode payload) {
        @Override public String toString(){return "Message[type="+type+", credentials/payload redacted]";}
    }
    public static Message request(String type,String id,String token,ObjectNode payload){return new Message(VERSION,type,id,token,payload);}
    public static Message response(String requestId,ObjectNode payload){return request("RESPONSE",requestId,null,payload);}
    public static Message event(ObjectNode payload){return request("EVENT",null,null,payload);}
    public static ObjectNode object(){return JSON.createObjectNode();}
    public static void exact(JsonNode node,String...keys) {
        if(node==null || !node.isObject())throw new Fault("BAD_SCHEMA");
        Set<String> expected=Set.of(keys),actual=new HashSet<>();node.fieldNames().forEachRemaining(actual::add);
        if(!actual.equals(expected))throw new Fault("BAD_SCHEMA");
    }
    public static String text(JsonNode node,String key,int max) {
        var value=node.get(key);if(value==null || !value.isTextual() || value.textValue().isBlank() || value.textValue().length()>max)throw new Fault("BAD_SCHEMA");return value.textValue();
    }
    public static long number(JsonNode node,String key,long min,long max) {
        var value=node.get(key);if(value==null || !value.isIntegralNumber() || !value.canConvertToLong() || value.longValue()<min || value.longValue()>max)throw new Fault("BAD_SCHEMA");return value.longValue();
    }
    public static String uuid(JsonNode node,String key) {
        try{String value=text(node,key,36);if(!UUID.fromString(value).toString().equals(value))throw new Fault("BAD_SCHEMA");return value;}catch(IllegalArgumentException failure){throw new Fault("BAD_SCHEMA");}
    }
    public static Message decode(byte[] bytes) throws java.io.IOException {
        try {
            JsonNode node=JSON.readTree(bytes);exact(node,"protocolVersion","type","requestId","sessionToken","payload");
            int version=(int)number(node,"protocolVersion",0,999);if(version!=VERSION)throw new Fault("VERSION_MISMATCH");
            String type=text(node,"type",32);if(!REQUESTS.contains(type) && !Set.of("RESPONSE","EVENT").contains(type))throw new Fault("UNKNOWN_TYPE");
            String id=node.get("requestId").isNull()?null:uuid(node,"requestId");
            if((id==null)!=type.equals("EVENT"))throw new Fault("BAD_SCHEMA");
            String token=node.get("sessionToken").isNull()?null:text(node,"sessionToken",128);
            if(token!=null && !token.matches("[A-Za-z0-9_-]{43}"))throw new Fault("BAD_SCHEMA");
            if(!node.get("payload").isObject())throw new Fault("BAD_SCHEMA");
            return new Message(version,type,id,token,(ObjectNode)node.get("payload"));
        }catch(Fault e){throw e;}catch(Exception e){throw new Fault("BAD_JSON");}
    }
    public static byte[] encode(Message message)throws java.io.IOException{return JSON.writeValueAsBytes(message);}
    public static final class Fault extends RuntimeException {
        public final String code;
        public Fault(String code){super(code);this.code=code;}
    }
}

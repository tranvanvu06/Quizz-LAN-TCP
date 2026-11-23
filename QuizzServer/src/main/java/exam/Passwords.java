package exam;

import java.nio.charset.StandardCharsets;
import org.mindrot.jbcrypt.BCrypt;
import quizz.protocol.Protocol;

public final class Passwords {
    private static final String DUMMY=BCrypt.hashpw(java.util.UUID.randomUUID().toString(),BCrypt.gensalt(10));
    private Passwords(){}
    public static String hash(String password){validate(password);return BCrypt.hashpw(password,BCrypt.gensalt(10));}
    public static boolean verify(String password,String hash) {
        if(password==null || password.indexOf('\0')>=0 || password.getBytes(StandardCharsets.UTF_8).length>72)return false;
        try {return BCrypt.checkpw(password,hash==null?DUMMY:hash) && hash!=null;}catch(IllegalArgumentException invalid){return false;}
    }
    private static void validate(String password){if(password==null || password.length()<8 || password.getBytes(StandardCharsets.UTF_8).length>72 || password.indexOf('\0')>=0)throw new Protocol.Fault("INVALID_PASSWORD");}
}

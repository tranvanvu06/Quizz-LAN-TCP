package exam;

import java.util.*;
import utils.SQLUtils;
import quizz.protocol.Protocol;

/** Local GUI capability, minted only after verifying the existing workspace PIN. Never accepted on TCP. */
public final class WorkspaceAuthority {
    private static final Set<Admin> UNLOCKED=java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final class Admin {
        public final int workspaceId;private final String name;private final String unlockId=UUID.randomUUID().toString();
        private Admin(int id,String name){workspaceId=id;this.name=name;}
        public String actor(){return "Giám thị "+name+" / workspace #"+workspaceId+" / "+unlockId;}
    }
    private WorkspaceAuthority(){}
    public static Admin unlock(int workspace,String pin,String name) {
        if(name==null || name.isBlank() || name.length()>48)throw new Protocol.Fault("PROCTOR_NAME_REQUIRED");
        try(var c=SQLUtils.getDataSource().getConnection()) {
            var row=ExamStore.one(c,"SELECT Pin FROM Workspaces WHERE WorkspaceID=? AND Archived=0",workspace);
            if(!Objects.equals(row.path("Pin").asText(),pin))throw new Protocol.Fault("FORBIDDEN");
            Admin admin=new Admin(workspace,name.strip());UNLOCKED.add(admin);return admin;
        }catch(Protocol.Fault failure){throw failure;}catch(Exception failure){throw new Protocol.Fault("DB_UNAVAILABLE");}
    }
    public static void require(Admin admin,int workspace){if(admin==null || admin.workspaceId!=workspace || !UNLOCKED.contains(admin))throw new Protocol.Fault("FORBIDDEN");}
    public static void lock(Admin admin){UNLOCKED.remove(admin);}
}

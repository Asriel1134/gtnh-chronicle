package dev.chronicle;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Local pseudonymous reconnect hints. Never write server address, save path, raw
 * player UUID or key to a journal. An endpoint/save alias is not a trusted world ID:
 * a server reset, proxy, save replacement, or another instance can change identity.
 * Old logs have no scope and are intentionally not auto merged. */
final class WorldScopes {
    static final String KEY_FILE=".workspace-scope.key";
    private static final SecureRandom RANDOM=new SecureRandom();
    private static File cachedDirectory;
    private static byte[] cachedKey;
    private WorldScopes(){}
    static synchronized Map<String,Object> describe(File root,Object mc,Object localPlayer){
        byte[] key=key(root);
        if(key==null)return unknown(null);
        String workspace=tag(key,"chronicle-installation-v1");
        UUID player=Game.uuid(localPlayer);
        if(player==null)return unknown(workspace);
        Object integrated=Game.call(mc,Game.n("func_71387_A","isIntegratedServerRunning"));
        if(Boolean.TRUE.equals(integrated)){
            Object server=Game.call(mc,Game.n("func_71401_C","getIntegratedServer"));
            Object folder=Game.call(server,Game.n("func_71270_I","getFolderName"));
            if(folder instanceof String&&!((String)folder).trim().isEmpty()&&((String)folder).length()<=512)
                return describeAlias(key,workspace,"integrated_save_alias",(String)folder,player);
            return unknown(workspace);
        }
        // Minecraft's current ServerData is the user's selected connection destination.
        // No DNS resolution, packet inspection, network address lookup, or server traffic.
        Object server=Game.call(mc,Game.n("func_147104_D","getCurrentServerData"));
        Object address=Game.field(server,"field_78845_b","serverIP");
        if(address instanceof String&&!((String)address).trim().isEmpty()&&((String)address).length()<=512)
            return describeAlias(key,workspace,"multiplayer_alias",((String)address).trim().toLowerCase(Locale.ROOT),player);
        return unknown(workspace);
    }
    private static Map<String,Object> describeAlias(byte[] key,String workspace,String kind,String alias,UUID player){
        // Domain-separated HMAC hides a low-entropy server address (unlike a public hash).
        return Game.data("workspace_id",workspace,"world_scope_id",tag(key,kind+"\0"+alias+"\0"+player),
            "world_scope_kind",kind,"world_scope_confidence","connection_alias_only");
    }
    private static Map<String,Object> unknown(String workspace){
        Map<String,Object>d=Game.data("world_scope_kind","unknown","world_scope_confidence","unknown");
        if(workspace!=null)d.put("workspace_id",workspace);
        return d;
    }
    static String tag(byte[] key,String value){
        try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));
            byte[] out=mac.doFinal(value.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder(32);
            for(int i=0;i<16;i++){int n=out[i]&255;b.append(Character.forDigit(n>>>4,16)).append(Character.forDigit(n&15,16));}
            return b.toString();
        }catch(GeneralSecurityException unavailable){throw new IllegalStateException(unavailable);}
    }
    private static byte[] key(File root){
        if(root==null)return null;File canonical;
        try{canonical=root.getCanonicalFile();if(canonical.equals(cachedDirectory))return cachedKey;}
        catch(IOException|SecurityException unavailable){return null;}
        cachedDirectory=canonical;cachedKey=null;
        try{
            Path dir=canonical.toPath().resolve("gtnh-chronicle");
            Files.createDirectories(dir);Path file=dir.resolve(KEY_FILE);
            if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS)){
                byte[] fresh=new byte[32];RANDOM.nextBytes(fresh);
                try{Files.write(file,fresh,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);}
                catch(FileAlreadyExistsException race){/* another local writer won */}
            }
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)!=32)return null;
            try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
                byte[] read=new byte[32];new DataInputStream(in).readFully(read);if(in.read()!=-1)return null;cachedKey=read;return read;
            }
        }catch(IOException|RuntimeException unavailable){return null;}
    }
}

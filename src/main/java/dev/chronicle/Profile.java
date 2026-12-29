package dev.chronicle;
import java.util.*;
/** Only public versions of a small allowlist; no full mod list, usernames or filesystem paths. */
final class Profile {
 static Map<String,Object> data(){
   Map<String,Object> versions=new LinkedHashMap<String,Object>();
   try{
     Object loader=Game.call(Game.cls("cpw.mods.fml.common.Loader"),new String[]{"instance"});
     Object db=Game.call(loader,new String[]{"getIndexedModList"});
     if(db instanceof Map)for(String k:new String[]{"Forge","FML","gregtech","betterquesting","lwjgl3ify","replaymod","angelica","dreamcraft","gtnhlib"}){
       Object container=((Map<?,?>)db).get(k);if(container==null)continue;
       Object v=Game.call(container,new String[]{"getVersion"});
       if(v instanceof String && ((String)v).length()<=80) versions.put(k,v);
     }
   }catch(RuntimeException|LinkageError ignored){}
   return Json.obj("capture","local_client","mode","automatic","recorder_version",Journal.VERSION,"target_pack","GTNH 2.9.3","detected_mod_versions",versions);
 }
}

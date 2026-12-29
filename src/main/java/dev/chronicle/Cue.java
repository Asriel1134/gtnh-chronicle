package dev.chronicle;
import java.util.*;
/** Spreadsheet-safe CSV (neutralize even localized names supplied by servers). */
final class Cue {
  static final String HEAD="seq,type,utc_ms,session_ms,replay_file,replay_ms,clock_method,dim,x,y,z,label,evidence";
  static String csv(Object... fields){
    StringBuilder b=new StringBuilder();
    for(int i=0;i<fields.length;i++){if(i>0)b.append(',');Object o=fields[i];String s=o==null?"":String.valueOf(o);
      s=s.replace('\r',' ').replace('\n',' ').replace('\t',' ');
      if(o instanceof String && s.trim().matches("^[=+\\-@].*"))s="'"+s;
      b.append('"').append(s.replace("\"","\"\"")).append('"');
    }return b.toString();
  }
  static Object get(Map<String,Object> m,String... keys){
    if(m!=null)for(String k:keys){Object v=m.get(k);if(v!=null)return v;}return null;
  }
  static String row(Map<String,Object> m,String type,Map<String,Object> d,Map<String,Object> p,Map<String,Object> r){
    if(type.equals("route_sample")||type.equals("quest_baseline")||type.equals("inventory_baseline")||type.equals("session_end"))return null;
    return csv(m.get("seq"),type,m.get("utc_ms"),m.get("session_ms"),get(r,"replay_file"),get(r,"replay_ms"),get(r,"method"),
      get(p,"dim"),get(p,"x"),get(p,"y"),get(p,"z"),get(d,"title","display_name","machine_name","container_name","biome_name","name","item","registry","block","id","kind","quest_id"),get(d,"evidence","source"));
  }
}

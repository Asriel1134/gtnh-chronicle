package dev.chronicle;
import java.nio.file.*;
import java.util.*;
/** Synthetic capture fixture, fed to the same asynchronous writer/loaders as the release. No private data. */
public final class StudioJourney {
 public static void main(String[] args) throws Exception {
  Journal j=new Journal(Paths.get(args[0]).resolve("gtnh-chronicle/sessions"));
  Map<String,Object> p=Json.obj("x",3.5,"y",65,"z",4.5,"dim",0);
  Map<String,Object> machine=Json.obj("block_x",3,"block_y",65,"block_z",3,"block_dim",0,"machine_name","演示蒸汽锻造锤","machine_meta_id",112);
  Map<String,Object> replay=Json.obj("recording",true,"replay_file","synthetic.mcpr","method","replaymod_last_packet","replay_ms",1200);
  j.append("session_start",Json.obj("scope","synthetic_test"),p,replay);
  j.append("machine_gui_open_observed",machine,p,replay);
  Map<String,Object> snapshot=new LinkedHashMap<>(machine);
  snapshot.put("changes",Collections.singletonList(Json.obj("slot",2,"role","output","before",null,"after",Json.obj("item","fixture:plate","display_name","演示铁板","count",2))));
  replay.put("replay_ms",2500);j.append("machine_slot_delta_observed",snapshot,p,replay);
  replay.put("replay_ms",3200);j.append("inventory_delta_observed",Json.obj("item","fixture:plate","display_name","演示铁板","count",2,"before_count",0,"delta",2),p,replay);
  j.append("bookmark",Json.obj("kind","manual"),p,replay);j.append("session_end",Json.obj("cause","fixture"),p,Json.obj("method","unlinked","recording",false));
  j.close("fixture");if(!j.await(5000)||j.failed)throw new AssertionError("Writer did not finalize");System.out.println(j.folder);
 }
}

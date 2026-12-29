package dev.chronicle;
import java.util.*;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.world.chunk.*;
public class TravelAdapterCheck {
 static int assertions;
 static void check(boolean ok,String reason){assertions++;if(!ok)throw new AssertionError(reason);}
 public static class Player {public double field_70165_t=-0.001,field_70161_v=-0.001,field_70163_u=64;public int field_71093_bK=0;}
 public static class World {public ChunkProviderClient provider=new ChunkProviderClient();public ChunkProviderClient func_72863_F(){return provider;}public Object getBiomeGenForCoords(int x,int z){throw new AssertionError("world fallback must never be called");}}
 static List<Map<String,Object>> events=new ArrayList<>();static Sink sink=(t,d)->{if(!t.equals("biome_observed"))throw new AssertionError(t);events.add(d);};
 static long tick;
 static void sample(Player p,World w){tick+=10;Travel.sampleBiome(p,w,tick,sink);}
 static int lastId(){return ((Number)events.get(events.size()-1).get("biome_id")).intValue();}
 public static void main(String[] args){
  Travel.reset();Player p=new Player();World w=new World();
  sample(p,w);sample(p,w);check(events.isEmpty(),"EmptyChunk does not yield false Ocean");
  ExtendedBiomeChunk e=new ExtendedBiomeChunk(-1,-1,65535);w.provider.put(e);
  for(int i=0;i<12;i++)sample(p,w);check(events.isEmpty(),"EndlessIDs unknown sentinel may persist for many samples; no Ocean");
  e.biomeIds[255]=(short)205;sample(p,w);check(events.isEmpty(),"first real sample pending");sample(p,w);check(lastId()==205&&events.size()==1,"same-position late Jade Cliffs load correct");
  check(events.get(0).get("block_x").equals(-1)&&events.get(0).get("chunk_x").equals(-1),"raw negative position rather than rounded zero");
  sample(p,w);check(events.size()==1,"per-dimension first-observation dedup");
  e.biomeIds[255]=(short)0;sample(p,w);e.biomeIds[255]=(short)65535;sample(p,w);e.biomeIds[255]=0;sample(p,w);check(events.size()==1,"unready gap resets pending Ocean");sample(p,w);check(events.size()==2&&lastId()==0,"stable actual Ocean valid biome id zero");
  e.biomeIds[255]=500;sample(p,w);w.provider.exists=false;sample(p,w);w.provider.exists=true;sample(p,w);check(events.size()==2,"missing provider entry resets stability");sample(p,w);check(lastId()==500&&events.size()==3,"extended 16-bit ID preserved");
  e.biomeIds[255]=777;sample(p,w);sample(p,w);check(events.size()==3,"unregistered id fallback rejected");
  e.biomeIds[255]=6;e.field_76636_d=false;sample(p,w);sample(p,w);check(events.size()==3,"unloaded chunk not recorded");e.field_76636_d=true;sample(p,w);e.field_76647_h=-2;sample(p,w);check(events.size()==3,"wrong-coordinate chunk rejected");e.field_76647_h=-1;sample(p,w);sample(p,w);check(events.size()==4&&lastId()==6,"real loaded Swamp after correct-coordinate grace");
  // Teleport or new world clears pending; same tick cannot double-confirm.
  p.field_70165_t=160;p.field_70161_v=0;Chunk vanilla=new Chunk(10,0,9);w.provider.put(vanilla);sample(p,w);Travel.sampleBiome(p,w,tick,sink);check(events.size()==4,"same tick is not another sample");
  World replacement=new World();replacement.provider.put(vanilla);Travel.worldChanged();sample(p,replacement);check(events.size()==4,"new world resets pending sample");sample(p,replacement);check(events.size()==5&&lastId()==9,"vanilla byte id path correctly observes real biome");
  p.field_71093_bK=1;sample(p,replacement);check(events.size()==5,"new dimension requires independent sample");sample(p,replacement);check(events.size()==6&&lastId()==9,"cross-dimension first observation");
  Travel.reset();events.clear();vanilla.field_76651_r[0]=(byte)255;sample(p,replacement);sample(p,replacement);check(events.isEmpty(),"vanilla 255 sentinel rejected, no biome generation");
  check(replacement.provider.requests>0,"fixture provided actual chunks");System.out.println("Travel biome checks passed: "+assertions);
 }
}

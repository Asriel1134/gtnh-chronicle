package dev.chronicle;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.multiplayer.ChunkProviderClient;

/** Pure reflection fixtures; no real player/server identifiers are used. */
public class ExplorationScopeCheck {
 static int checks;static final List<String> types=new ArrayList<>();static final List<Map<String,Object>> data=new ArrayList<>();
 static final Sink sink=(type,d)->{types.add(type);data.add(d);};
 static void check(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg+"; events="+types);}
 static int count(String t){return Collections.frequency(types,t);}
 static Map<String,Object> row(String t){int i=types.lastIndexOf(t);if(i<0)throw new AssertionError("missing "+t);return data.get(i);}
 public static class FakeMC {boolean integrated=false;Object current;FakeIntegrated server=new FakeIntegrated();
  public boolean func_71387_A(){return integrated;} public Object func_71401_C(){return server;}public Object func_147104_D(){return current;}}
 public static class FakeData{public String field_78845_b;FakeData(String s){field_78845_b=s;}}
 public static class FakeIntegrated{public String folder="Synthetic Save";public String func_71270_I(){return folder;}}
 public static class World{final ChunkProviderClient provider=new ChunkProviderClient();public Object func_72863_F(){return provider;}}
 public static class Attack{public Object entityPlayer,target;Attack(Object a,Object b){entityPlayer=a;target=b;}}
 public static void main(String[] args)throws Exception{
   Path base=Paths.get(args[0]);EntityPlayer p=new EntityPlayer(),other=new EntityPlayer();FakeMC mc=new FakeMC();
   mc.current=new FakeData("Example.INVALID:25565");Map<String,Object>a=WorldScopes.describe(base.toFile(),mc,p);
   String id=(String)a.get("world_scope_id"),workspace=(String)a.get("workspace_id");
   check(id!=null&&id.length()==32&&workspace!=null&&a.get("world_scope_confidence").equals("connection_alias_only"),"scope ID and explicit caveat");
   mc.current=new FakeData("example.invalid:25565");check(id.equals(WorldScopes.describe(base.toFile(),mc,p).get("world_scope_id")),"normalized reconnect alias");
   check(!id.equals(WorldScopes.describe(base.toFile(),mc,other).get("world_scope_id")),"local account isolation");
   mc.current=new FakeData("another.invalid");check(!id.equals(WorldScopes.describe(base.toFile(),mc,p).get("world_scope_id")),"endpoint separation");
   mc.current=null;check(!WorldScopes.describe(base.toFile(),mc,p).containsKey("world_scope_id"),"unknown not guessed");
   mc.integrated=true;Map<String,Object> save=WorldScopes.describe(base.toFile(),mc,p);
   check("integrated_save_alias".equals(save.get("world_scope_kind"))&&!id.equals(save.get("world_scope_id")),"single-player isolated");
   mc.server.folder="Another Synthetic Save";check(!save.get("world_scope_id").equals(WorldScopes.describe(base.toFile(),mc,p).get("world_scope_id")),"save alias change");
   Path separate=base.resolve("separate");check(!workspace.equals(WorldScopes.describe(separate.toFile(),mc,p).get("workspace_id")),"installation keys isolated");
   check(workspace.equals(WorldScopes.describe(base.toFile(),mc,p).get("workspace_id")),"persistent installation key");
   String encoded=Json.encode(a);check(!encoded.contains("example.invalid")&&!encoded.contains(p.identity.toString()),"no raw identity");
   Path broken=base.resolve("bad/gtnh-chronicle");Files.createDirectories(broken);Path key=broken.resolve(WorldScopes.KEY_FILE);Files.write(key,new byte[]{9});
   check(!WorldScopes.describe(broken.getParent().toFile(),mc,p).containsKey("world_scope_id")&&Files.size(key)==1,"bad key not replaced");

   Exploration.reset();World w=new World();p.field_70170_p=w;
   w.provider.ready=false;Exploration.tick(p,w,1,sink);check(count("location_visit_observed")==0,"no visit for missing chunk");
   w.provider.ready=true;Exploration.tick(p,w,41,sink);check(count("location_visit_observed")==1,"received region visit");
   p.field_70165_t=2;p.health=17;Exploration.tick(p,w,42,sink);p.health=19;Exploration.tick(p,w,43,sink);Exploration.tick(p,w,63,sink);
   check(count("player_health_change_observed")==1&&((Number)row("player_health_change_observed").get("sampled_decrease")).doubleValue()==3
       &&((Number)row("player_health_change_observed").get("sampled_recovery")).doubleValue()==2,"health evidence aggregate");
   p.field_70165_t=130;Exploration.tick(p,w,64,sink);check(count("movement_discontinuity_observed")==1,"rapid position discontinuity");
   check(row("movement_discontinuity_observed").get("cause").toString().startsWith("unknown"),"not proof teleport");
   Exploration.tick(p,w,81,sink);check(count("location_visit_observed")==2,"new grid cell");
   p.field_71093_bK=1;Exploration.tick(p,w,82,sink);check(count("movement_discontinuity_observed")==2&&row("movement_discontinuity_observed").get("distance_blocks")==null,"dimension gap no cross-world distance");
   p.health=0;Exploration.tick(p,w,83,sink);Exploration.tick(p,w,84,sink);check(count("player_death_observed")==1,"observed zero local health one death");
   EntityPlayer respawn=new EntityPlayer();respawn.field_70170_p=w;respawn.field_71093_bK=1;Exploration.tick(respawn,w,85,sink);
   check(count("player_respawn_observed")==1,"postdeath restored health");
   EntityLivingBase mob=new EntityLivingBase();mob.field_70170_p=w;other.field_70170_p=w;
   Exploration.attack(new Attack(respawn,other),respawn,w,86,sink);
   Exploration.attack(new Attack(other,mob),respawn,w,86,sink);
   Exploration.attack(new Attack(respawn,mob),respawn,w,86,sink);
   Exploration.attack(new Attack(respawn,mob),respawn,w,90,sink);
   mob.health=13;Exploration.tick(respawn,w,95,sink);mob.health=0;Exploration.tick(respawn,w,100,sink);
   Exploration.tick(respawn,w,108,sink);check(count("combat_attempt_observed")==1&&row("combat_attempt_observed").get("local_callbacks").equals(2),"exclude player and nonlocal actor");
   check(count("combat_target_health_observed")==2&&Boolean.TRUE.equals(row("combat_target_health_observed").get("zero_health_observed")),"zero health sample only");
   check(row("combat_target_health_observed").get("attribution").toString().contains("not_confirmed"),"no kill attribution");
   Map<String,Object> rare=Json.obj("item","minecraft:nether_star","meta",0,"delta",1,"count",1);
   check(Exploration.notable("inventory_delta_observed",rare)!=null,"notable item present");check(Exploration.notable("inventory_first_observed",rare)==null,"notable dedup");
   check(Exploration.notable("inventory_delta_observed",Json.obj("item","minecraft:diamond","delta",-1))==null,"negative not loot");
   Exploration.finish(110,sink);
   System.out.println("Exploration/workspace checks passed: "+checks);
 }
}

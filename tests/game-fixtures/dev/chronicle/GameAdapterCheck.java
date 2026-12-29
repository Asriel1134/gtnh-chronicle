package dev.chronicle;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.stats.AchievementList;
public class GameAdapterCheck {
 static final Block AIR=new Block("minecraft:air"), STONE=new Block("minecraft:stone"), MACHINE=new Block("gregtech:gt.blockmachines");
 public static class BlockItem extends Item {
  public final Block field_150939_a;
  BlockItem(Block b){super(b.name);field_150939_a=b;}
 }
 public static class Stack {
  Item item; int meta;public int field_77991_e;public Object tag;
  public int field_77994_a=1;
  Stack(Item i,int m){item=i;meta=m;field_77991_e=m;}
  public Item func_77973_b(){return item;}
  public int func_77960_j(){return meta;}
  public boolean func_77984_f(){return false;}
  public boolean func_77942_o(){return tag!=null;} public Object func_77978_p(){return tag;}
 }
 public static class Inv {public Object[] field_70462_a=new Object[36], field_70460_b=new Object[4];public int field_70461_c=0;public Object field_70457_g;public Object func_70445_o(){return field_70457_g;}}
 public static class Stats {
  Set<String> unlocked=new HashSet<>();
  public boolean func_77443_a(AchievementList.A a){return unlocked.contains(a.field_75975_e);}
 }
 public static class Player {
  public double field_70165_t=1.234,field_70163_u=64,field_70161_v=-5;public float field_70177_z;public boolean sneaking;public boolean func_70093_af(){return sneaking;}
  public int field_71093_bK=0;
  public Inv field_71071_by=new Inv();
  public Stats stats=new Stats(); public Object field_71070_bA, field_71069_bz;
  Stack held;
  public Stack func_71045_bC(){return held;}
  public UUID func_110124_au(){return new UUID(0,1);}
  public Stats func_146107_m(){return stats;}
 }
 public static class Key {public boolean held;public boolean func_151470_d(){return held;}}
 public static class Settings {public Key field_74312_F=new Key();}
 public static class Hit {public String field_72313_a="BLOCK";public int field_72311_b=1,field_72312_c=64,field_72309_d=0;}
 public static class Tile {public boolean active,works=true;public int mid=1234;public Object mte;public int getMetaTileID(){return mid;} public boolean isActive(){return active;} public boolean isAllowedToWork(){return works;} public Object getMetaTileEntity(){return mte;} public boolean isSteampowered(){return mte instanceof gregtech.api.metatileentity.implementations.MTEBasicMachineBronze;}}
 public static class Biome {public int field_76756_M=6; public String field_76791_y="Swamp";}
 public static class World {
  Block target=STONE,adj=AIR;
  Tile tile=new Tile();public Object storageTile;
  public boolean func_72899_e(int x,int y,int z){return true;}
  public Block func_147439_a(int x,int y,int z){return x==0?target:adj;}
  public int func_72805_g(int x,int y,int z){return 0;}
  public Object func_147438_o(int x,int y,int z){return storageTile==null?tile:storageTile;}
  public Object func_72807_a(int x,int z){return biome;}
  public Biome biome=new Biome();
  public final net.minecraft.client.multiplayer.ChunkProviderClient provider=new net.minecraft.client.multiplayer.ChunkProviderClient(()->biome.field_76756_M);
  public Object func_72863_F(){return provider;}
 }
 public static class Event {public Object entityPlayer,world; public String action; public int x=0,y=64,z=0,face=5; public boolean isCanceled(){return false;} }
 public static class Craft {public Object player,crafting,craftMatrix;}
 static final List<String> types=new ArrayList<>();
 static final List<Map<String,Object>> records=new ArrayList<>();
 static Sink sink=(type,details)->{types.add(type);records.add(details);};
 static void ticks(Player p,World w,int n){for(int i=0;i<n;i++)Game.tick(p,w,sink);}
 static int count(String name){return Collections.frequency(types,name);}
 static void check(boolean c,String msg){if(!c)throw new AssertionError(msg+" "+types);}
 static Map<String,Object> last(String type){return records.get(types.lastIndexOf(type));}
 static void productionTest(Player p,World w){
  // Fresh session: same open container identity and real PosGuiData bindings.
  Game.reset();types.clear();records.clear();
  p.field_71071_by=new Inv();p.field_71069_bz=new Object();p.field_71070_bA=null;
  Minecraft.SINGLETON.field_71462_r=null;Minecraft.SINGLETON.field_71476_x=null;
  w.target=STONE;w.adj=MACHINE;w.tile.mid=112;w.tile.active=false;
  gregtech.api.metatileentity.implementations.MTEBasicMachineBronze m=new gregtech.api.metatileentity.implementations.MTEBasicMachineBronze();
  w.tile.mte=m;ticks(p,w,220);
  check(count("inventory_delta_observed")==0,"no fabricated initial gains");
  com.cleanroommc.modularui.screen.ModularContainer c=new com.cleanroommc.modularui.screen.ModularContainer(p,new com.cleanroommc.modularui.factory.PosGuiData(p,w,1,64,0));
  com.cleanroommc.modularui.screen.GuiContainerWrapper screen=new com.cleanroommc.modularui.screen.GuiContainerWrapper(c);
  com.cleanroommc.modularui.widgets.slot.ModularSlot in=new com.cleanroommc.modularui.widgets.slot.ModularSlot(m.inventoryHandler,5);
  com.cleanroommc.modularui.widgets.slot.ModularSlot out=new com.cleanroommc.modularui.widgets.slot.ModularSlot(m.inventoryHandler,6);
  com.cleanroommc.modularui.widgets.slot.ModularSlot foreign=new com.cleanroommc.modularui.widgets.slot.ModularSlot(new Object(),6);
  c.field_75151_b.add(in);c.field_75151_b.add(out);c.field_75151_b.add(foreign);
  com.cleanroommc.modularui.value.sync.IntSyncValue circuit=new com.cleanroommc.modularui.value.sync.IntSyncValue(0);c.sync.psm.values.put("ghostCircuitIndex:0",circuit);
  p.field_71070_bA=c;Minecraft.SINGLETON.field_71462_r=screen;
  // Client initial sync may arrive 6 ticks after screen opens; it belongs in baseline.
  ticks(p,w,6);Stack raw=new Stack(new Item("minecraft:iron_ingot"),0);raw.field_77994_a=3;in.sync.set(raw);
  ticks(p,w,20);
  check(count("machine_gui_open_observed")==1 && count("machine_slot_baseline_observed")==1 && count("machine_slot_delta_observed")==0,"exact GUI and stable initial machine baseline");
  check(last("machine_circuit_observed").get("circuit_number").equals(1),"circuit config zero-based index is corrected");
  circuit.current=-1;ticks(p,w,10);check(last("machine_circuit_observed").containsKey("circuit_number")&&last("machine_circuit_observed").get("circuit_number")==null,"no-circuit selection null");
  check(last("machine_gui_open_observed").get("machine_name").equals("Steam Forge Hammer") && last("machine_gui_open_observed").get("machine_tier").equals("Steam"),"default interface name and steam tier");
  foreign.sync.set(new Stack(new Item("private:other_inventory"),0));ticks(p,w,2);
  check(count("machine_slot_delta_observed")==0,"foreign/player slot not attributed to machine");
  raw.field_77994_a=1;in.sync.set(raw);w.tile.active=true;ticks(p,w,10);
  check(count("machine_slot_delta_observed")==1 && last("machine_slot_delta_observed").get("changes").toString().contains("role=input"),"actual machine input cache delta");
  Stack plate=new Stack(new Item("gregtech:gt.metaitem.01"),17032);plate.field_77994_a=2;
  out.sync.set(plate);w.tile.active=false;ticks(p,w,10);
  check(count("machine_visual_state_observed")>=2 && last("machine_slot_delta_observed").get("changes").toString().contains("role=output"),"short active transition and output cache");
  out.sync.set(null);p.field_71071_by.field_70462_a[0]=plate;ticks(p,w,22);
  check(last("inventory_delta_observed").get("delta").equals(2)&&last("machine_slot_delta_observed").get("changes").toString().contains("after=null"),"separate inventory and output extraction observations");
  check(last("inventory_delta_observed").get("attribution").equals("unknown_no_causal_transaction"),"no false confirmation");
  p.field_71071_by.field_70462_a[1]=plate;p.field_71071_by.field_70462_a[0]=null;
  int deltas=count("inventory_delta_observed");ticks(p,w,20);check(count("inventory_delta_observed")==deltas,"own slot rearrangement not a transfer");
  // Swap to foreign positional data and then sided cover; no machine association.
  c.data=new com.cleanroommc.modularui.factory.PosGuiData(new Player(),w,1,64,0);ticks(p,w,2);
  check(count("machine_gui_close_observed")==1,"mismatched local user closes verified context");
  c.data=new com.cleanroommc.modularui.factory.SidedPosGuiData(p,w,1,64,0);ticks(p,w,18);
  check(count("machine_gui_open_observed")==1,"cover is not machine terminal");
  // Multiblock GUI explicitly syncs formation and error flag; false+zero defaults ignored.
  gregtech.api.metatileentity.implementations.MTEMultiBlockBase multi=new gregtech.api.metatileentity.implementations.MTEMultiBlockBase();
  w.tile.mte=multi;w.tile.mid=140;
  c=new com.cleanroommc.modularui.screen.ModularContainer(p,new com.cleanroommc.modularui.factory.PosGuiData(p,w,1,64,0));
  c.sync.psm.values.put("machine:0",new com.cleanroommc.modularui.value.sync.BooleanSyncValue(false));
  c.sync.psm.values.put("errorID:0",new com.cleanroommc.modularui.value.sync.IntSyncValue(0));
  c.sync.psm.values.put("maxProgressTime:0",new com.cleanroommc.modularui.value.sync.IntSyncValue(0));
  c.sync.psm.values.put("progressTime:0",new com.cleanroommc.modularui.value.sync.IntSyncValue(0));
  c.sync.psm.values.put("itemOutput:0",new com.cleanroommc.modularui.value.sync.GenericListSyncHandler());
  Minecraft.SINGLETON.field_71462_r=new com.cleanroommc.modularui.screen.GuiContainerWrapper(c);p.field_71070_bA=c;ticks(p,w,40);
  check(count("multiblock_structure_observed")==0,"default flags not proof of structure");
  ((com.cleanroommc.modularui.value.sync.BooleanSyncValue)c.sync.psm.values.get("machine:0")).current=true;
  ticks(p,w,10);check(count("multiblock_structure_observed")==1&&Boolean.TRUE.equals(last("multiblock_structure_observed").get("structure_formed")),"formed GUI cache evidence");
  ((com.cleanroommc.modularui.value.sync.IntSyncValue)c.sync.psm.values.get("maxProgressTime:0")).current=100;
  ((com.cleanroommc.modularui.value.sync.IntSyncValue)c.sync.psm.values.get("progressTime:0")).current=55;
  ((com.cleanroommc.modularui.value.sync.GenericListSyncHandler)c.sync.psm.values.get("itemOutput:0")).current.add(plate);
  ticks(p,w,10);check(Boolean.TRUE.equals(last("machine_progress_observed").get("pending_outputs_not_delivered")),"pending recipe outputs not delivered");
  ((com.cleanroommc.modularui.value.sync.BooleanSyncValue)c.sync.psm.values.get("machine:0")).current=false;
  ((com.cleanroommc.modularui.value.sync.IntSyncValue)c.sync.psm.values.get("errorID:0")).current=64;
  ticks(p,w,10);check(count("multiblock_structure_observed")==2&&!Boolean.TRUE.equals(last("multiblock_structure_observed").get("structure_formed")),"GUI incomplete flag with consistent error");
  Game.finish(sink);check(last("machine_gui_close_observed").get("reason").equals("session_end"),"end closes GUI without new sampling");
  Minecraft.SINGLETON.field_71462_r=null;p.field_71070_bA=null;
  p.field_70165_t=70;w.biome.field_76756_M=9;ticks(p,w,40);
  check(Boolean.TRUE.equals(last("route_sample").get("new_segment")) && count("biome_observed")==2,"route discontinuity and observed new biome");
 }
 public static void main(String[] args){
  Player p=new Player(); World w=new World(); Minecraft.SINGLETON.field_71439_g=p; Minecraft.SINGLETON.field_71441_e=w;
  Game.reset();
  check(Game.mc()==Minecraft.SINGLETON && Game.player()==p && Game.world()==w,"runtime access");
  check(Game.pose(p).get("x").equals(1.23) && Game.pose(null).isEmpty(),"position");
  Stack old=new Stack(new Item("gregtech:gt.metaitem.01"),17); p.field_71071_by.field_70462_a[0]=old;
  p.stats.unlocked.add("achievement.one"); ticks(p,w,210);
  check(count("inventory_first_observed")==0 && count("inventory_delta_observed")==0 && count("achievement_observed")==0,"existing baseline suppressed");
  check(count("route_sample")==1 && count("biome_observed")==1,"initial route and biome");
  Stack gained=new Stack(new Item("gregtech:gt.metaitem.01"),18); p.field_71071_by.field_70462_a[1]=gained;
  p.stats.unlocked.add("achievement.two"); ticks(p,w,100);
  check(count("inventory_first_observed")==1 && count("achievement_observed")==1,"new progression emitted");
  gained.field_77994_a=64;ticks(p,w,20);check(count("inventory_stockpile_observed")==1,"threshold");
  Craft craft=new Craft();craft.player=new Player();craft.crafting=gained;Game.crafted(craft,p,sink);
  check(count("crafting_transaction_observed")==0,"other player ignored");craft.player=p;Game.crafted(craft,p,sink);ticks(p,w,10);
  check(count("crafting_transaction_observed")==1&&"unknown_callback_report_only".equals(last("crafting_transaction_observed").get("quantity_scope")),"local callback grouped, no invented quantity");
  Event e=new Event();e.entityPlayer=p;e.world=w;e.action="RIGHT_CLICK_BLOCK";p.held=new Stack(new BlockItem(MACHINE),1234);
  Game.interact(e,p,w);w.adj=MACHINE;ticks(p,w,4);w.adj=AIR;ticks(p,w,30);
  check(count("block_placement_observed")==0,"prediction rollback ignored");
  Game.interact(e,p,w);w.adj=MACHINE;ticks(p,w,20);
  check(count("block_placement_observed")==1,"persistent placement");
  Map<String,Object> last=records.get(types.lastIndexOf("block_placement_observed"));check(last.get("after_machine_meta_id").equals(1234),"GT meta id");
  ticks(p,w,100);w.tile.active=true;ticks(p,w,40);
  check(count("machine_visual_state_observed")==1,"client activity observation");
  e.x=1;e.action="LEFT_CLICK_BLOCK";Game.interact(e,p,w);w.adj=AIR;ticks(p,w,20);
  check(count("block_removal_observed")==1,"persistent removal");
  ticks(p,w,60);check(count("block_removal_observed")==1,"no duplicate removal");
  // A continuous attack without an initial Forge interaction may still be sampled.
  Settings settings=new Settings(); Minecraft.SINGLETON.field_71474_y=settings;
  Minecraft.SINGLETON.field_71476_x=new Hit();
  settings.field_74312_F.held=true;w.adj=MACHINE;ticks(p,w,2);
  w.adj=AIR;ticks(p,w,20);check(count("block_removal_observed")==2,"held attack: actual SRG key signature");
  settings.field_74312_F.held=false;
  productionTest(p,w);
  StorageInventoryCheck.run();
  CraftingMiningCheck.run();
  System.out.println("Game adapter checks: PASS ("+types.size()+" events)");
 }
}

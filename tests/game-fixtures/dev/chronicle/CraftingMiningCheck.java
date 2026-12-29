package dev.chronicle;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.inventory.*;
import net.minecraft.client.gui.inventory.*;
import tconstruct.items.tools.Hammer;
import tconstruct.tools.inventory.CraftingStationContainer;
import tconstruct.tools.gui.CraftingStationGui;
import static dev.chronicle.GameAdapterCheck.*;

public final class CraftingMiningCheck {
 static Stack item(String id,int count){Stack s=new Stack(new Item(id),0);s.field_77994_a=count;return s;}
 static void clear(Player p,World w){
  Game.reset();types.clear();records.clear();Minecraft.SINGLETON.field_71439_g=p;Minecraft.SINGLETON.field_71441_e=w;
  Minecraft.SINGLETON.field_71462_r=null;Minecraft.SINGLETON.field_71476_x=null;
  p.field_71069_bz=new Object();p.field_71070_bA=p.field_71069_bz;
 }
 static void show(Player p,Object c,Object s){p.field_71070_bA=c;Minecraft.SINGLETON.field_71462_r=s;}
 static void close(Player p){show(p,p.field_71069_bz,null);}
 static void callback(Player p,Object matrix,Stack output){Craft c=new Craft();c.player=p;c.craftMatrix=matrix;c.crafting=output;Game.crafted(c,p,sink);}
 static void craftTest(){
  Player p=new Player();World w=new World();clear(p,w);ticks(p,w,220);
  ContainerWorkbench c=new ContainerWorkbench();show(p,c,new GuiCrafting(c));
  c.field_75162_e.stacks[4]=item("fixture:iron_ingot",4);c.field_75160_f.stacks[0]=item("fixture:iron_gear",1);ticks(p,w,8);
  check(count("crafting_grid_preview_observed")==1&&Boolean.TRUE.equals(last("crafting_grid_preview_observed").get("preview_not_delivered")),"only actual GUI preview not delivered");
  check(count("crafting_transaction_observed")==0,"preview alone not a transaction");
  for(int i=1;i<=4;i++){
   p.field_71071_by.field_70457_g=item("fixture:iron_gear",i);
   callback(p,c.field_75162_e,item("fixture:iron_gear",i));
   c.field_75162_e.stacks[4]=i==4?null:item("fixture:iron_ingot",4-i);
  }
  c.field_75160_f.stacks[0]=null;ticks(p,w,14);
  check(count("crafting_transaction_observed")==1,"four cumulative callbacks form one grouped transaction");
  Map<String,Object>d=last("crafting_transaction_observed");
  check(Arrays.asList(1,2,3,4).equals(d.get("callback_reported_counts"))&&Objects.equals(d.get("callback_count"),4),"raw cumulative counts preserved only as evidence");
  check(((Map<?,?>)d.get("output")).get("count")==null&&Objects.equals(d.get("player_output_net_delta"),4),"actual +4 cursor output, never 1+2+3+4=10");
  check("observed_net_local_inventory_not_crafting_receipt".equals(d.get("quantity_scope"))&&
      ((List<?>)d.get("input_grid_before")).toString().contains("count=4")&&((List<?>)d.get("input_grid_after")).isEmpty(),"correct initial grid and observed cleared grid");
  check(((List<?>)d.get("input_grid_changes")).toString().contains("after=null"),"grid deltas described without promising exact consumed recipe");
  // Return cursor to own inventory, then shift craft two more into the same variant.
  p.field_71071_by.field_70462_a[0]=p.field_71071_by.field_70457_g;p.field_71071_by.field_70457_g=null;
  c.field_75162_e.stacks[4]=item("fixture:iron_ingot",2);c.field_75160_f.stacks[0]=item("fixture:iron_gear",1);ticks(p,w,8);
  p.field_71071_by.field_70462_a[0]=item("fixture:iron_gear",6);
  callback(p,c.field_75162_e,item("fixture:iron_gear",6));c.field_75162_e.stacks[4]=null;c.field_75160_f.stacks[0]=null;ticks(p,w,14);
  d=last("crafting_transaction_observed");
  check(Objects.equals(d.get("player_output_before_count"),4)&&Objects.equals(d.get("player_output_after_count"),6)&&Objects.equals(d.get("player_output_net_delta"),2),"quick craft net +2 not cumulative callback 6");
  // Local player 2x2 actual grid.
  ContainerPlayer cp=new ContainerPlayer();p.field_71069_bz=cp;show(p,cp,new GuiInventory(cp));
  cp.field_75181_e.stacks[0]=item("fixture:wood",1);cp.field_75179_f.stacks[0]=item("fixture:stick",4);ticks(p,w,8);
  p.field_71071_by.field_70457_g=item("fixture:stick",4);callback(p,cp.field_75181_e,item("fixture:stick",4));cp.field_75181_e.stacks[0]=null;cp.field_75179_f.stacks[0]=null;ticks(p,w,14);
  d=last("crafting_transaction_observed");check("vanilla_player_inventory".equals(d.get("crafting_gui_scope"))&&Objects.equals(d.get("grid_width"),2)&&Objects.equals(d.get("player_output_net_delta"),4),"2x2 player inventory identity");
  // Local TC station, attached chest may receive result: no positive player net means no receipt count.
  Object logic=new Object();w.target=new Block("TConstruct:craftingStation");w.storageTile=logic;
  CraftingStationContainer tc=new CraftingStationContainer(p,w,logic,0,64,0);show(p,tc,new CraftingStationGui(tc));
  tc.craftMatrix.stacks[0]=item("fixture:plank",2);tc.craftResult.stacks[0]=item("fixture:chest",1);ticks(p,w,8);
  callback(p,tc.craftMatrix,item("fixture:chest",1));tc.craftMatrix.stacks[0]=null;tc.craftResult.stacks[0]=null;ticks(p,w,14);
  d=last("crafting_transaction_observed");
  check("tconstruct_station_exact_tile".equals(d.get("crafting_gui_scope"))&&Objects.equals(d.get("block_x"),0)&&Objects.equals(d.get("player_output_net_delta"),0),"real station tile, no fabricated gain if attached inventory took output");
  // GUI opened instantly or callback without matching matrix: preserve callback only, never assert quantity.
  close(p);ticks(p,w,2);callback(p,c.field_75162_e,item("fixture:iron_gear",32));ticks(p,w,14);d=last("crafting_transaction_observed");
  check("unknown_callback_report_only".equals(d.get("quantity_scope"))&&!d.containsKey("player_output_net_delta"),"missing pre-frame and GUI identity quantity unknown");
  // Local callback interrupted by stop is still preserved but without unverified count.
  callback(p,c.field_75162_e,item("fixture:iron_gear",16));Game.finish(sink);
  d=last("crafting_transaction_observed");check("session_end".equals(d.get("closure_reason"))&&"unknown_callback_report_only".equals(d.get("quantity_scope")),"final callback incomplete but preserved");
 }

 static final class MiningWorld extends World {
  final ChunkProviderClient actual=new ChunkProviderClient();
  final Map<String,Block> blocks=new LinkedHashMap<>();
  MiningWorld(){actual.put(new Chunk(0,0,6));actual.put(new Chunk(1,0,6));}
  static String key(int x,int y,int z){return x+"|"+y+"|"+z;}
  void set(int x,int y,int z,Block b){blocks.put(key(x,y,z),b);}
  public Block func_147439_a(int x,int y,int z){Block b=blocks.get(key(x,y,z));return b==null?AIR:b;}
  @Override public Object func_72863_F(){return actual;}
 }
 static void equipHammer(Player p){
  Stack s=new Stack(new Hammer(),0);
  NBTTagCompound root=new NBTTagCompound(),tool=new NBTTagCompound();root.tags.put("InfiTool",tool);
  s.tag=root;p.held=s;p.field_71071_by.field_70462_a[0]=s;
 }
 static void mine(Player p,MiningWorld w,int x,int y,int z,int face){
  Event e=new Event();e.entityPlayer=p;e.world=w;e.action="LEFT_CLICK_BLOCK";e.x=x;e.y=y;e.z=z;e.face=face;Game.interact(e,p,w);
 }
 static void plane(MiningWorld w,int cx,int cy,int cz,Block b){
  for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)w.set(cx+dx,cy+dy,cz,b);
 }
 static void rangeTest(){
  Player p=new Player();MiningWorld w=new MiningWorld();clear(p,w);equipHammer(p);ticks(p,w,10);
  plane(w,8,64,8,STONE);w.set(8,64,9,STONE);
  mine(p,w,8,64,8,2);plane(w,8,64,8,AIR);w.set(8,64,9,AIR);ticks(p,w,24);
  check(count("block_removal_observed")==1&&count("range_mining_observed")==1,"primary and verified planar neighbor summary");
  Map<String,Object> d=last("range_mining_observed");
  check(Objects.equals(d.get("neighbor_count"),8)&&"xy".equals(d.get("plane"))&&Boolean.TRUE.equals(d.get("primary_counted_separately")),"actual eight same-plane neighbors, never count off-plane");
  for(Object obj:(List<?>)d.get("neighbor_changes")){
   Map<?,?> m=(Map<?,?>)obj;check(!((Integer)m.get("block_x")==8&&(Integer)m.get("block_y")==64)&&Objects.equals(m.get("block_z"),8),"primary center and off-plane excluded");
  }
  // Two explicit primaries in overlapping planes: no duplicate neighbor count.
  int overlapStart=types.size();
  plane(w,8,64,8,STONE);mine(p,w,8,64,8,2);mine(p,w,9,64,8,2);plane(w,8,64,8,AIR);ticks(p,w,24);
  int primary=0;Set<String> neighborCoords=new HashSet<>();
  for(int i=overlapStart;i<types.size();i++){
   if("block_removal_observed".equals(types.get(i)))primary++;
   if("range_mining_observed".equals(types.get(i)))for(Object o:(List<?>)records.get(i).get("neighbor_changes")){
      Map<?,?> m=(Map<?,?>)o;String k=m.get("block_x")+"|"+m.get("block_y")+"|"+m.get("block_z");
      check(!k.equals("8|64|8")&&!k.equals("9|64|8")&&neighborCoords.add(k),"overlapping range groups neither count targeted primaries nor duplicate neighbor");
   }
  }
  check(primary==2&&neighborCoords.size()==7,"both later targeted blocks are explicit primaries, exactly seven unique neighboring removals");
  // Fresh isolated chunk edge test.
  clear(p,w);equipHammer(p);plane(w,15,64,8,STONE);mine(p,w,15,64,8,2);plane(w,15,64,8,AIR);ticks(p,w,24);
  d=last("range_mining_observed");check(Objects.equals(d.get("neighbor_count"),5),"skip cross-chunk candidates even if adjacent chunk loaded");
  // New chunk object invalidates all neighborhood candidates.
  clear(p,w);equipHammer(p);plane(w,8,64,8,STONE);mine(p,w,8,64,8,2);w.actual.put(new Chunk(0,0,6));plane(w,8,64,8,AIR);ticks(p,w,24);
  check(count("range_mining_observed")==0,"same-coordinate chunk reload not a confirmed neighborhood change");
  clear(p,w);equipHammer(p);p.sneaking=true;plane(w,8,64,8,STONE);mine(p,w,8,64,8,2);plane(w,8,64,8,AIR);ticks(p,w,24);
  check(count("range_mining_observed")==0,"sneaking suppresses planar AOE signal");
  clear(p,w);p.sneaking=false;equipHammer(p);plane(w,8,64,8,STONE);mine(p,w,8,64,8,2);w.set(8,64,8,AIR);w.set(9,64,8,AIR);ticks(p,w,4);w.set(9,64,8,STONE);ticks(p,w,24);
  check(count("range_mining_observed")==0,"rolled back neighbor not reported");
  // Switching to an ordinary tool before the primary removal cannot preserve old range intent.
  clear(p,w);equipHammer(p);plane(w,8,64,8,STONE);mine(p,w,8,64,8,2);
  p.held=item("fixture:ordinary_pick",1);p.field_71071_by.field_70462_a[0]=p.held;mine(p,w,8,64,8,2);
  plane(w,8,64,8,AIR);ticks(p,w,24);
  check(count("range_mining_observed")==0,"non-range tool before removal invalidates old AOE intent");
  // Width expander on floor, yaw=90 makes its 5-wide dimension extend Z.
  clear(p,w);equipHammer(p);p.field_70177_z=90;
  NBTTagCompound root=(NBTTagCompound)p.held.tag;((NBTTagCompound)root.tags.get("InfiTool")).tags.put("Width++",true);
  for(int x=7;x<=9;x++)for(int z=6;z<=10;z++)w.set(x,64,z,STONE);
  w.set(10,64,8,STONE);mine(p,w,8,64,8,1);
  for(int x=7;x<=9;x++)for(int z=6;z<=10;z++)w.set(x,64,z,AIR);
  w.set(10,64,8,AIR);ticks(p,w,24);
  d=last("range_mining_observed");check(Objects.equals(d.get("neighbor_count"),14)&&"xz".equals(d.get("plane"))&&Objects.equals(d.get("width_radius"),2),"verified 5×3 orientation and expanded range, exclude wrong-axis neighbor");
 }
 public static void run(){craftTest();rangeTest();System.out.println("Crafting cumulative-count + bounded AOE checks: PASS");}
}

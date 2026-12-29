package dev.chronicle;

import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.inventory.*;
import net.minecraft.client.gui.inventory.*;
import net.minecraft.client.gui.GuiHopper;
import com.jaquadro.minecraft.storagedrawers.block.tile.TileEntityDrawers;
import com.jaquadro.minecraft.storagedrawers.inventory.ContainerDrawers;
import com.jaquadro.minecraft.storagedrawers.client.gui.GuiDrawers;
import static dev.chronicle.GameAdapterCheck.*;

/** Real user trace semantics, synthetic fixture values; no private recording contents embedded. */
public final class StorageInventoryCheck {
 static Stack stack(String id,int amount){Stack s=new Stack(new Item(id),0);s.field_77994_a=amount;return s;}
 static boolean delta(int before,int after){for(int i=0;i<types.size();i++)if(types.get(i).equals("inventory_delta_observed") &&
     Objects.equals(records.get(i).get("before_count"),before)&&Objects.equals(records.get(i).get("count"),after))return true;return false;}
 static int netInventory(){int net=0;for(int i=0;i<types.size();i++)if(types.get(i).equals("inventory_delta_observed"))net+=((Number)records.get(i).get("delta")).intValue();return net;}
 static void screen(Player p,Object c,Object s){p.field_71070_bA=c;Minecraft.SINGLETON.field_71462_r=s;}
 static void closeScreen(Player p){screen(p,p.field_71069_bz,null);}
 static void click(Player p,World w,int x,String action){Event e=new Event();e.entityPlayer=p;e.world=w;e.action=action;e.x=x;Game.interact(e,p,w);}
 static void run(){
   Player p=new Player();World w=new World();Minecraft.SINGLETON.field_71439_g=p;Minecraft.SINGLETON.field_71441_e=w;Minecraft.SINGLETON.field_71476_x=null;
   Game.reset();types.clear();records.clear();p.field_71069_bz=new Object();closeScreen(p);
   p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",54);
   w.adj=new Block("minecraft:hopper");
   FixtureInventory trueHopper=new FixtureInventory(5),synthetic=new FixtureInventory(5),foreign=new FixtureInventory(36);
   w.storageTile=trueHopper;ticks(p,w,225);check(count("inventory_delta_observed")==0,"settled initial baseline no false transfer");
   click(p,w,1,"RIGHT_CLICK_BLOCK");ContainerHopper c=new ContainerHopper(synthetic);c.field_75151_b.add(new FixtureSlot(foreign,0));
   screen(p,c,new GuiHopper(c));p.field_71071_by.field_70457_g=p.field_71071_by.field_70462_a[0];p.field_71071_by.field_70462_a[0]=null;
   ticks(p,w,30);
   check(count("container_gui_open_observed")==1&&count("container_slot_baseline_observed")==1,"actual hopper GUI baseline");
   Map<String,Object> o=last("container_gui_open_observed");check("recent_matching_local_click_unverified_position".equals(o.get("association"))&&o.containsKey("candidate_block_x")&&!o.containsKey("block_x"),"synthetic hopper coordinates not asserted");
   check(count("inventory_delta_observed")==0,"picking up entire stack onto cursor not a loss");
   foreign.stacks[0]=stack("fixture:foreign_slot",64);ticks(p,w,8);
   check(count("container_slot_delta_observed")==0,"foreign slot excluded from hopper contents");
   p.field_71071_by.field_70457_g=stack("minecraft:iron_ingot",53);synthetic.stacks[0]=stack("minecraft:iron_ingot",1);ticks(p,w,5);
   p.field_71071_by.field_70457_g=stack("minecraft:iron_ingot",52);synthetic.stacks[0]=stack("minecraft:iron_ingot",2);ticks(p,w,5);
   p.field_71071_by.field_70457_g=stack("minecraft:iron_ingot",51);synthetic.stacks[0]=stack("minecraft:iron_ingot",3);ticks(p,w,20);
   check(count("inventory_delta_observed")==1&&delta(54,51)&&netInventory()==-3,"cursor partial deposit = actual 54→51 net decrease, no negative 54 and return +51");
   check(count("container_slot_delta_observed")>0&&"unknown_no_causal_transaction".equals(last("container_slot_delta_observed").get("attribution")),"hopper visible contents recorded, not transaction receipt");
   check("main_armor_cursor".equals(last("inventory_delta_observed").get("inventory_scope")),"explicit aggregate scope");
   // Delayed client slot/cursor sync while closing must not be misread.
   p.field_71071_by.field_70457_g=null;closeScreen(p);ticks(p,w,5);p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",51);ticks(p,w,25);
   check(count("inventory_delta_observed")==1&&count("container_gui_close_observed")==1,"cursor returned after GUI close remains 51");
   // The same ItemStack object occasionally appears as a cursor and slot during prediction.
   p.field_71071_by.field_70457_g=p.field_71071_by.field_70462_a[0];ticks(p,w,20);p.field_71071_by.field_70457_g=null;
   check(count("inventory_delta_observed")==1,"cursor alias is not double-counted");
   p.field_71071_by.field_70462_a[0]=null;ticks(p,w,5);p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",51);ticks(p,w,20);
   check(count("inventory_delta_observed")==1,"short same-context resync corrected before stable threshold");
   // Unbound chest GUI: actual current container, but no local positional proof.
   FixtureInventory chest=new FixtureInventory(27);ContainerChest cc=new ContainerChest(chest);screen(p,cc,new GuiChest(cc));ticks(p,w,30);
   check("unbound_current_client_container".equals(last("container_gui_open_observed").get("association")),"remote/unmatched GUI recorded without coordinate claim");
   p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",49);chest.stacks[0]=stack("minecraft:iron_ingot",2);ticks(p,w,20);
   check(delta(51,49),"quick move into chest observed");
   p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",51);chest.stacks[0]=null;ticks(p,w,20);
   check(delta(49,51),"quick move from chest observed");
   closeScreen(p);ticks(p,w,20);p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",50);ticks(p,w,20);
   check(delta(51,50)&&netInventory()==-4,"real stable held-item drop remains observed outside GUI");
   // Exact same inventory object or double chest component can be positioned.
   w.adj=new Block("minecraft:chest");FixtureInventory half=new FixtureInventory(27);w.storageTile=half;
   click(p,w,1,"RIGHT_CLICK_BLOCK");InventoryLargeChest large=new InventoryLargeChest(half);
   ContainerChest lc=new ContainerChest(large);screen(p,lc,new GuiChest(lc));ticks(p,w,25);
   o=last("container_gui_open_observed");
   check("double_chest".equals(o.get("container_kind"))&&"exact_client_inventory_identity".equals(o.get("association"))&&Objects.equals(o.get("block_x"),1)&&o.containsKey("anchor_scope"),"exact component anchor for double chest");
   closeScreen(p);ticks(p,w,25);
   // Conflicting clicks: no candidate coordinates on the synthetic window.
   click(p,w,1,"RIGHT_CLICK_BLOCK");click(p,w,2,"RIGHT_CLICK_BLOCK");
   cc=new ContainerChest(chest);screen(p,cc,new GuiChest(cc));ticks(p,w,25);
   check("unbound_current_client_container".equals(last("container_gui_open_observed").get("association")),"distinct recent click candidates are not guessed");
   closeScreen(p);ticks(p,w,25);
   // Drawer front action and known client drawer cache quantity without invoking Slot.getStack.
   w.adj=new Block("StorageDrawers:fullDrawers2");TileEntityDrawers drawer=new TileEntityDrawers();drawer.field_145850_b=w;w.storageTile=drawer;
   drawer.drawers[0].prototype=stack("minecraft:iron_ingot",1);drawer.drawers[0].qty=160;
   click(p,w,1,"RIGHT_CLICK_BLOCK");drawer.drawers[0].qty=163;ticks(p,w,12);
   check(count("container_interaction_observed")==1&&"exact_client_tile_identity".equals(last("container_interaction_observed").get("association")),"local drawer click + actual cache identity");
   Map<String,Object>d=last("container_slot_delta_observed");check("drawer_front_client_cache".equals(d.get("observation_scope"))&&d.get("changes").toString().contains("count=163"),"actual drawer stored count, not 1-item prototype");
   // Drawer GUI through actual tile identity; foreign drawer tile fails closed.
   ContainerDrawers dc=new ContainerDrawers(drawer);screen(p,dc,new GuiDrawers(dc,drawer));ticks(p,w,25);
   check("drawer_ui".equals(last("container_gui_open_observed").get("container_kind"))&&Objects.equals(last("container_gui_open_observed").get("block_x"),1),"drawer UI direct tile bound");
   drawer.drawers[0].qty=159;ticks(p,w,10);
   check("drawer_gui_client_cache".equals(last("container_slot_delta_observed").get("observation_scope"))&&last("container_slot_delta_observed").get("changes").toString().contains("count=159"),"drawer GUI observed count");
   int opens=count("container_gui_open_observed");TileEntityDrawers wrong=new TileEntityDrawers();screen(p,dc,new GuiDrawers(dc,wrong));ticks(p,w,12);
   check(count("container_gui_open_observed")==opens,"drawer tile mismatch rejected");
   closeScreen(p);ticks(p,w,25);
   // Identity replacement rebase: do not invent historical new inventory.
   int deltaBefore=count("inventory_delta_observed"),firstBefore=count("inventory_first_observed");
   p.field_71071_by=new Inv();p.field_71071_by.field_70462_a[0]=stack("fixture:resynced",42);p.field_71093_bK=2;ticks(p,w,60);
   check(count("inventory_delta_observed")==deltaBefore&&count("inventory_first_observed")==firstBefore&&"world_or_dimension_changed".equals(last("inventory_baseline_rebased").get("reason")),"dimension/inventory sync rebased without phantom gains/losses");
   // Disconnect cannot convert cursor clear into loss, even if an unsettled sample exists.
   p.field_71071_by.field_70457_g=p.field_71071_by.field_70462_a[0];p.field_71071_by.field_70462_a[0]=null;ticks(p,w,20);
   p.field_71071_by.field_70457_g=null;ticks(p,w,5);Game.finish(sink);
   check(count("inventory_delta_observed")==deltaBefore,"disconnect pending cursor clear not flushed");
   missingCursorTest();
   twoCycleTrace();
   System.out.println("Storage + carried inventory checks: PASS");
 }
 static void twoCycleTrace(){
   Player p=new Player();World w=new World();Minecraft.SINGLETON.field_71439_g=p;Minecraft.SINGLETON.field_71441_e=w;
   Game.reset();types.clear();records.clear();p.field_71069_bz=new Object();closeScreen(p);
   p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",54);
   w.adj=new Block("minecraft:hopper");w.storageTile=new FixtureInventory(5);
   ticks(p,w,225);
   for(int cycle=0;cycle<2;cycle++){
     int start=54-3*cycle;
     click(p,w,1,"RIGHT_CLICK_BLOCK");FixtureInventory inv=new FixtureInventory(5);ContainerHopper c=new ContainerHopper(inv);
     screen(p,c,new GuiHopper(c));p.field_71071_by.field_70457_g=p.field_71071_by.field_70462_a[0];p.field_71071_by.field_70462_a[0]=null;ticks(p,w,20);
     for(int i=1;i<=3;i++){
       p.field_71071_by.field_70457_g=stack("minecraft:iron_ingot",start-i);inv.stacks[0]=stack("minecraft:iron_ingot",i);ticks(p,w,5);
     }
     ticks(p,w,20);closeScreen(p);p.field_71071_by.field_70457_g=null;ticks(p,w,3);
     p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",start-3);ticks(p,w,25);
     // A separate observed plate inventory gain, no assertion which machine/recipe caused it.
     p.field_71071_by.field_70462_a[1]=stack("fixture:iron_plate",2*(cycle+1));ticks(p,w,25);
   }
   int iron=0,plates=0,ironRows=0;
   for(int i=0;i<types.size();i++)if(types.get(i).equals("inventory_delta_observed")){
     Map<String,Object> d=records.get(i);
     if("minecraft:iron_ingot".equals(d.get("item"))){
       iron+=((Number)d.get("delta")).intValue();ironRows++;
       check(((Number)d.get("before_count")).intValue()>=48&&((Number)d.get("count")).intValue()>=48,"no phantom empty hand in two-cycle trace");
     }else if("fixture:iron_plate".equals(d.get("item")))plates+=((Number)d.get("delta")).intValue();
   }
   check(ironRows==2&&iron==-6&&plates==4&&delta(54,51)&&delta(51,48),"two-cycle trace preserves iron -6 and separate plate +4, no phantom transfers");
   Game.finish(sink);
 }
 static final class UnsupportedInv {public final Object[] field_70462_a=new Object[36],field_70460_b=new Object[4];}
 static final class UnsupportedPlayer {public final UnsupportedInv field_71071_by=new UnsupportedInv();}
 static void missingCursorTest(){
   InventoryCapture.reset();UnsupportedPlayer p=new UnsupportedPlayer();Object w=new Object();
   p.field_71071_by.field_70462_a[0]=stack("minecraft:iron_ingot",64);
   int before=count("inventory_delta_observed");for(int i=1;i<=250;i++)InventoryCapture.tick(p,w,i,sink);
   p.field_71071_by.field_70462_a[0]=null;for(int i=251;i<=350;i++)InventoryCapture.tick(p,w,i,sink);
   check(count("inventory_delta_observed")==before,"unknown cursor API fails closed instead of false loss");
 }
}

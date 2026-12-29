package dev.chronicle;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.*;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.value.sync.*;
import gregtech.api.metatileentity.implementations.*;
import gregtech.common.modularui2.widget.GTProgressWidget;
public class ProductionAdapterCheck {
 static final List<String> types=new ArrayList<>();static final List<Map<String,Object>> records=new ArrayList<>();
 static final Sink sink=(t,d)->{types.add(t);records.add(d);};static int assertions;
 static void ck(boolean value,String why){assertions++;if(!value)throw new AssertionError(why+" types="+types);}
 static int count(String name){return Collections.frequency(types,name);}
 static Map<String,Object> last(String type){return records.get(types.lastIndexOf(type));}
 static List<?> net(String type){return (List<?>)last(type).get("role_net_changes");}
 static Map<?,?> row(String type){return (Map<?,?>)net(type).get(0);}
 static void tick(GameAdapterCheck.Player p,GameAdapterCheck.World w,int n){for(int i=0;i<n;i++)Game.tick(p,w,sink);}
 static GameAdapterCheck.Stack stack(int meta,int count){GameAdapterCheck.Stack s=new GameAdapterCheck.Stack(new Item("gregtech:gt.metaitem.01"),meta);s.field_77994_a=count;return s;}
 public static class TaggedStack extends GameAdapterCheck.Stack {TaggedStack(int meta,int count){super(new Item("gregtech:gt.metaitem.01"),meta);field_77994_a=count;}@Override public boolean func_77942_o(){return true;}}
 public static class FluidName{public String getName(){return "steam";}}
 public static class Fluid{public int amount;Fluid(int amount){this.amount=amount;}public FluidName getFluid(){return new FluidName();}}
 public static void main(String[] args){
  Game.reset();GameAdapterCheck.Player p=new GameAdapterCheck.Player();GameAdapterCheck.World w=new GameAdapterCheck.World();
  Minecraft.SINGLETON.field_71439_g=p;Minecraft.SINGLETON.field_71441_e=w;
  p.field_71069_bz=new Object();w.adj=GameAdapterCheck.MACHINE;w.tile.mid=112;
  MTEBasicMachineBronze machine=new MTEBasicMachineBronze();machine.mOutputItems=new Object[2];w.tile.mte=machine;
  ModularContainer c=new ModularContainer(p,new PosGuiData(p,w,1,64,0));GuiContainerWrapper screen=new GuiContainerWrapper(c);p.field_71070_bA=c;Minecraft.SINGLETON.field_71462_r=screen;
  ModularSlot in=new ModularSlot(machine.inventoryHandler,5),out1=new ModularSlot(machine.inventoryHandler,6),out2=new ModularSlot(machine.inventoryHandler,7);
  c.field_75151_b.addAll(Arrays.asList(in,out1,out2));in.sync.set(stack(11305,3));
  FluidSlotSyncHandler fluidIn=new FluidSlotSyncHandler(machine.fluidIn),fluidOut=new FluidSlotSyncHandler(machine.fluidOut);c.sync.psm.values.put("fi:0",fluidIn);c.sync.psm.values.put("fo:0",fluidOut);
  GTProgressWidget widget=new GTProgressWidget();widget.value.fraction=0.19;screen.testScreen.mainPanel.children.add(widget);
  c.sync.psm.initialized=false;tick(p,w,30);ck(count("machine_slot_baseline_observed")==0,"uninitialized panel no false baseline");
  c.sync.psm.initialized=true;tick(p,w,5);ck(count("machine_slot_baseline_observed")==0,"fresh readiness grace");tick(p,w,16);
  Map<String,Object> base=last("machine_slot_baseline_observed");ck(base.get("known_slot_count").equals(3)&&base.get("known_fluid_slot_count").equals(2),"known bound cache scope");
  ck(((Map<?,?>)base.get("known_item_slots_by_role")).get("output").equals(2),"two source-verified output roles");
  ck(last("machine_progress_observed").get("progress_available").equals(true),"basic ratio available");
  int deltas=count("machine_slot_delta_observed");out1.sync.set(stack(17032,2));tick(p,w,1);
  ck(count("machine_slot_delta_observed")==deltas+1,"one-client-tick output cache change observed");
  ck(row("machine_slot_delta_observed").get("role").equals("output")&&row("machine_slot_delta_observed").get("delta").equals(2L),"visible output net increase not production total");
  ck(last("machine_slot_delta_observed").get("sample_interval_ticks").equals(1L),"normal-size GUI samples each tick");
  out1.sync.set(new TaggedStack(17032,2));tick(p,w,1);Map<?,?> tagChange=(Map<?,?>)((List<?>)last("machine_slot_delta_observed").get("changes")).get(0);
  ck(!((Map<?,?>)tagChange.get("after")).containsKey("display_name")&&net("machine_slot_delta_observed").isEmpty(),"cache cannot retain display label after stack becomes NBT-bearing; no count change");
  out1.sync.set(null);out2.sync.set(stack(17032,2));tick(p,w,1);
  ck(net("machine_slot_delta_observed").isEmpty()&&Boolean.TRUE.equals(last("machine_slot_delta_observed").get("slot_topology_stable")),"same-role move cancels net");
  ck(((List<?>)last("machine_slot_delta_observed").get("changes")).size()==2,"raw slot movements still inspectable");
  out2.sync.set(null);tick(p,w,1);ck(row("machine_slot_delta_observed").get("delta").equals(-2L),"next-tick output cache decrease observed separately, attribution unknown");
  in.sync.set(stack(11305,1));tick(p,w,1);ck(row("machine_slot_delta_observed").get("role").equals("input")&&row("machine_slot_delta_observed").get("delta").equals(-2L),"input net decrease evidence");
  fluidOut.value=new Fluid(1000);tick(p,w,1);ck(row("machine_fluid_delta_observed").get("delta_mb").equals(1000L),"output fluid quantity net");
  fluidOut.value=new Fluid(300);tick(p,w,1);ck(row("machine_fluid_delta_observed").get("delta_mb").equals(-700L),"fluid extraction only cache delta");
  c.field_75151_b.remove(out2);in.sync.set(null);tick(p,w,1);ck(Boolean.FALSE.equals(last("machine_slot_delta_observed").get("slot_topology_stable"))&&net("machine_slot_delta_observed").isEmpty(),"topology change prevents net aggregation");
  c.field_75151_b.add(out2);tick(p,w,1);int oldDelta=count("machine_slot_delta_observed");int oldBase=count("machine_slot_baseline_observed");
  c.sync.psm.initialized=false;out1.sync.set(stack(17032,9));tick(p,w,3);ck(count("machine_gui_sync_reset_observed")==1,"sync loss emitted once");
  c.sync.psm.initialized=true;tick(p,w,5);ck(count("machine_slot_baseline_observed")==oldBase,"new stable baseline not prematurely emitted");tick(p,w,16);
  ck(count("machine_slot_baseline_observed")==oldBase+1&&count("machine_slot_delta_observed")==oldDelta,"resync snapshots are not false output");
  widget.value.fraction=0.05;tick(p,w,1);ck(last("machine_progress_observed").get("progress_transition").equals("progress_decreased_not_completion"),"basic fraction decrease within same quarter reported but not success");
  widget.value.fraction=Double.NaN;tick(p,w,1);ck(last("machine_progress_observed").get("progress_available").equals(false)&&!last("machine_progress_observed").containsKey("progress_fraction"),"unknown progress never forced to 0% or completed");
  widget.value.fraction=0.12;tick(p,w,1);ck(last("machine_progress_observed").get("progress_transition").equals("value_available_again"),"progress becomes available again");
  int beforeClose=count("machine_gui_close_observed");Production.worldChanged(sink);ck(count("machine_gui_close_observed")==beforeClose+1&&last("machine_gui_close_observed").get("reason").equals("client_context_changed"),"client world boundary closes prior view explicitly");
  Minecraft.SINGLETON.field_71462_r=null;p.field_71070_bA=null;tick(p,w,1);
  // Exact multi progress fields can show short reset within one quartile and pending list.
  w.tile.mte=new MTEMultiBlockBase();w.tile.mid=140;
  c=new ModularContainer(p,new PosGuiData(p,w,1,64,0));screen=new GuiContainerWrapper(c);p.field_71070_bA=c;Minecraft.SINGLETON.field_71462_r=screen;
  IntSyncValue pr=new IntSyncValue(19),max=new IntSyncValue(100);GenericListSyncHandler pending=new GenericListSyncHandler();for(int i=0;i<70;i++)pending.current.add(stack(17032,1));
  c.sync.psm.values.put("progressTime:0",pr);c.sync.psm.values.put("maxProgressTime:0",max);c.sync.psm.values.put("itemOutput:0",pending);tick(p,w,25);
  Map<String,Object> progress=last("machine_progress_observed");ck(progress.get("pending_outputs_not_delivered").equals(true)&&progress.get("pending_item_outputs_truncated").equals(true),"pending output not delivered; bounded truncation explicit");
  ck(((List<?>)progress.get("pending_item_outputs")).size()==64&&progress.get("pending_item_output_entries").equals(70),"pending list size cap and total entry count");
  pr.current=0;tick(p,w,1);progress=last("machine_progress_observed");ck(progress.get("previous_sample_progress_ticks").equals(19)&&progress.get("progress_transition").equals("progress_decreased_not_completion"),"exact tick reset below first quartile captured immediately");
  max.current=0;tick(p,w,1);ck(last("machine_progress_observed").get("progress_transition").equals("max_progress_changed_not_completion"),"max progress reset explicitly not success");
  max.current=100;pr.current=101;tick(p,w,1);ck(last("machine_progress_observed").get("progress_available").equals(false),"invalid progress pair not fabricated");
  pr.current=1;tick(p,w,1);ck(last("machine_progress_observed").get("progress_transition").equals("value_available_again"),"valid progress reacquired");
  System.out.println("Production cache regression checks passed: "+assertions);
 }
}

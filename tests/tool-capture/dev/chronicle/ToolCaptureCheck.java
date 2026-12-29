package dev.chronicle;
import java.util.*;
import tconstruct.items.tools.Hammer;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.tools.ToolMaterial;
public class ToolCaptureCheck {
 static class Tag {
   final Map<String,Object> map=new HashMap<>();
   boolean func_150297_b(String k,int type){Object o=map.get(k);return type==10?o instanceof Tag:type==3?o instanceof Integer:type==11?o instanceof int[]:type==1&&o instanceof Boolean;}
   boolean func_74764_b(String k){return map.containsKey(k);}
   int func_74762_e(String k){return (Integer)map.get(k);}
   int[] func_74759_k(String k){return (int[])map.get(k);}
   boolean func_74767_n(String k){return (Boolean)map.get(k);}
   Tag func_74775_l(String k){return (Tag)map.get(k);}
   public String getString(String k){throw new AssertionError("arbitrary tag string access");}
 }
 static class Stack {
   int field_77994_a=1,field_77991_e=7;
   Object item; Tag root=new Tag(),tool=new Tag();
   Stack(Object i){item=i;root.map.put("InfiTool",tool);tool.map.put("Head",22);tool.map.put("Handle",9);
      tool.map.put("Accessory",999);tool.map.put("Extra",22);tool.map.put("ToolLevel",2);tool.map.put("TotalDurability",200);
      tool.map.put("Damage",8);tool.map.put("Broken",false);tool.map.put("Width++",true);tool.map.put("Lapis",new int[]{300,99999});
      root.map.put("display","private-user-name");tool.map.put("ArbitrarySecret","private-secret");}
   Object func_77973_b(){return item;}
   Tag func_77978_p(){return root;}
   int func_77960_j(){throw new AssertionError("unsafe item metadata call");}
   boolean func_77942_o(){return true;}
 }
 static class Bow extends tconstruct.library.tools.ToolCore {
   Bow(){super("TConstruct:shortbow");}
   public Object getHandleItem(){return new tconstruct.tools.items.Bowstring();}
 }
 static class Arrow extends tconstruct.library.tools.ToolCore {
   Arrow(){super("TConstruct:arrow");}
   public Object getAccessoryItem(){return new tconstruct.tools.items.Fletching();}
 }
 static class Inv { Object[] field_70462_a=new Object[36],field_70460_b=new Object[4]; int field_70461_c=0; }
 static class Player { Inv field_71071_by=new Inv(); Object field_71070_bA;int field_71093_bK; }
 static class Row { String type;Map<String,Object> d;Row(String t,Map<String,Object> m){type=t;d=m;} }
 static final List<Row> events=new ArrayList<>();
 static final Sink sink=(t,d)->events.add(new Row(t,d));
 static void ck(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int count(String type){int n=0;for(Row r:events)if(r.type.equals(type))n++;return n;}
 static Row last(String type){for(int i=events.size()-1;i>=0;i--)if(events.get(i).type.equals(type))return events.get(i);throw new AssertionError(type);}
 static void step(Player p,Object w,int a,int b){for(int i=a;i<=b;i++)ToolCapture.tick(p,w,i,sink);}
 public static void main(String[] args) {
    Hammer h=new Hammer();Stack a=new Stack(h);Player p=new Player();Object w=new Object();
    TConstructRegistry.toolMaterials.put(22,new ToolMaterial("Copper"));TConstructRegistry.toolMaterials.put(9,new ToolMaterial("Paper"));
    p.field_71071_by.field_70462_a[0]=a;
    Map<String,Object> d=ToolCapture.describeHeld(p);
    ck(d.get("tool_family").equals("tconstruct"),"family");
    ck(d.get("damage").equals(8)&&d.get("max_durability").equals(200),"raw true durability");
    ck(d.get("meta").equals(0)&&d.get("tool_level").equals(2),"level and meta");
    ck(d.get("lapis_count").equals(300)&&!d.toString().contains("99999"),"numeric modifier counter only");
    ck(Boolean.TRUE.equals(d.get("aoe_width_expanded"))&&Boolean.FALSE.equals(d.get("aoe_height_expanded")),"expander flags");
    ck(d.get("aoe_radius").equals(1)&&d.get("aoe_depth").equals(0),"bounded real AOE fields");
    List<?> parts=(List<?>)d.get("parts");ck(parts.size()==4,"four parts");
    ck(((Map<?,?>)parts.get(2)).get("material_id").equals(999)&&!((Map<?,?>)parts.get(2)).containsKey("material_name"),"unknown material no fallback");
    ck(d.toString().contains("Copper")&&!d.toString().contains("private"),"registry material names only");
    Stack bow=new Stack(new Bow());
    Stack stringMat=new Stack(new net.minecraft.item.Item("minecraft:string")); stringMat.field_77991_e=0;
    TConstructRegistry.custom=new tconstruct.library.tools.BowstringMaterial(stringMat);
    Map<String,Object> bowD=ToolCapture.describeStack(bow);
    Map<?,?> bowString=(Map<?,?>)((List<?>)bowD.get("parts")).get(1);
    ck("bowstring".equals(bowString.get("material_kind"))&&"minecraft:string".equals(bowString.get("material_item"))&&!bowString.containsKey("material_key"),"separate bowstring namespace never named Paper");
    Stack arrow=new Stack(new Arrow());arrow.tool.map.put("Accessory",9);
    Stack feather=new Stack(new net.minecraft.item.Item("minecraft:feather")); feather.field_77991_e=0;
    TConstructRegistry.custom=new tconstruct.library.tools.FletchingMaterial(feather);
    Map<?,?> arrowFletching=(Map<?,?>)((List<?>)ToolCapture.describeStack(arrow).get("parts")).get(2);
    ck("fletching".equals(arrowFletching.get("material_kind"))&&"minecraft:feather".equals(arrowFletching.get("material_item"))&&!arrowFletching.containsKey("material_key"),"separate fletching namespace");
    TConstructRegistry.custom=null;
    a.tool.map.put("ToolLevel",Long.valueOf(3));ck(!ToolCapture.describeHeld(p).containsKey("tool_level"),"wrong numeric NBT type rejected");
    a.tool.map.put("ToolLevel",2);
    ToolCapture.reset();step(p,w,1,60);ck(count("equipment_observed")==1&&count("tool_state_observed")==0,"initial observation not upgrade");
    a.tool.map.put("ToolLevel",3);step(p,w,61,80);ck(count("tool_state_observed")==1,"same reference level change");
    ck(last("tool_state_observed").d.get("transition").equals("same_local_stack_reference_state_changed"),"not inferred repair or crafting");
    a.tool.map.put("Damage",21);step(p,w,81,190);ck(count("tool_wear_observed")==1,"wear emitted bounded");
    Stack b=new Stack(h);b.tool.map.put("Head",9);p.field_71071_by.field_70462_a[0]=b;step(p,w,191,215);
    ck(count("equipment_observed")==2&&count("tool_state_observed")==1,"replacement not same tool upgrade");
    ck(last("equipment_observed").d.get("transition").equals("selection_or_stack_changed_not_upgrade"),"explicit replacement semantics");
    p.field_71071_by.field_70461_c=1;p.field_71071_by.field_70462_a[1]=new Stack(new net.minecraft.item.Item("minecraft:dirt"));
    step(p,w,216,235);ck(count("equipment_observed")==3,"deselect existing equipment");
    p.field_71071_by.field_70461_c=2;p.field_71071_by.field_70462_a[2]=new Stack(new net.minecraft.item.Item("minecraft:stone"));step(p,w,236,260);
    ck(count("equipment_observed")==3,"no ordinary held block spam");
    p.field_71071_by.field_70461_c=0;p.field_71093_bK=2;step(p,w,261,320);
    ck(count("equipment_observed")==4&&count("tool_state_observed")==1,"dimension baseline not upgrade");
    ck(!events.toString().contains("private"),"no private arbitrary tag strings");
    System.out.println("TOOL_CAPTURE_CHECK_PASS");
 }
}

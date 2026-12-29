package dev.chronicle;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Stream;

/** Actual Forge annotations and ClientTickEvent objects. Game state comes from isolated SRG fixtures. */
public final class EventDispatchSmoke {
    private static void check(boolean ok, String msg) { if(!ok)throw new AssertionError(msg); }

    public static void main(String[] args) throws Exception {
        Path base = Paths.get(args[0]);
        Minecraft mc = Minecraft.func_71410_x();
        mc.field_71412_D = base.toFile();
        Chronicle mod = new Chronicle();
        Mod annotation = mod.getClass().getAnnotation(Mod.class);
        check(annotation != null,"real Forge @Mod absent");
        check("gtnhchronicle".equals(annotation.modid()),"bad modid");
        check("*".equals(annotation.acceptableRemoteVersions()),"remote server unexpectedly requires mod");
        check("[1.7.10]".equals(annotation.acceptedMinecraftVersions()),"MC version mismatch");
        check(mod.getClass().getMethod("onTick",TickEvent.ClientTickEvent.class).isAnnotationPresent(SubscribeEvent.class),"no Forge tick subscriber");
        cpw.mods.fml.common.eventhandler.ASMEventHandler dispatch = new cpw.mods.fml.common.eventhandler.ASMEventHandler(mod, mod.getClass().getMethod("onTick", TickEvent.ClientTickEvent.class), null);
        TickEvent.ClientTickEvent start = new TickEvent.ClientTickEvent(TickEvent.Phase.START);
        TickEvent.ClientTickEvent end = new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        boolean newSchema=annotation.version().startsWith("2.");
        boolean v21=annotation.version().equals("2.1.0")||annotation.version().equals("2.2.0");
        Path sessions=base.resolve(v21?"gtnh-chronicle/sessions":newSchema?"gtnh-chronicle/v2/sessions":"gtnh-chronicle/sessions");

        dispatch.invoke(end);
        check(!Files.exists(sessions),"created a recording without player/world");
        mc.field_71439_g=new Minecraft.Player();
        mc.field_71441_e=new Object();
        mc.field_71439_g.field_71071_by.field_70462_a[0]=new Item.Stack(new Item("fixture:existing",false),0,1);
        dispatch.invoke(start);
        check(!Files.exists(sessions),"START phase recorded unexpectedly");
        for(int i=0;i<240;i++)dispatch.invoke(end);
        mc.field_71439_g.field_71071_by.field_70462_a[1]=new Item.Stack(new Item("fixture:new_machine", true),17,2);
        for(int i=0;i<120;i++)dispatch.invoke(end);
        if(v21){
            // Real 2.1 bug scenario: cursor pick-up and a simultaneous identity alias
            // never create a material loss/gain event, even after multiple debounce periods.
            Object held=mc.field_71439_g.field_71071_by.field_70462_a[1];
            mc.field_71439_g.field_71071_by.field_70457_g=held;
            for(int i=0;i<25;i++)dispatch.invoke(end);
            mc.field_71439_g.field_71071_by.field_70462_a[1]=null;
            for(int i=0;i<25;i++)dispatch.invoke(end);
            mc.field_71439_g.field_71071_by.field_70462_a[1]=held;
            mc.field_71439_g.field_71071_by.field_70457_g=null;
            for(int i=0;i<25;i++)dispatch.invoke(end);
        }
        if(newSchema){
            mc.field_71439_g.field_71071_by.field_70462_a[1]=new Item.Stack(new Item("fixture:new_machine",true),17,1);
            mc.field_71439_g.field_70165_t=20.5;
            for(int i=0;i<40;i++)dispatch.invoke(end);
        }
        mc.field_71439_g.field_71093_bK=7;
        if(v21)mc.field_71439_g.field_71071_by.field_70462_a[1]=new Item.Stack(new Item("fixture:new_machine",true),17,7);
        for(int i=0;i<80;i++)dispatch.invoke(end);
        mc.field_71441_e=null;mc.field_71439_g=null;
        dispatch.invoke(end);
        Path session=null;
        long deadline=System.nanoTime()+5_000_000_000L;
        while(System.nanoTime()<deadline){
            if(Files.isDirectory(sessions)){
                try(Stream<Path> s=Files.list(sessions)){session=s.findFirst().orElse(null);}
                if(session!=null && Files.isRegularFile(session.resolve("manifest.json"))){
                    String manifest=new String(Files.readAllBytes(session.resolve("manifest.json")),StandardCharsets.UTF_8);
                    if(manifest.contains("\"state\":\"closed\""))break;
                }
            }
            Thread.sleep(20);
        }
        check(session!=null,"journal was not created");
        check(Files.isRegularFile(session.resolve("events.jsonl")),"events file missing");
        String manifest=new String(Files.readAllBytes(session.resolve("manifest.json")),StandardCharsets.UTF_8);
        List<String> rows=Files.readAllLines(session.resolve("events.jsonl"),StandardCharsets.UTF_8);
        String timeline=String.join("\n",rows);
        check(manifest.contains("\"state\":\"closed\""),"writer did not close");
        if(newSchema){
            check(manifest.contains("\"v\":2"),"wrong manifest schema");
            for(String row:rows)check(row.contains("\"v\":2"),"wrong data schema");
        }
        check(timeline.contains("\"type\":\"session_start\""),"missing session start");
        check(timeline.contains("\"type\":\"session_end\""),"missing session end");
        check(timeline.contains("\"type\":\"dimension_changed\""),"missing dimension observation");
        check(!timeline.contains("fixture:existing\""),"existing inventory was falsely reported as new");
        check(timeline.contains("fixture:new_machine"),"new inventory item not sampled");
        int count=0;
        for(String row:rows)if(row.contains("fixture:new_machine") && row.contains("\"type\":\"inventory_first_observed\""))count++;
        check(count==1,"duplicate inventory milestone: "+count);
        if(newSchema){
            boolean gain=false,loss=false,route=false; int deltas=0;
            for(String row:rows){
                if(row.contains("\"type\":\"inventory_delta_observed\"")&&row.contains("fixture:new_machine")){
                    deltas++;
                    if(v21)check(row.contains("\"inventory_scope\":\"main_armor_cursor\""),"new scope missing");
                    gain|=row.contains("\"delta\":2")&&row.contains("\"before_count\":0")&&row.contains("\"count\":2");
                    loss|=row.contains("\"delta\":-1")&&row.contains("\"before_count\":2")&&row.contains("\"count\":1");
                }
                route|=row.contains("\"type\":\"route_sample\"")&&row.contains("\"x\":20.5");
            }
            check(gain&&loss,"same registry/meta gains and subsequent consumption were not observed");
            if(v21)check(deltas==2,"phantom cursor alias or dimension-resync delta: "+deltas);
            check(route,"missing actual observed movement sample");
        }
        check(!timeline.contains("19a4494a-35aa-40b2-b243-243745ca70aa"),"player UUID leaked");
        System.out.println("ACTUAL_FORGE_GENERATED_ASM_EVENT_DISPATCH_PASS events="+rows.size());
    }
}

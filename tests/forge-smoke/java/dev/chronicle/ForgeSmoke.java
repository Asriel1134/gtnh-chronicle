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
public final class ForgeSmoke {
    private static void check(boolean ok, String msg) { if(!ok)throw new AssertionError(msg); }

    public static void main(String[] args) throws Exception {
        Path base = Paths.get(args[0]);
        Minecraft mc = Minecraft.func_71410_x();
        mc.field_71412_D = base.toFile();
        Chronicle mod = new Chronicle();
        Mod annotation = mod.getClass().getAnnotation(Mod.class);
        check(annotation != null,"real Forge @Mod absent");
        check("gtnhchronicle".equals(annotation.modid()),"bad modid");
        check("2.2.0".equals(annotation.version()),"bad release version");
        check("*".equals(annotation.acceptableRemoteVersions()),"remote server unexpectedly requires mod");
        check("[1.7.10]".equals(annotation.acceptedMinecraftVersions()),"MC version mismatch");
        check(mod.getClass().getMethod("onTick",TickEvent.ClientTickEvent.class).isAnnotationPresent(SubscribeEvent.class),"no Forge tick subscriber");
        TickEvent.ClientTickEvent start = new TickEvent.ClientTickEvent(TickEvent.Phase.START);
        TickEvent.ClientTickEvent end = new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        Path sessions=base.resolve("gtnh-chronicle/sessions");

        mod.onTick(end);
        check(!Files.exists(sessions),"created a recording without player/world");
        mc.field_71439_g=new Minecraft.Player();
        mc.field_71441_e=new Object();
        mc.field_71439_g.field_71071_by.field_70462_a[0]=new Item.Stack(new Item("fixture:existing",false),0,1);
        mod.onTick(start);
        check(!Files.exists(sessions),"START phase recorded unexpectedly");
        for(int i=0;i<240;i++)mod.onTick(end);
        mc.field_71439_g.field_71071_by.field_70462_a[1]=new Item.Stack(new Item("fixture:new_machine", true),17,2);
        for(int i=0;i<120;i++)mod.onTick(end);
        // Lower stock of the same item; this is a delta, not a second discovery.
        mc.field_71439_g.field_71071_by.field_70462_a[1]=new Item.Stack(new Item("fixture:new_machine", true),17,1);
        for(int i=0;i<120;i++)mod.onTick(end);
        mc.field_71439_g.field_71093_bK=7;
        for(int i=0;i<40;i++)mod.onTick(end);
        mc.field_71441_e=null;mc.field_71439_g=null;
        mod.onTick(end);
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
        check(timeline.contains("\"type\":\"session_start\""),"missing session start");
        check(timeline.contains("\"type\":\"session_end\""),"missing session end");
        check(timeline.contains("\"type\":\"dimension_changed\""),"missing dimension observation");
        check(rows.stream().noneMatch(r -> r.contains("\"type\":\"inventory_first_observed\"") && r.contains("fixture:existing")),"existing inventory was falsely reported as new");
        check(timeline.contains("fixture:new_machine"),"new inventory item not sampled");
        int count=0;
        for(String row:rows)if(row.contains("\"type\":\"inventory_first_observed\"") && row.contains("fixture:new_machine"))count++;
        check(count==1,"duplicate inventory milestone: "+count);
        check(!timeline.contains("19a4494a-35aa-40b2-b243-243745ca70aa"),"player UUID leaked");
        System.out.println("ACTUAL_FORGE_TICK_FIXTURE_PASS events="+rows.size());
    }
}

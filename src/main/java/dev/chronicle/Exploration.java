package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/** Local observations of movement, locations, survival and selected combat. No packet
 * hooks, world-wide entity scans, player targets, identity capture or kill adjudication. */
final class Exploration {
    private static final int MAX_REGIONS=4096,CELL_SIZE=128;
    private static Object localPlayer,localWorld;private static int dimension=Integer.MIN_VALUE;
    private static Map<String,Object> lastPose,deathPose;
    private static long lastPoseTick=-1,lastHealthTick=-1,lastTravelTick=-100,lastRegionTick=-100;
    private static double health=Double.NaN,firstHealth,minHealth,healthDown,healthUp;
    private static long healthWindowStart=-1;private static int healthSamples;
    private static boolean deadObserved;
    private static final Set<String> regionSeen=new HashSet<>(),itemSeen=new HashSet<>();
    private static final LinkedHashMap<String,Attempts> attacks=new LinkedHashMap<>();
    private static Object watchedTarget;private static String watchedKind;private static long targetUntil=-1;
    private static double targetHealth=Double.NaN;
    private static final Set<String> IMPORTANT=new HashSet<>(Arrays.asList("minecraft:diamond","minecraft:emerald",
        "minecraft:nether_star","minecraft:dragon_egg","minecraft:ghast_tear","minecraft:blaze_rod",
        "minecraft:ender_pearl","minecraft:saddle","minecraft:diamond_horse_armor"));
    private Exploration(){}
    private static final class Attempts{
        final String type;int count;long first,last;
        Attempts(String type,long tick){this.type=type;count=1;first=last=tick;}
    }
    static void reset(){
        localPlayer=null;localWorld=null;dimension=Integer.MIN_VALUE;lastPose=null;deathPose=null;lastPoseTick=-1;lastHealthTick=-1;
        lastTravelTick=-100;lastRegionTick=-100;health=Double.NaN;deadObserved=false;clearHealth();regionSeen.clear();itemSeen.clear();
        attacks.clear();clearTarget();
    }
    private static void clearHealth(){healthWindowStart=-1;healthDown=0;healthUp=0;healthSamples=0;firstHealth=Double.NaN;minHealth=Double.NaN;}
    private static void clearTarget(){watchedTarget=null;watchedKind=null;targetUntil=-1;targetHealth=Double.NaN;}
    private static boolean validPose(Map<String,Object> p){
        for(String k:new String[]{"x","y","z","dim"})if(!(p.get(k) instanceof Number)||!Double.isFinite(((Number)p.get(k)).doubleValue()))return false;
        return true;
    }
    private static double dist(Map<String,Object>a,Map<String,Object>b){
        double dx=dVal(a.get("x"))-dVal(b.get("x")),dy=dVal(a.get("y"))-dVal(b.get("y")),dz=dVal(a.get("z"))-dVal(b.get("z"));
        return Math.sqrt(dx*dx+dy*dy+dz*dz);
    }
    private static Map<String,Object> coords(Map<String,Object> p){return data("x",p.get("x"),"y",p.get("y"),"z",p.get("z"),"dim",p.get("dim"));}
    private static void movement(Map<String,Object> p,long tick,boolean contextChanged,Sink sink){
        if(!validPose(p)){lastPose=null;lastPoseTick=-1;return;}
        if(lastPose!=null&&lastPoseTick>=0){
            long gap=tick-lastPoseTick;boolean differentDim=!Objects.equals(lastPose.get("dim"),p.get("dim"));
            double distance=dist(lastPose,p);
            if(differentDim||(contextChanged&&distance>64)||(gap>0&&gap<=5&&distance>=64)){
                // A discontinuity in local snapshots can be teleport, death/respawn, dimension portal,
                // server position correction or a sampling gap; client cannot tell these apart.
                if(differentDim||tick-lastTravelTick>=20){
                    sink.emit("movement_discontinuity_observed",data("from",coords(lastPose),"to",coords(p),
                        "sample_tick_gap",gap,"distance_blocks",differentDim?null:rounded(distance),
                        "dimension_changed",differentDim,"new_segment",true,
                        "evidence","client_position_discontinuity","cause","unknown_teleport_portal_respawn_or_correction"));
                    lastTravelTick=tick;
                }
            }
        }
        lastPose=coords(p);lastPoseTick=tick;
    }
    private static double liveHealth(Object entity){
        Object h=call(entity,n("func_110143_aJ","getHealth"));
        if(!(h instanceof Number))return Double.NaN;
        double value=dVal(h);return Double.isFinite(value)&&value>=0&&value<=1_000_000?value:Double.NaN;
    }
    private static void flushHealth(long tick,Sink sink){
        if(healthWindowStart<0||healthSamples<=0){clearHealth();return;}
        if(healthDown>0||healthUp>0){
            sink.emit("player_health_change_observed",data("before_health",rounded(firstHealth),"after_health",rounded(health),
                "min_sampled_health",rounded(minHealth),"sampled_decrease",rounded(healthDown),"sampled_recovery",rounded(healthUp),
                "observations",healthSamples,"sample_tick_span",tick-healthWindowStart,
                "evidence","local_player_synced_health_samples","cause","unknown_no_damage_source"));
        }
        clearHealth();
    }
    private static void sampleHealth(Object p,Map<String,Object> pose,long tick,boolean contextChanged,Sink sink){
        double value=liveHealth(p);
        if(!Double.isFinite(value)){clearHealth();health=Double.NaN;lastHealthTick=-1;return;}
        if(contextChanged){flushHealth(tick,sink);health=Double.NaN;lastHealthTick=-1;}
        if(Double.isFinite(health)&&value!=health){
            if(healthWindowStart<0){healthWindowStart=tick;firstHealth=health;minHealth=health;}
            if(value<health)healthDown+=health-value;else healthUp+=value-health;
            minHealth=Math.min(minHealth,value);healthSamples++;
        }
        double before=health;health=value;lastHealthTick=tick;
        boolean gameOver=Production.is(field(mc(),"field_71462_r","currentScreen"),"net.minecraft.client.gui.GuiGameOver");
        if(!deadObserved&&value<=0&&((Double.isFinite(before)&&before>0)||gameOver)){
            flushHealth(tick,sink);deathPose=validPose(pose)?coords(pose):null;deadObserved=true;
            sink.emit("player_death_observed",data("health",value,"evidence",gameOver?"local_game_over_gui":"local_synced_health_reached_zero",
                "cause","unknown_no_damage_source"));
        }else if(deadObserved&&value>0&&!gameOver){
            sink.emit("player_respawn_observed",data("previous_death_location",deathPose,"health",value,
                "evidence","positive_local_health_after_observed_death","cause","respawn_or_health_restoration_observed"));
            deathPose=null;deadObserved=false;
        }
        if(healthWindowStart>=0&&tick-healthWindowStart>=20)flushHealth(tick,sink);
    }
    static void tick(Object p,Object w,long tick,Sink sink){
        if(p==null||w==null)return;
        Map<String,Object> pose=pose(p);int dim=dim(p);
        boolean contextChanged=p!=localPlayer||w!=localWorld||dim!=dimension;
        if(contextChanged){
            // Keep death->respawn clue, but never compare health of unrelated entity objects.
            flushAttacks(tick,sink,true);clearTarget();lastRegionTick=-100;
        }
        localPlayer=p;localWorld=w;dimension=dim;
        movement(pose,tick,contextChanged,sink);sampleHealth(p,pose,tick,contextChanged,sink);
        if(validPose(pose)&&tick-lastRegionTick>=40){
            lastRegionTick=tick;double x=dVal(pose.get("x")),z=dVal(pose.get("z"));
            if(x>=Integer.MIN_VALUE&&x<=Integer.MAX_VALUE&&z>=Integer.MIN_VALUE&&z<=Integer.MAX_VALUE){
                int bx=(int)Math.floor(x),bz=(int)Math.floor(z),cx=Math.floorDiv(bx,CELL_SIZE),cz=Math.floorDiv(bz,CELL_SIZE);
                String key=dim+"|"+cx+"|"+cz;
                if(regionSeen.size()<MAX_REGIONS&&!regionSeen.contains(key)&&Travel.loadedColumn(w,bx,bz)){
                    regionSeen.add(key);sink.emit("location_visit_observed",data("cell_x",cx,"cell_z",cz,"cell_size_blocks",CELL_SIZE,
                        "block_dim",dim,"block_x",bx,"block_y",(int)Math.floor(dVal(pose.get("y"))),"block_z",bz,
                        "first_in_session",true,"evidence","local_position_in_received_chunk","scope","local_grid_visit_not_named_landmark"));
                }
            }
        }
        flushAttacks(tick,sink,false);
        if(watchedTarget!=null&&(tick>targetUntil||field(watchedTarget,"field_70170_p","worldObj")!=w)){clearTarget();}
        else if(watchedTarget!=null&&tick%5==0){
            double value=liveHealth(watchedTarget);
            if(Double.isFinite(value)&&Double.isFinite(targetHealth)&&value<targetHealth){
                sink.emit("combat_target_health_observed",data("entity_type",watchedKind,"before_health",rounded(targetHealth),
                    "after_health",rounded(value),"sampled_decrease",rounded(targetHealth-value),"zero_health_observed",value==0,
                    "evidence","recent_nonplayer_target_client_health_sample","attribution","unknown_not_confirmed_hit_or_kill"));
            }
            if(Double.isFinite(value))targetHealth=value;else clearTarget();
            if(value==0)clearTarget();
        }
    }
    static void attack(Object event,Object p,Object w,long tick,Sink sink){
        if(p==null||w==null||event==null)return;
        Object actor=field(event,"entityPlayer","entity"),target=field(event,"target");
        if(actor!=p||target==null||!Production.is(target,"net.minecraft.entity.EntityLivingBase")||
            Production.is(target,"net.minecraft.entity.player.EntityPlayer")||field(target,"field_70170_p","worldObj")!=w)return;
        Object name=call(cls("net.minecraft.entity.EntityList"),n("func_75621_b","getEntityString"),target);
        // Only the entity registry ID, never a custom name, UUID or other player's identity.
        String kind=name instanceof String&&((String)name).matches("[A-Za-z0-9_.:-]{1,96}")?(String)name:"nonplayer_living";
        Attempts a=attacks.get(kind);if(a==null){
            if(attacks.size()>=16)return;
            a=new Attempts(kind,tick);attacks.put(kind,a);
        }else{a.count=Math.min(4096,a.count+1);a.last=tick;}
        if(watchedTarget!=target){watchedTarget=target;watchedKind=kind;targetHealth=liveHealth(target);}
        targetUntil=tick+200;flushAttacks(tick,sink,false);
    }
    private static void flushAttacks(long tick,Sink sink,boolean all){
        Iterator<Attempts> it=attacks.values().iterator();
        while(it.hasNext()){
            Attempts a=it.next();
            if(all||tick-a.first>=20||tick-a.last>=12||a.count>=4096){
                sink.emit("combat_attempt_observed",data("entity_type",a.type,"local_callbacks",a.count,
                    "sample_tick_span",Math.max(0,a.last-a.first),"evidence","local_forge_attack_callback_group",
                    "attribution","attack_attempt_not_confirmed_hit_or_kill"));it.remove();
            }
        }
    }
    static void finish(long tick,Sink sink){flushHealth(tick,sink);flushAttacks(tick,sink,true);clearTarget();}
    static Map<String,Object> notable(String event,Map<String,Object>d){
        if(!("inventory_first_observed".equals(event)||"inventory_delta_observed".equals(event)))return null;
        if("inventory_delta_observed".equals(event)&&intVal(d.get("delta"),0)<=0)return null;
        Object id=d.get("item");if(!(id instanceof String))return null;int meta=intVal(d.get("meta"),0);
        String s=(String)id;
        boolean selected=IMPORTANT.contains(s)||("minecraft:golden_apple".equals(s)&&meta==1)||("minecraft:skull".equals(s)&&meta==1);
        if(!selected||!itemSeen.add(s+"|"+meta))return null;
        return data("item",s,"meta",meta,"display_name",d.get("display_name"),"inventory_count",d.get("count"),
            "first_in_session",true,"evidence","selected_documentary_item_inventory_observation",
            "attribution","item_present_not_confirmed_combat_loot_reward_or_mined_source");
    }
}

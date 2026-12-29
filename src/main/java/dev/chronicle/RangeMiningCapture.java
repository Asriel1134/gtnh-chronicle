package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Tinkers Construct planar-tool candidate observation. Actual Hammer/Excavator
 * execute AOE server-side; Chronicle observes only received blocks. We require
 * a locally targeted primary removal, same received chunk identity, verified
 * tool geometry and temporally adjacent persistent effective neighbor removal.
 */
final class RangeMiningCapture {
    private static final String HAMMER="tconstruct.items.tools.Hammer",EXCAVATOR="tconstruct.items.tools.Excavator";
    private static final int MAX_PLANS=4, MAX_RADIUS=3, MAX_NEIGHBORS=48, STABLE=12, TIME_WINDOW=6;
    private static final long ARM_TTL=65, HISTORY_TTL=100;
    private static final LinkedHashMap<Pos,Plan> PLANS=new LinkedHashMap<>();
    private static final LinkedHashMap<Pos,Long> PRIMARIES=new LinkedHashMap<>(),CLAIMED=new LinkedHashMap<>();
    private RangeMiningCapture(){}
    static void reset(){PLANS.clear();PRIMARIES.clear();CLAIMED.clear();}
    private static final class Neighbor {
        final Pos pos;final BlockInfo before;long firstAir=-1;BlockInfo after;
        Neighbor(Pos p,BlockInfo b){pos=p;before=b;}
    }
    private static final class Plan {
        final Pos center;final BlockInfo primary;final Object world,chunk,stack;
        final int face,rx,ry,rz,width,height;final Map<String,Object>tool;
        final List<Neighbor> near=new ArrayList<>();
        final long armed;long expiry,primaryChanged=-1;
        boolean primaryConfirmed;
        Plan(Pos center,BlockInfo primary,Object world,Object chunk,Object stack,int face,int rx,int ry,int rz,int width,int height,
             Map<String,Object>tool,long tick){
            this.center=center;this.primary=primary;this.world=world;this.chunk=chunk;this.stack=stack;this.face=face;
            this.rx=rx;this.ry=ry;this.rz=rz;this.width=width;this.height=height;this.tool=tool;armed=tick;expiry=tick+ARM_TTL;
        }
    }
    private static boolean effective(Object item,BlockInfo block){
        return block!=null&&!block.air()&&Boolean.TRUE.equals(call(item,n("isEffective"),block.block,block.meta));
    }
    static void arm(Object player,Object world,Pos center,int face,long tick) {
        if(player==null||world==null||center==null||face<0||face>5||center.y<0||center.y>=256)return;
        Plan known=PLANS.get(center);
        Object stack=call(player,n("func_71045_bC","getCurrentEquippedItem","func_70694_bm","getHeldItem"));
        Object item=call(stack,n("func_77973_b","getItem"));
        if(item==null||!(HAMMER.equals(item.getClass().getName())||EXCAVATOR.equals(item.getClass().getName()))||
                !Boolean.FALSE.equals(call(player,n("func_70093_af","isSneaking")))){
            // If the target is still intact and the local attack/tool no longer
            // qualifies, do not attribute a later ordinary break to this old AOE intent.
            if(known!=null&&!known.primaryConfirmed){BlockInfo b=at(world,center);if(b!=null&&!b.air())PLANS.remove(center);}
            return;
        }
        if(known!=null&&known.world==world&&known.stack==stack&&known.face==face){
            if(!known.primaryConfirmed)known.expiry=tick+ARM_TTL;
            return; // refresh held attack without losing pre-mutation neighbor state
        }
        BlockInfo primary=at(world,center);if(!effective(item,primary))return;
        Map<String,Object>observed=ToolCapture.describeHeld(player);
        if(observed==null||!Boolean.FALSE.equals(observed.get("broken")))return; // source requires a valid unbroken TiC tag
        int radius=intVal(field(item,"breakRadius"),-1),depth=intVal(field(item,"breakDepth"),-1);
        if(radius<1||radius>MAX_RADIUS||depth!=0)return; // exact planar algorithm only
        Object wx=observed.get("aoe_width_expanded"),hy=observed.get("aoe_height_expanded");
        if(!(wx instanceof Boolean)||!(hy instanceof Boolean))return;
        int width=radius+(Boolean.TRUE.equals(wx)?1:0),height=radius+(Boolean.TRUE.equals(hy)?1:0);
        if(width>MAX_RADIUS||height>MAX_RADIUS)return;
        int rx,ry,rz;
        if(face<=1){
            Object yaw=field(player,"field_70177_z","rotationYaw");
            if(width!=height&&(!(yaw instanceof Number)||!Double.isFinite(dVal(yaw))))return;
            int facing=((int)Math.floor(dVal(yaw)*4.0/360.0+0.5))&3;
            boolean alongZ=facing==0||facing==2;
            rx=alongZ?width:height;ry=0;rz=alongZ?height:width;
        }else if(face<=3){rx=width;ry=height;rz=0;}
        else{rx=0;ry=height;rz=width;}
        Object chunk=Travel.receivedChunk(world,center.x,center.z);if(chunk==null)return;
        Map<String,Object>tool=stackDetails(stack,"local_held_tool_identity");
        if(tool==null)return;
        tool.remove("count");
        tool.put("tool_class",item.getClass().getName());
        tool.put("aoe_radius",radius);tool.put("aoe_depth",depth);tool.put("aoe_width_expanded",wx);tool.put("aoe_height_expanded",hy);
        Plan plan=new Plan(center,primary,world,chunk,stack,face,rx,ry,rz,width,height,tool,tick);
        for(int dx=-rx;dx<=rx;dx++) for(int dy=-ry;dy<=ry;dy++) for(int dz=-rz;dz<=rz;dz++){
            if(dx==0&&dy==0&&dz==0)continue;
            Pos p=new Pos(center.x+dx,center.y+dy,center.z+dz,center.d);
            if(p.y<0||p.y>=256||(p.x>>4)!=(center.x>>4)||(p.z>>4)!=(center.z>>4))continue;
            if(Travel.receivedChunk(world,p.x,p.z)!=chunk)continue;
            BlockInfo b=at(world,p);
            if(!effective(item,b)||b.machine>=0)continue;
            if(plan.near.size()>=MAX_NEIGHBORS)break;
            plan.near.add(new Neighbor(p,b));
        }
        if(plan.near.isEmpty())return;
        if(PLANS.size()>=MAX_PLANS&&!PLANS.containsKey(center))PLANS.remove(PLANS.keySet().iterator().next());
        if(known==null||!known.primaryConfirmed)PLANS.put(center,plan);
    }
    static void primaryConfirmed(Pos pos,long changedAt,long tick,BlockInfo before) {
        boundedPut(PRIMARIES,pos,changedAt);
        Plan p=PLANS.get(pos);
        if(p!=null&&!p.primaryConfirmed&&p.primary.same(before)&&changedAt>=p.armed&&tick<=p.expiry+STABLE){
            p.primaryConfirmed=true;p.primaryChanged=changedAt;p.expiry=Math.max(p.expiry,changedAt+STABLE+TIME_WINDOW+4);
        }
    }
    private static void boundedPut(LinkedHashMap<Pos,Long> target,Pos p,long tick) {
        if(target.size()>=256&&!target.containsKey(p))target.remove(target.keySet().iterator().next());
        target.put(p,tick);
    }
    private static void expireHistory(Map<Pos,Long> history,long tick){history.entrySet().removeIf(x->tick-x.getValue()>HISTORY_TTL);}
    private static boolean overlaps(Map<Pos,Long> history,Neighbor n){Long t=history.get(n.pos);return t!=null&&Math.abs(t-n.firstAir)<=TIME_WINDOW*2;}
    static void poll(Object player,Object world,long tick,Sink sink) {
        expireHistory(PRIMARIES,tick);expireHistory(CLAIMED,tick);
        Iterator<Plan>plans=PLANS.values().iterator();
        while(plans.hasNext()){
            Plan p=plans.next();
            if(p.world!=world||p.center.d!=dim(player)||tick>p.expiry||
                    Travel.receivedChunk(world,p.center.x,p.center.z)!=p.chunk){plans.remove();continue;}
            for(Neighbor n:p.near){
                BlockInfo now=at(world,n.pos);
                if(now==null||!now.air()){n.firstAir=-1;n.after=null;continue;}
                if(n.firstAir<0){n.firstAir=tick;n.after=now;}
            }
            if(!p.primaryConfirmed||tick<p.primaryChanged+STABLE+TIME_WINDOW)continue;
            List<Object>changes=new ArrayList<>();
            for(Neighbor n:p.near){
                if(n.firstAir<0||n.after==null||Math.abs(n.firstAir-p.primaryChanged)>TIME_WINDOW||
                        tick-n.firstAir<STABLE||overlaps(PRIMARIES,n)||overlaps(CLAIMED,n)||Game.hasBreakingProbe(n.pos))continue;
                Map<String,Object>d=n.pos.data();n.before.add(d,"before_");n.after.add(d,"after_");
                d.put("confirmation_ticks",tick-n.firstAir);d.put("attribution","nearby_observed_not_confirmed_local");
                changes.add(d);boundedPut(CLAIMED,n.pos,n.firstAir);
            }
            if(!changes.isEmpty()){
                Map<String,Object>d=p.center.data();d.put("primary_block",p.primary.id);d.put("primary_meta",p.primary.meta);
                d.put("primary_counted_separately",true);d.put("tool",p.tool);d.put("tool_signal","exact_tconstruct_planar_harvest_tool");
                d.put("plane",p.ry==0?"xz":p.rx==0?"yz":"xy");d.put("radius",Math.max(p.width,p.height));d.put("width_radius",p.width);d.put("height_radius",p.height);
                d.put("clicked_face",p.face);d.put("candidate_neighbor_count",p.near.size());d.put("neighbor_count",changes.size());d.put("neighbor_changes",changes);
                d.put("same_received_chunk_only",true);d.put("evidence","local_target_and_same_chunk_persistent_neighbor_changes");
                d.put("attribution","nearby_changes_observed_not_confirmed_local");
                sink.emit("range_mining_observed",d);
            }
            plans.remove();
        }
    }
}

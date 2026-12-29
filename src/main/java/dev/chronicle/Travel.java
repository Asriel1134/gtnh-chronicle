package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/** Sparse route and exploration hints from actual nearby client state only. */
final class Travel {
    private static final Set<String> biomes=new HashSet<>();
    private static final Set<String> ores=new HashSet<>();
    private static Map<String,Object> previous;
    private static Object biomeWorld;
    private static int biomeDimension=Integer.MIN_VALUE,pendingId=-1;
    private static long pendingSince=-1,lastBiomeTick=-1;
    private static double lastBiomeX,lastBiomeZ;
    private static final int MIN_BIOME_STABLE_TICKS=8;
    private Travel(){}
    static void reset(){worldChanged();biomes.clear();ores.clear();}
    static void worldChanged(){previous=null;biomeWorld=null;biomeDimension=Integer.MIN_VALUE;lastBiomeTick=-1;clearPendingBiome();}
    private static void clearPendingBiome(){pendingId=-1;pendingSince=-1;}
    static void sample(Object p,Object w,Sink sink){
        Map<String,Object> pose=pose(p);
        if(!(pose.get("x") instanceof Number)||!(pose.get("y") instanceof Number)||!(pose.get("z") instanceof Number)
                ||!(pose.get("dim") instanceof Number))return;
        double x=dVal(pose.get("x")),y=dVal(pose.get("y")),z=dVal(pose.get("z"));
        int dimension=dim(p);
        boolean fresh=previous==null||!Objects.equals(pose.get("dim"),previous.get("dim"));
        double distance=0;
        if(!fresh) {
            double dx=x-dVal(previous.get("x")),dy=y-dVal(previous.get("y")),dz=z-dVal(previous.get("z"));
            distance=Math.sqrt(dx*dx+dy*dy+dz*dz);
        }
        if(fresh||distance>=2) {
            Map<String,Object> route=data("evidence","client_pose_sample","new_segment",fresh||distance>64);
            if(!fresh)route.put("distance_from_previous",rounded(distance));
            // This may be fast travel, teleport, lag correction, or a sampling gap.
            // Never connect sparse points/cross-dimension samples into an asserted path.
            if(distance>64)route.put("gap","discontinuity_or_fast_travel");
            sink.emit("route_sample",route);previous=pose;
        }
    }
    /** Must obtain the received client chunk, never the World biome fallback. Vanilla client
     * providers can return EmptyChunk when missing; EndlessIDs returns Ocean for 0xffff.
     * Require provider identity + actual chunk coordinates and loaded flag, then read the
     * stored column ID (no generator or world biome lookup, and no mutation). */
    static boolean loadedColumn(Object w,int bx,int bz){return receivedChunk(w,bx,bz)!=null;}
    static Object receivedChunk(Object w,int bx,int bz){
        Object provider=call(w,n("func_72863_F","getChunkProvider"));
        if(!Production.is(provider,"net.minecraft.client.multiplayer.ChunkProviderClient"))return null;
        int cx=bx>>4,cz=bz>>4;
        if(!Boolean.TRUE.equals(call(provider,n("func_73149_a","chunkExists"),cx,cz)))return null;
        Object chunk=call(provider,n("func_73154_d","provideChunk"),cx,cz);
        if(chunk==null||Production.is(chunk,"net.minecraft.world.chunk.EmptyChunk")||
                !Boolean.FALSE.equals(call(chunk,n("func_76621_g","isEmpty")))||
                !Boolean.TRUE.equals(field(chunk,"field_76636_d","isChunkLoaded"))||
                intVal(field(chunk,"field_76635_g","xPosition"),Integer.MIN_VALUE)!=cx||
                intVal(field(chunk,"field_76647_h","zPosition"),Integer.MIN_VALUE)!=cz)return null;
        return chunk;
    }
    /** Safe read for EndlessIDs 1.7.4 plus vanilla 1.7.10. Never invoke the old getBiomeArray
     * method: EndlessIDs deliberately crashes its callers when extended IDs are enabled. */
    private static int columnBiome(Object chunk,int bx,int bz){
        int index=((bz&15)<<4)|(bx&15);
        Object ext=call(chunk,n("getBiomeShortArray"));
        if(ext instanceof short[]){short[] values=(short[])ext;if(values.length!=256)return -1;int id=values[index]&0xffff;return id==0xffff?-1:id;}
        Object vanilla=field(chunk,"field_76651_r","blockBiomeArray");
        if(vanilla instanceof byte[]){byte[] values=(byte[])vanilla;if(values.length!=256)return -1;int id=values[index]&255;return id==255?-1:id;}
        return -1;
    }
    static void sampleBiome(Object p,Object w,long tick,Sink sink){
        Object px=field(p,"field_70165_t","posX"),pz=field(p,"field_70161_v","posZ"),pd=field(p,"field_71093_bK","dimension");
        if(!(px instanceof Number)||!(pz instanceof Number)||!(pd instanceof Number)){clearPendingBiome();return;}
        double x=dVal(px),z=dVal(pz);int dimension=intVal(pd,Integer.MIN_VALUE);
        if(!Double.isFinite(x)||!Double.isFinite(z)||x<Integer.MIN_VALUE||x>Integer.MAX_VALUE||z<Integer.MIN_VALUE||z>Integer.MAX_VALUE){clearPendingBiome();return;}
        double dx=x-lastBiomeX,dz=z-lastBiomeZ;
        if(w!=biomeWorld||dimension!=biomeDimension||lastBiomeTick<0||tick<lastBiomeTick||tick-lastBiomeTick>20||dx*dx+dz*dz>64*64)clearPendingBiome();
        if(w==biomeWorld&&dimension==biomeDimension&&tick==lastBiomeTick)return; // same cached observation is not a second sample
        biomeWorld=w;biomeDimension=dimension;lastBiomeTick=tick;lastBiomeX=x;lastBiomeZ=z;
        int bx=(int)Math.floor(x),bz=(int)Math.floor(z); // raw coordinates, not the rounded replay pose
        Object chunk=receivedChunk(w,bx,bz);int id=chunk==null?-1:columnBiome(chunk,bx,bz);
        if(id<0){clearPendingBiome();return;}
        Object biome=call(cls("net.minecraft.world.biome.BiomeGenBase"),n("func_150568_d","getBiome"),id);
        // Registry getter may use a fallback for unknown or out-of-range IDs. Reject it.
        if(intVal(field(biome,"field_76756_M","biomeID"),-1)!=id){clearPendingBiome();return;}
        String key=dimension+"|"+id;
        if(biomes.contains(key)||biomes.size()>=2048){clearPendingBiome();return;}
        if(pendingId!=id||pendingSince<0){pendingId=id;pendingSince=tick;return;}
        if(tick-pendingSince<MIN_BIOME_STABLE_TICKS)return;
        String name=Production.clean(field(biome,"field_76791_y","biomeName"));
        Map<String,Object> d=data("biome_id",id,"evidence","client_received_chunk_column_biome","first_in_session",true,
                "stable_sample_ticks",tick-pendingSince,"block_x",bx,"block_z",bz,"block_dim",dimension,
                "chunk_x",bx>>4,"chunk_z",bz>>4,"biome_id_source","received_chunk_column_array_no_generator");
        if(name!=null)d.put("biome_name",name);
        biomes.add(key);clearPendingBiome();sink.emit("biome_observed",d);
    }
    static void target(Object p,Object w,Sink sink){
        Object m=mc();if(field(m,"field_71462_r","currentScreen")!=null)return;
        Object hit=field(m,"field_71476_x","objectMouseOver");
        if(!"BLOCK".equals(String.valueOf(field(hit,"field_72313_a","typeOfHit"))))return;
        Pos pos=new Pos(intVal(field(hit,"field_72311_b","blockX"),Integer.MIN_VALUE),
                intVal(field(hit,"field_72312_c","blockY"),-1),
                intVal(field(hit,"field_72309_d","blockZ"),Integer.MIN_VALUE),dim(p));
        if(pos.x==Integer.MIN_VALUE||pos.z==Integer.MIN_VALUE)return;
        BlockInfo b=at(w,pos);if(b==null)return;
        watchMachine(pos,b);
        String category=String.valueOf(b.descriptor.get("category"));
        // Registry-name guesses are not ore discoveries. Accept actual GTBlockOre,
        // or vanilla ore IDs, and deduplicate by observed kind + chunk column.
        if(!"ore".equals(category)&&!("minecraft:coal_ore".equals(b.id)||"minecraft:iron_ore".equals(b.id)||
            "minecraft:gold_ore".equals(b.id)||"minecraft:diamond_ore".equals(b.id)||"minecraft:emerald_ore".equals(b.id)||
            "minecraft:lapis_ore".equals(b.id)||"minecraft:redstone_ore".equals(b.id)||"minecraft:lit_redstone_ore".equals(b.id)||
            "minecraft:quartz_ore".equals(b.id)))return;
        String oreKey=pos.d+"|"+(pos.x>>4)+"|"+(pos.z>>4)+"|"+b.id+"|"+
                (b.descriptor.containsKey("ore_material")?b.descriptor.get("ore_material"):b.meta)+"|"+b.descriptor.get("ore_small");
        if(ores.size()>=4096||!ores.add(oreKey))return;
        Map<String,Object>d=pos.data();b.add(d,"");
        d.put("evidence","client_ore_target_observed");d.put("scope","target_block_only_not_mapped_vein_extent");
        d.put("first_kind_in_chunk_in_session",true);
        sink.emit("ore_discovery_observed",d);
    }
}

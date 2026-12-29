package net.minecraft.client.multiplayer;
import java.util.*;import java.util.function.IntSupplier;import net.minecraft.world.chunk.*;
public class ChunkProviderClient {
 public IntSupplier generated;public boolean exists=true;public int requests;
 private final Map<String,Chunk> chunks=new HashMap<>();
 public ChunkProviderClient(){}
 public ChunkProviderClient(IntSupplier biome){generated=biome;}
 public void put(Chunk chunk){chunks.put(chunk.field_76635_g+"|"+chunk.field_76647_h,chunk);}
 public void remove(int x,int z){chunks.remove(x+"|"+z);}
 public boolean func_73149_a(int x,int z){return exists;}
 public Chunk func_73154_d(int x,int z){requests++;if(generated!=null)return new ExtendedBiomeChunk(x,z,generated.getAsInt());Chunk c=chunks.get(x+"|"+z);return c==null?new EmptyChunk(x,z):c;}
}

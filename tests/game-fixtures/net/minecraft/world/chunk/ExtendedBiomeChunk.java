package net.minecraft.world.chunk;
import java.util.Arrays;
public class ExtendedBiomeChunk extends Chunk {
 public final short[] biomeIds=new short[256];
 public ExtendedBiomeChunk(int x,int z,int id){super(x,z,0);field_76651_r=null;Arrays.fill(biomeIds,(short)id);}
 public short[] getBiomeShortArray(){return biomeIds;}
 public byte[] getBiomeArray(){throw new AssertionError("EndlessIDs legacy unsafe API called");}
}

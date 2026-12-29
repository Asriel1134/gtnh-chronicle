package net.minecraft.world.chunk;
import java.util.Arrays;
public class Chunk {
 public int field_76635_g,field_76647_h; public boolean field_76636_d=true;
 public byte[] field_76651_r=new byte[256]; public boolean empty;
 public Chunk(int x,int z,int id){field_76635_g=x;field_76647_h=z;Arrays.fill(field_76651_r,(byte)id);}
 public boolean func_76621_g(){return empty;}
}

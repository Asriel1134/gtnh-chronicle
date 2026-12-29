package net.minecraft.client.multiplayer;
public class ChunkProviderClient {
 public boolean ready=true;public boolean func_73149_a(int x,int z){return true;}
 public Chunk func_73154_d(int x,int z){return new Chunk(x,z,ready);}
 public static final class Chunk { public int field_76635_g,field_76647_h;public boolean field_76636_d;
  public Chunk(int x,int z,boolean r){field_76635_g=x;field_76647_h=z;field_76636_d=r;}
  public boolean func_76621_g(){return !field_76636_d;}
 }
}

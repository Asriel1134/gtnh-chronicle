package net.minecraft.world.biome;
import java.util.*;
public class BiomeGenBase {
 public int field_76756_M;public String field_76791_y;
 public static final Map<Integer,BiomeGenBase> registry=new HashMap<>();
 static {register(0,"Ocean");register(6,"Swamp");register(9,"The End");register(205,"Jade Cliffs");register(500,"Extended Biome");}
 public BiomeGenBase(int id,String name){field_76756_M=id;field_76791_y=name;}
 public static void register(int id,String name){registry.put(id,new BiomeGenBase(id,name));}
 public static BiomeGenBase func_150568_d(int id){return registry.getOrDefault(id,registry.get(0));}
}

package net.minecraft.nbt;
import java.util.*;
public class NBTTagCompound {
 public final Map<String,Object> tags=new HashMap<>();
 public boolean func_74764_b(String k){return tags.containsKey(k);}
 public boolean func_150297_b(String k,int type){Object x=tags.get(k);return type==10?x instanceof NBTTagCompound:type==1?x instanceof Boolean:type==99?x instanceof Number:type==11?x instanceof int[]:false;}
 public NBTTagCompound func_74775_l(String k){return (NBTTagCompound)tags.get(k);}
 public boolean func_74767_n(String k){return Boolean.TRUE.equals(tags.get(k));}
 public int func_74762_e(String k){Object value=tags.get(k);return value instanceof Number?((Number)value).intValue():0;}
 public int[] func_74759_k(String k){return (int[])tags.get(k);}
}

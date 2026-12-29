package dev.chronicle;

import java.lang.reflect.*;
/** Optional bookmark. Never capture ordinary keys or chat. Default key code 0 = unbound. */
final class Key {
  private final Object key;private final Method pressed;
  private Key(Object k,Method p){key=k;pressed=p;}
  static Key create(){try{
    Class<?> kb=Class.forName("net.minecraft.client.settings.KeyBinding");
    Object key=kb.getConstructor(String.class,int.class,String.class).newInstance("key.gtnhchronicle.bookmark",0,"key.categories.gtnhchronicle");
    Class.forName("cpw.mods.fml.client.registry.ClientRegistry").getMethod("registerKeyBinding",kb).invoke(null,key);
    Method m;try{m=kb.getMethod("func_151468_f");}catch(NoSuchMethodException e){m=kb.getMethod("isPressed");}
    return new Key(key,m);
  }catch(Exception | LinkageError ignored){return null;}}
  boolean drain(){boolean hit=false;try{for(int i=0;i<32&&Boolean.TRUE.equals(pressed.invoke(key));i++)hit=true;}catch(Exception | LinkageError ignored){}return hit;}
  static void notice(Object player,String msg){if(player==null)return;try{
    Class<?> c=Class.forName("net.minecraft.util.IChatComponent"), t=Class.forName("net.minecraft.util.ChatComponentText");
    Method m;try{m=player.getClass().getMethod("func_145747_a",c);}catch(NoSuchMethodException e){m=player.getClass().getMethod("addChatMessage",c);}
    m.invoke(player,t.getConstructor(String.class).newInstance(msg));
  }catch(Exception | LinkageError ignored){}}
}

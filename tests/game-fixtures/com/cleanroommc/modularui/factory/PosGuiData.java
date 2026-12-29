package com.cleanroommc.modularui.factory;
import dev.chronicle.GameAdapterCheck.*;
public class PosGuiData {
 private final Object p;private final World w;private final int x,y,z;
 public PosGuiData(Object p,World w,int x,int y,int z){this.p=p;this.w=w;this.x=x;this.y=y;this.z=z;}
 public Object getPlayer(){return p;}public World getWorld(){return w;}public int getX(){return x;}public int getY(){return y;}public int getZ(){return z;}
 public Object getTileEntity(){return w.func_147438_o(x,y,z);}
}

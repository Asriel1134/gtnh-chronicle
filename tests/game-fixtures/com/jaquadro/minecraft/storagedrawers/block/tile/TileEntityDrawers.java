package com.jaquadro.minecraft.storagedrawers.block.tile;
public class TileEntityDrawers {
 public Object field_145850_b;public int field_145851_c=1,field_145848_d=64,field_145849_e=0;
 public final Drawer[] drawers={new Drawer(),new Drawer()};
 public int getDrawerCount(){return drawers.length;}public boolean isDrawerEnabled(int i){return true;}public Drawer getDrawer(int i){return drawers[i];}
 public static class Drawer {public int qty;public Object prototype;public int getStoredItemCount(){return qty;}public Object getStoredItemPrototype(){return prototype;}}
}

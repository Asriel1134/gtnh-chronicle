package net.minecraft.inventory;
import java.util.*;
public class ContainerPlayer {
 public final InventoryCrafting field_75181_e=new InventoryCrafting(4);
 public final InventoryCraftResult field_75179_f=new InventoryCraftResult();
 public final List<FixtureSlot> field_75151_b=new ArrayList<>();public int field_75152_c=0;
 public ContainerPlayer(){field_75151_b.add(new FixtureSlot(field_75179_f,0));for(int i=0;i<4;i++)field_75151_b.add(new FixtureSlot(field_75181_e,i));}
}

package net.minecraft.inventory;
import java.util.*;
public class ContainerWorkbench {
 public final InventoryCrafting field_75162_e=new InventoryCrafting(9);
 public final InventoryCraftResult field_75160_f=new InventoryCraftResult();
 public final List<FixtureSlot> field_75151_b=new ArrayList<>();public int field_75152_c=30;
 public ContainerWorkbench(){field_75151_b.add(new FixtureSlot(field_75160_f,0));for(int i=0;i<9;i++)field_75151_b.add(new FixtureSlot(field_75162_e,i));}
}

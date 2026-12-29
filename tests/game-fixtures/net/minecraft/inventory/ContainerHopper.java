package net.minecraft.inventory;
import java.util.*;
public class ContainerHopper {
 private final FixtureInventory field_94538_a;
 public final List<FixtureSlot> field_75151_b=new ArrayList<>();
 public int field_75152_c=17;
 public ContainerHopper(FixtureInventory inv){field_94538_a=inv;for(int i=0;i<inv.stacks.length;i++)field_75151_b.add(new FixtureSlot(inv,i));}
}

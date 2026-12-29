package net.minecraft.inventory;
import java.util.*;
public class ContainerChest {
 private final FixtureInventory lower;
 public final List<FixtureSlot> field_75151_b=new ArrayList<>();public int field_75152_c=18;
 public ContainerChest(FixtureInventory inv){lower=inv;for(int i=0;i<inv.stacks.length;i++)field_75151_b.add(new FixtureSlot(inv,i));}
 public FixtureInventory func_85151_d(){return lower;}
}

package net.minecraft.inventory;
public class FixtureSlot {
 public final Object field_75224_c;private final int field_75225_a;
 public FixtureSlot(Object inv,int index){field_75224_c=inv;field_75225_a=index;}
 public int getSlotIndex(){return field_75225_a;}
 public Object func_75211_c(){return ((FixtureInventory)field_75224_c).stacks[field_75225_a];}
}

package net.minecraft.inventory;
public class InventoryLargeChest extends FixtureInventory {
 private final Object half;public InventoryLargeChest(Object half){super(54);this.half=half;}
 public boolean func_90010_a(Object inv){return inv==half;}
}

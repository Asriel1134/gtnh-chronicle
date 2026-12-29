package net.minecraft.client;

import java.io.File;
import java.util.UUID;

/** SRG-shaped fixture only, NEVER packaged in the mod or loaded into Minecraft. */
public final class Minecraft {
    private static final Minecraft INSTANCE = new Minecraft();
    public Player field_71439_g;
    public Object field_71441_e;
    public File field_71412_D;
    public static Minecraft func_71410_x() { return INSTANCE; }

    public static final class Player {
        public int field_71093_bK;
        public double field_70165_t = 10.25, field_70163_u = 72, field_70161_v = -11.5;
        public final Inventory field_71071_by = new Inventory();
        private final UUID uuid = UUID.fromString("19a4494a-35aa-40b2-b243-243745ca70aa");
        public UUID func_110124_au() {return uuid;}
    }

    public static final class Inventory {
        public final Object[] field_70462_a = new Object[36];
        public final Object[] field_70460_b = new Object[4];
        public Object field_70457_g;
        public Object func_70445_o(){ return field_70457_g; } // actual SRG InventoryPlayer.getItemStack cursor accessor
    }
}

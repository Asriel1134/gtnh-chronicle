package net.minecraft.item;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

/** SRG-shaped fixture only, never shipped. */
public final class Item {
    public static final Registry field_150901_e = new Registry();
    public final boolean subtypes;
    public Item(String name, boolean subtypes) {this.subtypes=subtypes;field_150901_e.names.put(this,name);}
    public boolean func_77614_k(){return subtypes;}
    public static final class Registry {
        private final Map<Object,String> names=Collections.synchronizedMap(new IdentityHashMap<Object,String>());
        public String func_148750_c(Object o){return names.get(o);}
    }
    public static final class Stack {
        public final int field_77994_a;
        private final Item item;
        private final int meta;
        public Stack(Item item,int meta,int count){this.item=item;this.meta=meta;field_77994_a=count;}
        public Item func_77973_b(){return item;}
        public int func_77960_j(){return meta;}
        public boolean func_77984_f(){return false;}
    }
}

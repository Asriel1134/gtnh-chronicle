package tconstruct.library.tools;
public class ToolCore extends net.minecraft.item.Item {
 public ToolCore(String id){super(id);}
 public int getPartAmount(){return 4;}
 public int getDamage(Object stack){throw new AssertionError("mutating getDamage called");}
}

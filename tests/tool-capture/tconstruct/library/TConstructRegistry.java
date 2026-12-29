package tconstruct.library;
import java.util.*;
import tconstruct.library.tools.ToolMaterial;
public class TConstructRegistry {
 public static HashMap<Integer,ToolMaterial> toolMaterials=new HashMap<>();
 public static Object custom; public static Object getCustomMaterial(int id,Class<?> type){return custom;}
 public static ToolMaterial getMaterial(int id){throw new AssertionError("wood fallback API used");}
}

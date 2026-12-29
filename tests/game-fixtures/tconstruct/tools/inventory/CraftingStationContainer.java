package tconstruct.tools.inventory;
import java.util.*;import net.minecraft.inventory.FixtureSlot;
public class CraftingStationContainer {
 private final Object player,worldObj,logic;private final int posX,posY,posZ;
 public final InventoryCraftingStation craftMatrix;public final InventoryCraftingStationResult craftResult;
 public final List<Object> field_75151_b=new ArrayList<>();public int field_75152_c=31;
 public CraftingStationContainer(Object p,Object w,Object l,int x,int y,int z){
  player=p;worldObj=w;logic=l;posX=x;posY=y;posZ=z;
  craftMatrix=new InventoryCraftingStation(l);craftResult=new InventoryCraftingStationResult(l);
  field_75151_b.add(new FixtureSlot(craftResult,0));for(int i=0;i<9;i++)field_75151_b.add(new FixtureSlot(craftMatrix,i));
  field_75151_b.add(new Object()); // arbitrary side inventory slot must not be inspected
 }
}

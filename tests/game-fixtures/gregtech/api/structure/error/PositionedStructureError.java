package gregtech.api.structure.error;
import java.util.*;import gregtech.api.enums.StructureErrorId;
public class PositionedStructureError implements StructureError{private final int x,y,z;private final List<String> expectedBlocks;public PositionedStructureError(int x,int y,int z,List<String> keys){this.x=x;this.y=y;this.z=z;expectedBlocks=keys;}public StructureErrorId getId(){return StructureErrorId.POSITIONED_ERROR;}public String getDisplayString(){throw new AssertionError("never capture arbitrary display strings");}}

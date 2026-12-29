package tconstruct.library.tools;
public class AOEHarvestTool extends ToolCore {
 public int breakRadius=1,breakDepth=0;public AOEHarvestTool(String id){super(id);}
 public boolean isEffective(net.minecraft.block.Block block,int meta){return !block.name.equals("minecraft:air")&&!block.name.equals("fixture:ineffective");}
}

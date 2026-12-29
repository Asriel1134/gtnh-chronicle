package gregtech.api.metatileentity.implementations;
public class MTEBasicMachine extends MTETieredMachineBlock implements FixtureNames {
 public final Object inventoryHandler=new Object();public int mInputSlotCount=1;public Object[] mOutputItems=new Object[1];
 public final Object fluidIn=new Object(),fluidOut=new Object(); public Object getFluidTank(){return fluidIn;}public Object getFluidOutputTank(){return fluidOut;}
 public int getInputSlot(){return 5;} public int getOutputSlot(){return 6;}
 public boolean allowSelectCircuit(){return false;}public String getLocalNameKey(){return "gt.blockmachines.test.name";}
}

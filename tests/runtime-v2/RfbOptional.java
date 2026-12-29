package audit;
import com.gtnewhorizons.retrofuturabootstrap.Main;
import com.gtnewhorizons.retrofuturabootstrap.RfbSystemClassLoader;
public class RfbOptional {
 public static void main(String[] args) throws Exception {
  Main.compatLoader=(RfbSystemClassLoader)ClassLoader.getSystemClassLoader();
  Main.launchLoader=Main.compatLoader.getChildLoader();
  ClassLoader child=(ClassLoader)Main.launchLoader;
  Thread.currentThread().setContextClassLoader(child);
  Class<?> harness=Class.forName("dev.chronicle.OptionalPresent",true,child);
  Class<?> adapters=Class.forName("dev.chronicle.Adapters",false,child);
  Class<?> packet=Class.forName("com.replaymod.recording.packet.PacketListener",false,child);
  Class<?> bq=Class.forName("betterquesting.questing.QuestDatabase",false,child);
  if(harness.getClassLoader()!=child || adapters.getClassLoader()!=child || packet.getClassLoader()!=child || bq.getClassLoader()!=child)
   throw new AssertionError("not same RFB child");
  if(adapters.getModule().isNamed() || bq.getModule().isNamed() || packet.getModule().isNamed())
   throw new AssertionError("unexpected named module");
  harness.getMethod("main",String[].class).invoke(null,(Object)new String[0]);
  System.out.println("RFB_REAL_CHILD_OPTIONAL_SMOKE_PASS");
 }
}

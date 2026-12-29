package audit;
import com.gtnewhorizons.retrofuturabootstrap.Main;
import com.gtnewhorizons.retrofuturabootstrap.RfbSystemClassLoader;
import java.lang.reflect.Method;
public class RfbEventFixture {
 public static void main(String[] args) throws Exception {
  Main.compatLoader=(RfbSystemClassLoader)ClassLoader.getSystemClassLoader();
  Main.launchLoader=Main.compatLoader.getChildLoader();
  ClassLoader child=(ClassLoader)Main.launchLoader;
  Thread.currentThread().setContextClassLoader(child);
  System.out.println("RFB version="+Main.rfbVersion()+" java="+System.getProperty("java.version")+" child="+child.getClass());
  for(String name: new String[]{"dev.chronicle.FMLScan","dev.chronicle.EventDispatchSmoke"}) {
   Class<?> harness=Class.forName(name,true,child);
   if(harness.getClassLoader()!=child)throw new AssertionError("not RFB child");
   Method run=harness.getMethod("main",String[].class);
   run.invoke(null,(Object)new String[]{name.endsWith("FMLScan")?args[0]:args[1]});
  }
  Class<?> adapters=Class.forName("dev.chronicle.Adapters",false,child);
  Class<?> mod=Class.forName("dev.chronicle.Chronicle",false,child);
  if(adapters.getClassLoader()!=child||mod.getClassLoader()!=child)throw new AssertionError("recorder not in same child");
  if(adapters.getModule().isNamed())throw new AssertionError("mod class is in named module");
  System.out.println("RFB_REAL_CHILD_FORGE_SMOKE_PASS");
 }
}

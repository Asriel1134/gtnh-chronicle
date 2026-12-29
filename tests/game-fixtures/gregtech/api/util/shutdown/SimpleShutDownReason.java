package gregtech.api.util.shutdown;
public class SimpleShutDownReason implements ShutDownReason{final String key;public SimpleShutDownReason(String k){key=k;}public String getID(){return "simple_result";}public String getKey(){return key;}public boolean wasCritical(){return true;}public String getDisplayString(){throw new AssertionError("raw user-facing text not needed");}}

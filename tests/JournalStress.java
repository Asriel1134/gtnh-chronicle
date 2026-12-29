package dev.chronicle;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Exercises the same packaged writer used by the Forge session, including pressure + invalid disk path. */
public final class JournalStress {
 public static void main(String[] args)throws Exception {
   Path root=Paths.get(args[0]);
   Journal j=new Journal(root.resolve("project").resolve("sessions"),1);
   Map<String,Object> pos=Json.obj("dim",0,"x",-1),r=Json.obj("method","unlinked");
   for(int i=0;i<25000;i++)j.append("bookmark",Json.obj("title","=2+2","note","双\"引号\n反斜线\\😀"),pos,r);
   j.close("test_done");if(!j.await(5000)||j.failed)throw new AssertionError("writer failed");
   if(j.dropped.get()<=0)throw new AssertionError("expected dropped events under forced single-slot stress");
   Path bad=root.resolve("file-not-dir");Files.write(bad,new byte[]{1});
   Journal broken=new Journal(bad.resolve("sessions"),1);if(!broken.await(5000)||!broken.failed)throw new AssertionError("failure not isolated");
   System.out.println(j.folder.toString());
 }
}

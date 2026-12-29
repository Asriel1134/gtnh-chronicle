package dev.chronicle;
import java.nio.file.*;
import java.util.*;
/** A legitimately large modded quest catalogue must still produce a parseable row. */
public final class RowBudget {
 public static void main(String[] arg)throws Exception{
  Journal j=new Journal(Paths.get(arg[0]).resolve("budget/sessions"));
  char[] chars=new char[Journal.MAX_ROW_CHARS+500];Arrays.fill(chars,'界');
  String huge=new String(chars);
  if(Json.encodeLimited(Arrays.asList("hello",huge),Journal.MAX_ROW_CHARS)!=null)throw new AssertionError("budget not enforced");
  j.append("quest_completion_observed",Json.obj("title","大型测试任务","quest_id","fixture","conditions",Arrays.asList(huge,huge)),null,null);
  j.close("fixture");if(!j.await(5000)||j.failed)throw new AssertionError("not closed");
  System.out.println(j.folder);
 }
}
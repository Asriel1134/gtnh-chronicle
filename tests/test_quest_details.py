"""Focused BQ enrichment regression using exact public API-shaped doubles, no game/world/network.
Run with actual release JAR as optional first arg, otherwise compiles real Java source.
Uses ECJ from local build cache or CHRONICLE_ECJ. Separate runtime binary API audit stays required.
"""
import ast, os, subprocess, tempfile, sys
from pathlib import Path
root=Path(__file__).resolve().parents[1]
compiler=Path(os.environ.get('CHRONICLE_ECJ',root/'.build/deps/ecj.jar')).resolve()
tree=ast.parse((root/'tests/test_optional_adapters.py').read_text())
raw=next(n.value for n in tree.body if isinstance(n,ast.Assign) and any(getattr(t,'id',None)=='sources' for t in n.targets))
fixtures={k:v for k,v in ast.literal_eval(raw).items() if k.startswith(('betterquesting/','net/minecraft/'))}
fixtures['betterquesting/api/questing/IQuest.java']='''package betterquesting.api.questing;
import java.util.UUID;
public interface IQuest { Object getCompletionInfo(UUID id); default Object getTasks(){return null;} default Object getProperty(Object prop){return "OR";} }'''
fixtures['betterquesting/api/questing/IQuestLine.java']='''package betterquesting.api.questing;
import java.util.*;
public interface IQuestLine extends java.util.Map<UUID,Object>{}'''
fixtures['betterquesting/questing/QuestLineDatabase.java']='''package betterquesting.questing;
import java.util.*;import betterquesting.api.questing.IQuestLine;
public class QuestLineDatabase extends HashMap<UUID,IQuestLine>{public static final QuestLineDatabase INSTANCE=new QuestLineDatabase();}'''
fixtures['betterquesting/api2/utils/QuestTranslation.java']='''package betterquesting.api2.utils;
import java.util.UUID;import betterquesting.api.questing.*;
public class QuestTranslation {
public static String translateQuestName(UUID id,IQuest q){return "真实任务标题";}
public static String translateQuestLineName(UUID id,IQuestLine line){return "第0.5阶 - 蒸汽时代";}}'''
fixtures['betterquesting/api/properties/NativeProps.java']='''package betterquesting.api.properties;
public class NativeProps{public static final Object LOGIC_TASK=new Object();}'''
fixtures['net/minecraft/item/Item.java']=(root/'tests/game-fixtures/net/minecraft/item/Item.java').read_text()
fixtures['bq_standard/tasks/TaskRetrieval.java']='''package bq_standard.tasks;
import java.util.*;
public class TaskRetrieval{public List<Object> requiredItems=new ArrayList<>();public boolean partialMatch=true,ignoreNBT=false,consume=true,requireOnlyOneItem=true;
public Map<UUID,int[]> data=new HashMap<>();public String getFactoryID(){return "bq_standard:retrieval";}
public int[] getUsersProgress(UUID id){int[] x=data.get(id);return x!=null?x:new int[requiredItems.size()];}}'''
fixtures['bq_standard/tasks/TaskOptionalRetrieval.java']='''package bq_standard.tasks;
public class TaskOptionalRetrieval extends TaskRetrieval{public String getFactoryID(){return "bq_standard:optional_retrieval";}}'''
fixtures['bq_standard/tasks/TaskCrafting.java']='''package bq_standard.tasks;
public class TaskCrafting extends TaskRetrieval{public boolean allowCraft=true,allowSmelt=false;public String getFactoryID(){return "bq_standard:crafting";}}'''
fixtures['bq_standard/tasks/TaskFluid.java']='''package bq_standard.tasks;
import java.util.*;
public class TaskFluid{public List<Object> requiredFluids=new ArrayList<>();public String getFactoryID(){return "bq_standard:fluid";} public int[] getUsersProgress(UUID id){return new int[]{0};}}'''
fixtures['bq_standard/tasks/TaskHunt.java']='''package bq_standard.tasks;
import java.util.UUID;
public class TaskHunt{public String idName="Zombie",damageType=""; public int required=3;public boolean ignoreNBT=true,subtypes=true;public String getFactoryID(){return "bq_standard:hunt";}public Integer getUsersProgress(UUID id){return 0;}}'''
fixtures['bq_standard/tasks/TaskLocation.java']='''package bq_standard.tasks;
public class TaskLocation{public boolean hideInfo=true;public String name="secret location";public int dim=42;public String getFactoryID(){return "bq_standard:location";}}'''
fixtures['dev/chronicle/QuestDetailsCheck.java']='''package dev.chronicle;
import java.util.*;import betterquesting.api.questing.*;import betterquesting.questing.*;import betterquesting.storage.NameCache;import net.minecraft.entity.player.EntityPlayer;import net.minecraft.item.Item;import bq_standard.tasks.*;
public class QuestDetailsCheck {
 static int checks;
 static void check(boolean condition,String name){checks++;if(!condition)throw new AssertionError(name);}
 public static class Line extends HashMap<UUID,Object> implements IQuestLine{}
 public static class Entry {int i;Object task;Entry(int i,Object t){this.i=i;this.task=t;}public int getID(){return i;}public Object getValue(){return task;}}
 public static class Tasks {List<Entry> e=new ArrayList<>();public List<Entry> getEntries(){return e;}}
 public static class Quest implements IQuest {public Tasks tasks=new Tasks();public Object getCompletionInfo(UUID u){return null;}public Object getTasks(){return tasks;}public Object getProperty(Object prop){return "OR";}}
 public static class Stack {public final int m;public final boolean tagged; Stack(int m,boolean t){this.m=m;tagged=t;}public Item func_77973_b(){return new Item("gregtech:gt.metaitem.01");}public int func_77960_j(){return m;}public boolean func_77942_o(){return tagged;}}
 public static class Big {public int stackSize=256;String ore;Stack s;Big(int m,String ore,boolean tag){this.s=new Stack(m,tag);this.ore=ore;}public Stack getBaseStack(){return s;}public String getOreDict(){return ore;}}
 public static class Fluid {public int amount=4000; public FluidName getFluid(){return new FluidName();}}public static class FluidName {public String getName(){return "water";}}
 public static class Custom {public String getFactoryID(){return "custom:mystery";} public int[] getUsersProgress(UUID u){throw new AssertionError("unverified custom method called");}}
 static Set<String> set(UUID...ids){Set<String> out=new HashSet<>();for(UUID id:ids)out.add(id.toString());return out;}
 public static void main(String[] args){
   EntityPlayer p=new EntityPlayer();p.serverUuid=UUID.randomUUID();p.localUuid=UUID.randomUUID();NameCache.INSTANCE.names.put(p.serverUuid,"never export this name");
   UUID a=new UUID(0,44),b=new UUID(0,32),missing=new UUID(0,99999),steam=new UUID(0,2),multi=new UUID(0,12);Quest qa=new Quest(),qb=new Quest();
   QuestDatabase.INSTANCE.put(a,qa);QuestDatabase.INSTANCE.put(b,qb);
   Line x=new Line(),y=new Line();x.put(a,new Object());x.put(b,new Object());x.put(missing,new Object());y.put(a,new Object());QuestLineDatabase.INSTANCE.put(steam,x);QuestLineDatabase.INSTANCE.put(multi,y);
   QuestDetails.ChapterSnapshot snap=QuestDetails.snapshot(set(a));
   check(snap!=null && snap.totalDefined==2 && snap.rows.size()==2,"actual definitions");
   check(snap.rows.get(0).get("stage").equals("Steam"),"exact stage chapter UUID");
   check(snap.rows.get(0).get("total_defined").equals(2),"missing chapter entry excluded");
   check(snap.rows.get(0).get("completed_observed").equals(1),"completed count");
   check(snap.byQuest.get(a.toString()).size()==2,"cross chapter membership retained");
   check(!snap.byQuest.containsKey(missing.toString()),"missing quest not invented");
   check(QuestDetails.baseline(1,"sync",snap).get("chapter_stats").equals(snap.rows),"baseline chapter stats");
   TaskRetrieval retrieval=new TaskRetrieval();retrieval.requiredItems.add(new Big(17032,"plateIron",false));retrieval.requiredItems.add(new Big(17033,"",true));qa.tasks.e.add(new Entry(7,retrieval));
   TaskOptionalRetrieval optional=new TaskOptionalRetrieval();optional.requiredItems.add(new Big(3,"",false));qa.tasks.e.add(new Entry(9,optional));
   TaskCrafting craft=new TaskCrafting();for(int i=0;i<104;i++)craft.requiredItems.add(new Big(i,"",false));qa.tasks.e.add(new Entry(11,craft));
   TaskFluid fluid=new TaskFluid();fluid.requiredFluids.add(new Fluid());qa.tasks.e.add(new Entry(12,fluid));qa.tasks.e.add(new Entry(13,new TaskHunt()));qa.tasks.e.add(new Entry(14,new TaskLocation()));qa.tasks.e.add(new Entry(15,new Custom()));
   Map<String,Object> observed=QuestDetails.completion(a.toString(),snap);String json=Json.encode(observed);
   check(observed.get("title").equals("真实任务标题")&&observed.get("task_logic").equals("OR"),"real title/logic");
   List<Map<String,Object>> cs=(List<Map<String,Object>>)observed.get("conditions");check(cs.size()==7,"all task kinds present");
   check(cs.get(0).get("task_index").equals(7)&&cs.get(0).get("requireOnlyOneItem").equals(true),"task identifiers/logic flags");
   List<Map<String,Object>> items=(List<Map<String,Object>>)cs.get(0).get("requirements");
   check(items.get(0).get("required_count").equals(256),"big stack exact count");check(items.get(0).get("meta").equals(17032),"metadata exact");
   check(items.get(0).get("ore_dict").equals("plateIron"),"ore dict");check(items.get(0).containsKey("display_name")&&!items.get(1).containsKey("display_name"),"NBT-bearing labels excluded");
   check(cs.get(1).get("optional").equals(true),"optional retrieval remains optional");check(((List<?>)cs.get(2).get("requirements")).size()==104,"all 104 real maximum-sized task fixture requirements");
   check(((List<?>)cs.get(3).get("fluid_requirements")).size()==1,"fluid requirement");check(cs.get(4).get("required_count").equals(3),"hunt count");
   check(!json.contains("secret location")&&!json.contains("never export this name")&&!json.contains(p.serverUuid.toString()),"privacy and hidden info");
   check(cs.get(6).size()==2,"unknown type only");
   List<Map<String,Object>> emitted=new ArrayList<>();List<String> types=new ArrayList<>();Sink sink=(type,data)->{types.add(type);emitted.add(data);};
   p.cache.visible.add(a);retrieval.data.put(p.serverUuid,new int[]{1,0});retrieval.data.put(p.localUuid,new int[]{999,999});
   QuestDetails.reset();QuestDetails.sample(p,Collections.emptySet(),sink);check(types.isEmpty(),"first partial sample silent");
   QuestDetails.sample(p,Collections.emptySet(),sink);check(types.isEmpty(),"identical partial sample silent");
   retrieval.data.put(p.serverUuid,new int[]{2,0});QuestDetails.sample(p,Collections.emptySet(),sink);
   check(types.equals(Collections.singletonList("quest_condition_progress_observed")),"single personal delta");
   Map<String,Object> ev=emitted.get(0);check(ev.get("observed_counts").equals(Arrays.asList(2,0))&&ev.get("previous_counts").equals(Arrays.asList(1,0)),"server BQ identity and exact counts");
   check(!Json.encode(ev).contains("999")&&!Json.encode(ev).contains(p.serverUuid.toString()),"unrelated progress not exported");
   QuestDetails.sample(p,Collections.emptySet(),sink);check(types.size()==1,"duplicate sample no event");
   QuestDetails.reset();retrieval.data.put(p.serverUuid,new int[]{3,3});QuestDetails.sample(p,Collections.emptySet(),sink);check(types.size()==1,"new baseline after resync silent");
   retrieval.data.put(p.serverUuid,new int[]{4,4});QuestDetails.sample(p,set(a),sink);check(types.size()==1,"completed quest not sampled");
   QuestDetails.changedChapters(Collections.emptySet(),set(a),snap,sink);check(types.size()==2&&types.get(1).equals("quest_chapter_progress_observed"),"one chapter count update");
   check(((List<?>)emitted.get(1).get("chapters")).size()==2,"both chapters affected");
   QuestDetails.changedChapters(set(a),set(a),snap,sink);check(types.size()==2,"no chapter count duplicate");
   Set<String> seen=set(a);check(QuestDetails.fresh(set(a),set(a,b),seen).equals(Collections.singletonList(b.toString())),"new completion");check(QuestDetails.fresh(set(a),set(a,b),seen).isEmpty(),"dedup after revocation/resync");
   List<String> massive=new ArrayList<>();for(int i=0;i<129;i++)massive.add(new UUID(0,10000+i).toString());Map<String,Object> batch=QuestDetails.batch(massive,snap);check(((List<?>)batch.get("quests")).size()==64&&batch.get("count").equals(129)&&batch.get("truncated").equals(true),"bounded bulk sync");
   TaskCrafting overflow=new TaskCrafting();for(int i=0;i<128;i++)overflow.requiredItems.add(new Big(i,"",false));qa.tasks.e.add(new Entry(16,overflow));Map<String,Object> bounded=QuestDetails.completion(a.toString(),snap);
   check(bounded.get("conditions_truncated").equals(true),"combined requirement cap explicit");int total=0;for(Map<String,Object> c:(List<Map<String,Object>>)bounded.get("conditions")){Object req=c.get("requirements");if(req instanceof List)total+=((List<?>)req).size();Object fl=c.get("fluid_requirements");if(fl instanceof List)total+=((List<?>)fl).size();}check(total==128,"all tasks share one bounded budget");
   Map<String,Object> compact=QuestDetails.batch(Arrays.asList(a.toString(),b.toString()),snap);check(compact.get("conditions_included").equals(false)&&!((Map<?,?>)((List<?>)compact.get("quests")).get(0)).containsKey("conditions"),"batch compact not repeated definitions");
   QuestDetails.reset();System.out.println("Quest detail checks passed: "+checks);
 }
}'''
with tempfile.TemporaryDirectory(prefix='chronicle-quest-test-') as td:
    tmp=Path(td);files=[]
    for name,src in fixtures.items():
        f=tmp/'src'/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(src,encoding='utf8');files.append(f)
    if len(sys.argv)>1:
        cp=str(Path(sys.argv[1]).resolve()); code=[]
    else:
        deps=root/'.build/deps';cp=os.pathsep.join(map(str,[deps/'forge.jar',deps/'guava.jar',deps/'log4j-api.jar']));code=list((root/'src/main/java/dev/chronicle').glob('*.java'))
    out=tmp/'out';out.mkdir()
    subprocess.run(['java','-jar',str(compiler),'-8','-proc:none','-nowarn','-encoding','UTF-8','-cp',cp,'-d',str(out),*map(str,code+files)],check=True)
    subprocess.run(['java','-cp',str(out)+os.pathsep+cp,'dev.chronicle.QuestDetailsCheck'],check=True)

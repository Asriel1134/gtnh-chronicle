"""2.2 BetterQuesting local claim flags + reward definition regression.
Pass release JAR path to exercise packaged bytecode, or compile integrated sources.
No server, game process, NBT serialization or private sample data.
"""
from pathlib import Path
import ast,os,subprocess,sys,tempfile
root=Path(__file__).resolve().parents[1]
compiler=Path(os.getenv('CHRONICLE_ECJ',str(root/'.build/deps/ecj.jar'))).resolve()
tree=ast.parse((root/'tests/test_optional_adapters.py').read_text())
raw=next(n.value for n in tree.body if isinstance(n,ast.Assign) and any(getattr(t,'id',None)=='sources' for t in n.targets))
fixtures={k:v for k,v in ast.literal_eval(raw).items() if k.startswith(('betterquesting/','net/minecraft/'))}
fixtures['net/minecraft/item/Item.java']=(root/'tests/game-fixtures/net/minecraft/item/Item.java').read_text()
fixtures['net/minecraft/nbt/NBTTagCompound.java']='''package net.minecraft.nbt;
import java.util.*;public class NBTTagCompound{public final Map<String,Object> fields=new HashMap<>();public boolean func_150297_b(String key,int type){if(!key.equals("claimed")&&!key.equals("rewardForfeited"))throw new AssertionError("unexpected private field access");return type==1&&fields.get(key) instanceof Boolean;}
public boolean func_74767_n(String key){return Boolean.TRUE.equals(fields.get(key));} public void put(String k,Object v){fields.put(k,v);}public String toString(){throw new AssertionError("raw completion NBT serialized");}}'''
fixtures['betterquesting/api/questing/IQuest.java']='''package betterquesting.api.questing;import java.util.UUID;public interface IQuest{Object getCompletionInfo(UUID id);Object getRewards(); default boolean hasClaimed(UUID u){throw new AssertionError("global/empty reward claim path must not be used");}}'''
fixtures['bq_standard/rewards/RewardItem.java']='''package bq_standard.rewards;import java.util.*;public class RewardItem {public List<Object> items=new ArrayList<>();public String getFactoryID(){return "bq_standard:item";}public List<Object> getItemOutputs(){return items;}public boolean isIgnoreDisabled(){return false;}}'''
fixtures['bq_standard/rewards/RewardChoice.java']='''package bq_standard.rewards;import java.util.*;public class RewardChoice {public List<Object> choices=new ArrayList<>();public String getFactoryID(){return "bq_standard:choice";}public int getSelecton(UUID id){throw new AssertionError("choice selection is not verified delivery");}}'''
fixtures['bq_standard/rewards/RewardXP.java']='''package bq_standard.rewards;public class RewardXP{public int amount=5;public boolean levels=true;public String getFactoryID(){return "bq_standard:xp";}}'''
fixtures['bq_standard/rewards/RewardQuestCompletion.java']='''package bq_standard.rewards;import java.util.UUID;public class RewardQuestCompletion{public UUID questNum=new UUID(0,999);public String getFactoryID(){return "bq_standard:questcompletion";}}'''
fixtures['dev/chronicle/RewardClaimsCheck.java']='''package dev.chronicle;
import java.util.*;import java.lang.reflect.*;import betterquesting.api.questing.IQuest;import betterquesting.questing.QuestDatabase;import betterquesting.storage.NameCache;import bq_standard.rewards.*;import net.minecraft.entity.player.EntityPlayer;import net.minecraft.nbt.NBTTagCompound;import net.minecraft.item.Item;
public class RewardClaimsCheck {
 static int checks;static void ck(boolean yes,String message){checks++;if(!yes)throw new AssertionError(message);}
 static List<String> types=new ArrayList<>();static List<Map<String,Object>> rows=new ArrayList<>();static Sink sink=(t,d)->{types.add(t);rows.add(d);};
 static Map<String,Object> last(String t){return rows.get(types.lastIndexOf(t));}static int events(String t){return Collections.frequency(types,t);}
 public static class Entry{final int id;final Object value;Entry(int i,Object v){id=i;value=v;}public int getID(){return id;}public Object getValue(){return value;}}
 public static class Store{List<Entry> entries=new ArrayList<>();public List<Entry> getEntries(){return entries;}}
 public static class Quest implements IQuest {Map<UUID,NBTTagCompound> progress=new HashMap<>();Store rewards=new Store();public Object getCompletionInfo(UUID id){return progress.get(id);}public Object getRewards(){return rewards;}}
 public static class Stack{final int meta;final boolean tagged;Stack(int m,boolean t){meta=m;tagged=t;}public Item func_77973_b(){return new Item("gregtech:gt.metaitem.01");}public int func_77960_j(){return meta;}public boolean func_77942_o(){return tagged;}}
 public static class Big{public final int stackSize;final Stack stack;Big(int n,int m,boolean tag){stackSize=n;stack=new Stack(m,tag);}public Stack getBaseStack(){return stack;}public String getOreDict(){return "";}}
 static NBTTagCompound flag(Object claimed,boolean forfeited){NBTTagCompound tag=new NBTTagCompound();tag.put("claimed",claimed);tag.put("rewardForfeited",forfeited);tag.put("private","PRIVATE_COMPLETION_DATA");return tag;}
 static void age(String field)throws Exception{Field f=Adapters.class.getDeclaredField(field);f.setAccessible(true);f.setLong(null,System.nanoTime()-16_000_000_000L);}
 static Set<String> sample(EntityPlayer player){return Adapters.quests(player);}
 static void observe(Set<String> completed){QuestDetails.observeRewardClaims(completed,Adapters.rewardStates(),sink);}
 static Quest add(UUID qid,EntityPlayer p,Object claimed,boolean forfeited){Quest q=new Quest();if(claimed!=null)q.progress.put(p.serverUuid,flag(claimed,forfeited));QuestDatabase.INSTANCE.put(qid,q);p.cache.visible.add(qid);return q;}
 static void addReward(Quest q,int amount){RewardItem r=new RewardItem();r.items.add(new Big(amount,17032,false));q.rewards.entries.add(new Entry(0,r));}
 public static void main(String[] args)throws Exception{
  EntityPlayer player=new EntityPlayer();player.localUuid=UUID.randomUUID();player.serverUuid=UUID.randomUUID();NameCache.INSTANCE.names.put(player.serverUuid,"private_user_name");
  UUID a=new UUID(0,44),b=new UUID(0,45),c=new UUID(0,46),d=new UUID(0,47),e=new UUID(0,48),f=new UUID(0,49),g=new UUID(0,50);
  Quest old=add(a,player,true,false), unclaimed=add(b,player,false,false), newQuest=add(c,player,null,false), forfeited=add(d,player,false,false), noReward=add(e,player,false,false), unknown=add(f,player,"true",false), foreign=add(g,player,null,false);
  foreign.progress.put(player.localUuid,flag(true,false));addReward(old,1);
  RewardItem fixed=new RewardItem();fixed.items.add(new Big(64,17032,false));fixed.items.add(new Big(8,17033,true));unclaimed.rewards.entries.add(new Entry(1,fixed));
  RewardChoice choice=new RewardChoice();choice.choices.add(new Big(3,1,false));choice.choices.add(new Big(4,2,false));unclaimed.rewards.entries.add(new Entry(2,choice));
  unclaimed.rewards.entries.add(new Entry(3,new RewardXP()));unclaimed.rewards.entries.add(new Entry(4,new RewardQuestCompletion()));
  addReward(newQuest,5);addReward(forfeited,1);addReward(unknown,2);
  QuestDetails.reset();Adapters.resetQuests();
  ck(sample(player)==null&&Adapters.rewardStates()==null,"initial claim/login snapshot silent");age("candidateSince");age("claimSince");
  ck(sample(player)==null&&Adapters.rewardStates()==null,"second startup poll silent");Set<String> completed=sample(player);ck(completed!=null&&Adapters.rewardStates()!=null,"stable three polls and grace");
  observe(completed);ck(events("quest_reward_baseline")==1&&events("quest_reward_claim_state_observed")==0,"already claimed only baseline");
  Map<String,Object> base=last("quest_reward_baseline");ck(base.get("claimed_count").equals(1)&&base.get("unclaimed_count").equals(3)&&base.get("unknown_count").equals(1),"typed flags only, foreign UUID ignored");
  ck(!Adapters.rewardStates().containsKey(g.toString())&&!Adapters.rewardStates().containsKey(f.toString()),"foreign identity/malformed claim flag excluded");
  unclaimed.progress.put(player.serverUuid,flag(true,false));completed=sample(player);observe(completed);ck(events("quest_reward_claim_state_observed")==1,"observed unclaimed→claimed transition");
  Map<String,Object> claim=last("quest_reward_claim_state_observed");ck(claim.get("recipient_verified").equals(false)&&claim.get("attribution").equals("unknown_party_or_admin_sync_possible"),"shared claim not actual delivered reward");
  ck(claim.get("previous_claim_state").equals("unclaimed")&&claim.get("observed_claim_transition").equals(true),"prior unclaimed known");
  List<?> defs=(List<?>)claim.get("reward_definitions");ck(defs.size()==4,"four supported reward definitions");
  Map<?,?> fixedDef=(Map<?,?>)defs.get(0);List<?> items=(List<?>)fixedDef.get("items");ck(((Map<?,?>)items.get(0)).get("configured_count").equals(64),"configured amount recorded not actual received");
  ck(!((Map<?,?>)items.get(1)).containsKey("display_name"),"tagged reward labels excluded");
  Map<?,?> choiceDef=(Map<?,?>)defs.get(1);ck(((List<?>)choiceDef.get("choices")).size()==2&&choiceDef.get("choice_selected_unknown").equals(true),"choice alternatives, no selected/delivery inference");
  ck(((Map<?,?>)defs.get(2)).get("experience_as_levels").equals(true)&&((Map<?,?>)defs.get(3)).get("target_quest_id").equals(new UUID(0,999).toString()),"XP and quest unlock definitions");
  ck(!Json.encode(claim).contains("PRIVATE_COMPLETION_DATA")&&!Json.encode(claim).contains(player.serverUuid.toString())&&!Json.encode(claim).contains("private_user_name"),"no private raw data");
  observe(sample(player));ck(events("quest_reward_claim_state_observed")==1,"duplicates suppressed");
  newQuest.progress.put(player.serverUuid,flag(true,false));observe(sample(player));ck(events("quest_reward_claim_state_observed")==2&&last("quest_reward_claim_state_observed").get("observation_context").equals("completion_and_claim_newly_visible_same_poll"),"new completion and claim both first observed, order unknown");
  forfeited.progress.put(player.serverUuid,flag(true,true));observe(sample(player));ck(events("quest_reward_state_observed")==1&&last("quest_reward_state_observed").get("claim_state").equals("forfeited"),"forfeited flag has priority, not collected");
  noReward.progress.put(player.serverUuid,flag(true,false));observe(sample(player));ck(events("quest_reward_claim_state_observed")==2&&last("quest_reward_state_observed").get("reward_definition_count").equals(0),"empty quest never counts as reward delivery");
  unknown.progress.put(player.serverUuid,flag(true,false));observe(sample(player));ck(events("quest_reward_claim_state_observed")==2&&last("quest_reward_state_observed").get("observation_context").equals("previous_claim_state_unavailable"),"unknown earlier flag not a new true transition");
  unclaimed.progress.put(player.serverUuid,flag(false,false));completed=sample(player);ck(completed!=null&&Adapters.rewardStates()==null,"claim regression independently resets reward readiness");observe(completed);age("claimSince");
  observe(sample(player));observe(sample(player));ck(events("quest_reward_baseline")==2&&events("quest_reward_claim_state_observed")==2,"fresh stable repeat/reset baseline, no historical replay");
  unclaimed.progress.put(player.serverUuid,flag(true,false));observe(sample(player));ck(events("quest_reward_claim_state_observed")==3,"later actual observed unclaimed→claimed cycle");
  Set<String> manyCompleted=new HashSet<>();Map<String,String> manyOld=new LinkedHashMap<>(),manyNew=new LinkedHashMap<>();for(int i=0;i<100;i++){String id=new UUID(0,10000+i).toString();manyCompleted.add(id);manyOld.put(id,"unclaimed");manyNew.put(id,"claimed");}
  QuestDetails.reset();QuestDetails.observeRewardClaims(manyCompleted,manyOld,sink);QuestDetails.observeRewardClaims(manyCompleted,manyNew,sink);Map<String,Object> batch=last("quest_reward_claim_batch_observed");ck(batch.get("count").equals(100)&&((List<?>)batch.get("quests")).size()==64&&batch.get("truncated").equals(true)&&batch.get("reward_definitions_included").equals(false),"large sync batch compact, no per-item claims inferred");
  net.minecraft.client.Minecraft.instance.integrated=true;ck(sample(player)==null&&Adapters.rewardStates()==null,"integrated server fails closed");
  System.out.println("Reward claim checks passed: "+checks);
 }
}'''
with tempfile.TemporaryDirectory(prefix='chronicle-reward-test-') as td:
    tmp=Path(td);files=[]
    for name,src in fixtures.items():
        f=tmp/'src'/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(src,encoding='utf8');files.append(f)
    if len(sys.argv)>1:cp=str(Path(sys.argv[1]).resolve());source=[]
    else:
        deps=root/'.build/deps';cp=os.pathsep.join(str(deps/n) for n in ('forge.jar','guava.jar','log4j-api.jar'));source=list((root/'src/main/java/dev/chronicle').glob('*.java'))
    out=tmp/'out';out.mkdir();subprocess.run(['java','-jar',str(compiler),'-8','-proc:none','-nowarn','-encoding','UTF-8','-cp',cp,'-d',str(out),*map(str,source+files)],check=True)
    subprocess.run(['java','-cp',str(out)+os.pathsep+cp,'dev.chronicle.RewardClaimsCheck'],check=True)

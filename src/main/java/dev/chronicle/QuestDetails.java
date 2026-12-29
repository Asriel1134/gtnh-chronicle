package dev.chronicle;

import java.util.*;

/** Additional BetterQuesting 3.8.96-GTNH client observations. Called only when Adapters.quests()
 * has already passed its dedicated-client, identity, visibility, revision and stability checks.
 * Never read NBT, task text descriptions, completed users other than the local player, or save files.
 * No copied questbook data is bundled; labels, conditions and chapter memberships are runtime definitions.
 */
final class QuestDetails {
    private QuestDetails() {}
    private static final int MAX_CHAPTERS=128, MAX_QUESTS=10000, MAX_TASKS=32, MAX_REQUIREMENTS=128, MAX_REQUIREMENTS_PER_QUEST=128, MAX_MEMBERSHIPS=20000;
    private static final int SAMPLE_QUESTS=24, MAX_PROGRESS_RECORDS=12, MAX_PROGRESS_CACHE=2048;
    private static int sampleCursor=0;
    private static Map<String,String> rewardBaseline;
    private static Set<String> rewardCompleted;
    private static final int MAX_REWARD_DEFINITIONS=32, MAX_REWARD_ITEMS=128;
    private static final LinkedHashMap<String, List<Integer>> progress = new LinkedHashMap<String,List<Integer>>(64,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,List<Integer>> eldest) {return size()>MAX_PROGRESS_CACHE;}
    };
    private static final Map<String,String> STAGES = new HashMap<>();
    static {
        // Fixed *chapter* UUIDs in official GTNH 2.9.3 definitions, not an unlock detector.
        String[] early={"Stone","Steam","LV","MV","HV","EV","IV","LuV"};
        for(int i=0;i<early.length;i++)STAGES.put(new UUID(0,i+1).toString(),early[i]);
        STAGES.put(new UUID(0,30).toString(),"ZPM"); STAGES.put(new UUID(0,45).toString(),"UV");
        STAGES.put(new UUID(0,46).toString(),"UHV");
        STAGES.put(new UUID(1150253468108537981L,-8138493306877525999L).toString(),"UEV");
        STAGES.put(new UUID(-3830322202564867506L,-6735759834341434473L).toString(),"UIV");
        STAGES.put(new UUID(-7530346397122738063L,-7402903983988686405L).toString(),"UMV");
    }
    private static void resetProgress(){progress.clear();sampleCursor=0;}
    static void reset(){resetProgress();rewardBaseline=null;rewardCompleted=null;}
    private static Object call(Object target,String name,Object...args){return Game.call(target,new String[]{name},args);}
    private static Object alias(Object target,String srg,String mcp,Object...args){return Game.call(target,new String[]{srg,mcp},args);}
    private static Object bq(String name){return Game.field(Game.cls(name),"INSTANCE");}
    private static Map<?,?> definitions(){Object db=bq("betterquesting.questing.QuestDatabase");return db instanceof Map?(Map<?,?>)db:null;}
    private static Map<?,?> lines(){Object db=bq("betterquesting.questing.QuestLineDatabase");return db instanceof Map?(Map<?,?>)db:null;}
    private static String bounded(Object v){
        if(!(v instanceof String))return null;
        String s=((String)v).replaceAll("\\u00a7.","").replaceAll("[\\p{Cntrl}]","").trim();
        return s.isEmpty()?null:s.substring(0,Math.min(256,s.length()));
    }
    private static String label(Object v){return v==null?null:bounded(String.valueOf(v));}
    private static Integer intValue(Object v){return v instanceof Number?((Number)v).intValue():null;}
    private static Object dbQuest(String id){Map<?,?> defs=definitions();if(defs==null)return null;try{return defs.get(UUID.fromString(id));}catch(IllegalArgumentException e){return null;}}
    private static List<?> entries(Object quest){Object tasks=call(quest,"getTasks"); Object e=call(tasks,"getEntries");return e instanceof List?(List<?>)e:Collections.emptyList();}

    static final class ChapterSnapshot {
        final List<Map<String,Object>> rows = new ArrayList<>();
        final Map<String,List<Map<String,Object>>> byQuest = new HashMap<>();
        final int totalDefined;
        ChapterSnapshot(int totalDefined){this.totalDefined=totalDefined;}
    }
    // Read bounded chapter catalogue + per-chapter observed counts. Cross-listed quests may
    // count once in each chapter. Includes hidden entries, not the in-game display completion %.
    static ChapterSnapshot snapshot(Set<String> completed){
        Map<?,?> defs=definitions(),chapters=lines();
        if(defs==null || defs.size()>MAX_QUESTS || chapters==null || chapters.size()>MAX_CHAPTERS)return null;
        ChapterSnapshot out=new ChapterSnapshot(defs.size());
        try {
            List<UUID> ids=new ArrayList<>();for(Object id:chapters.keySet())if(id instanceof UUID)ids.add((UUID)id);Collections.sort(ids);
            int membershipBudget=MAX_MEMBERSHIPS;
            for(UUID id:ids){
                Object line=chapters.get(id);if(!(line instanceof Map))continue;Map<?,?> nodes=(Map<?,?>)line;if(nodes.size()>MAX_QUESTS||nodes.size()>membershipBudget)return null;membershipBudget-=nodes.size();
                List<String> members=new ArrayList<>();int done=0;for(Object q:nodes.keySet())if(q instanceof UUID && defs.get(q)!=null){String qid=q.toString();members.add(qid);if(completed.contains(qid))done++;}
                String chapterId=id.toString();
                String title=bounded(call(Game.cls("betterquesting.api2.utils.QuestTranslation"),"translateQuestLineName",id,line));
                Map<String,Object> row=Json.obj("chapter_id",chapterId,"title",title,"completed_observed",done,"total_defined",members.size(),"stage",STAGES.get(chapterId),"scope","synced_chapter_membership_includes_hidden");
                out.rows.add(row);for(String member:members){List<Map<String,Object>> refs=out.byQuest.get(member);if(refs==null){refs=new ArrayList<>();out.byQuest.put(member,refs);}refs.add(row);}
            }
        }catch(RuntimeException | LinkageError unavailable){return null;}
        return out;
    }
    static Map<String,Object> baseline(int size,String cause,ChapterSnapshot chapters){
        Map<String,Object> event=Json.obj("count",size,"cause",cause);
        if(chapters!=null){event.put("chapter_stats",chapters.rows);event.put("total_defined",chapters.totalDefined);event.put("chapter_scope","synced_chapter_membership_includes_hidden");}
        return event;
    }
    static Map<String,Object> completion(String qid,ChapterSnapshot chapters){
        Map<String,Object> event=Json.obj("quest_id",qid,"title",Adapters.questName(qid));
        if(chapters!=null){List<Map<String,Object>> matches=chapters.byQuest.get(qid);event.put("chapters",matches==null?Collections.emptyList():matches);}
        try {
            Object quest=dbQuest(qid);
            if(quest==null)return event;
            Object taskLogic=Game.field(Game.cls("betterquesting.api.properties.NativeProps"),"LOGIC_TASK");
            String logic=label(taskLogic==null?null:call(quest,"getProperty",taskLogic));
            if(logic!=null)event.put("task_logic",logic);
            List<Object> conditions=new ArrayList<>();List<?> tasks=entries(quest);
            int attempted=0, requirementBudget=MAX_REQUIREMENTS_PER_QUEST;boolean conditionsTruncated=tasks.size()>MAX_TASKS;for(Object entry:tasks){if(attempted++>=MAX_TASKS)break;
                Object index=call(entry,"getID"),task=call(entry,"getValue");
                if(!(index instanceof Number)||task==null)continue;
                Map<String,Object> condition=describeTask(((Number)index).intValue(),task,requirementBudget);if(condition!=null){
                    conditions.add(condition);Object requirementCount=condition.get("requirement_count_defined");
                    if(requirementCount instanceof Number)requirementBudget=Math.max(0,requirementBudget-((Number)requirementCount).intValue());
                    conditionsTruncated |= Boolean.TRUE.equals(condition.get("requirements_truncated"));
                }
            }
            event.put("conditions",conditions);event.put("condition_count_defined",tasks.size());event.put("conditions_truncated",conditionsTruncated);
            event.put("condition_scope","client_synced_definition_not_actual_material_used");
        }catch(RuntimeException | LinkageError ignored){/* keep quest completion evidence even without optional details */}
        return event;
    }
    static List<String> fresh(Set<String> before,Set<String> now,Set<String> observed){
        List<String> fresh=new ArrayList<>();for(String id:now)if(!before.contains(id)&&observed.add(id))fresh.add(id);Collections.sort(fresh);return fresh;
    }
    static Map<String,Object> batch(List<String> fresh,ChapterSnapshot chapters){
        List<Object> list=new ArrayList<>();int chapterRefBudget=64;for(String id:fresh){if(list.size()>=64)break;
            List<Object> refs=new ArrayList<>();List<Map<String,Object>> hits=chapters==null?null:chapters.byQuest.get(id);
            if(hits!=null)for(Map<String,Object> c:hits){if(refs.size()>=8||chapterRefBudget<=0)break;chapterRefBudget--;refs.add(Json.obj("chapter_id",c.get("chapter_id"),"title",c.get("title"),"stage",c.get("stage")));}
            list.add(Json.obj("quest_id",id,"title",Adapters.questName(id),"chapters",refs,"chapters_truncated",hits!=null&&hits.size()>refs.size()));}
        return Json.obj("quests",list,"count",fresh.size(),"truncated",fresh.size()>list.size(),"conditions_included",false,"evidence","newly_visible_in_client_sync","timing","observation_not_completion_time");
    }
    static void changedChapters(Set<String> old,Set<String> now,ChapterSnapshot snapshot,Sink sink){
        if(snapshot==null||old==null||now.equals(old))return;
        Set<String> affected=new LinkedHashSet<>();for(String id:now){if(old.contains(id))continue;List<Map<String,Object>> chapters=snapshot.byQuest.get(id);if(chapters!=null)for(Map<String,Object> chapter:chapters)affected.add((String)chapter.get("chapter_id"));}
        List<Map<String,Object>> changed=new ArrayList<>();for(Map<String,Object> row:snapshot.rows)if(affected.contains(row.get("chapter_id")))changed.add(row);
        if(!changed.isEmpty())sink.emit("quest_chapter_progress_observed",Json.obj("chapters",changed,"completed_observed",now.size(),"total_defined",snapshot.totalDefined,"evidence","synced_personal_completion_set","scope","synced_chapter_membership_includes_hidden"));
    }
    private static String taskClass(Object task){return task==null?"":task.getClass().getName();}
    private static boolean itemTask(String cls){return cls.equals("bq_standard.tasks.TaskRetrieval")||cls.equals("bq_standard.tasks.TaskOptionalRetrieval")||cls.equals("bq_standard.tasks.TaskCrafting");}
    private static boolean fluidTask(String cls){return cls.equals("bq_standard.tasks.TaskFluid");}
    private static boolean huntTask(String cls){return cls.equals("bq_standard.tasks.TaskHunt");}
    private static void flags(Map<String,Object> out,Object obj,String...fields){for(String f:fields){Object v=Game.field(obj,f);if(v instanceof Boolean)out.put(f,v);}}
    private static Map<String,Object> describeTask(int index,Object task,int requirementBudget){
        int limit=Math.max(0,Math.min(MAX_REQUIREMENTS,requirementBudget));
        String type=label(call(task,"getFactoryID"));if(type==null)return null;
        String cls=taskClass(task);Map<String,Object> out=Json.obj("task_index",index,"task_type",type);
        if(itemTask(cls)){
            out.put("optional",cls.equals("bq_standard.tasks.TaskOptionalRetrieval"));
            flags(out,task,"ignoreNBT","partialMatch","consume","requireOnlyOneItem","allowCraft","allowSmelt","allowAnvil","groupDetect","autoConsume");
            Object rs=Game.field(task,"requiredItems");List<Object> items=new ArrayList<>();
            if(rs instanceof List){int attempted=0;for(Object r:(List<?>)rs){if(attempted++>=limit)break;Map<String,Object> spec=itemRequirement(r);if(spec!=null)items.add(spec);}}
            out.put("requirements",items);if(rs instanceof List){out.put("requirement_count_defined",((List<?>)rs).size());out.put("requirements_truncated",((List<?>)rs).size()>limit);}
        }else if(fluidTask(cls)){
            flags(out,task,"ignoreNbt","consume","groupDetect","autoConsume");
            Object rs=Game.field(task,"requiredFluids");List<Object> liquids=new ArrayList<>();
            if(rs instanceof List){int attempted=0;for(Object r:(List<?>)rs){if(attempted++>=limit)break;
                String fluid=bounded(call(call(r,"getFluid"),"getName"));Integer amount=intValue(Game.field(r,"amount"));
                if(fluid!=null&&amount!=null)liquids.add(Json.obj("fluid",fluid,"required_millibuckets",amount));}}
            out.put("fluid_requirements",liquids);if(rs instanceof List){out.put("requirement_count_defined",((List<?>)rs).size());out.put("requirements_truncated",((List<?>)rs).size()>limit);}
        }else if(huntTask(cls)){
            out.put("target_entity",bounded(Game.field(task,"idName")));out.put("required_count",intValue(Game.field(task,"required")));flags(out,task,"ignoreNBT","subtypes");
            out.put("damage_type",bounded(Game.field(task,"damageType")));
        }else if(cls.equals("bq_standard.tasks.TaskLocation")){
            if(!Boolean.TRUE.equals(Game.field(task,"hideInfo"))){out.put("location_name",bounded(Game.field(task,"name")));out.put("dimension",intValue(Game.field(task,"dim")));out.put("biome",intValue(Game.field(task,"biome")));out.put("structure",bounded(Game.field(task,"structure")));out.put("range",intValue(Game.field(task,"range")));flags(out,task,"invert","taxiCab");}
        }
        return out;
    }
    private static Map<String,Object> itemRequirement(Object big){
        if(big==null)return null;Object base=call(big,"getBaseStack");String id=bounded(Game.itemId(base));
        String ore=bounded(call(big,"getOreDict"));Integer count=intValue(Game.field(big,"stackSize"));Integer meta=intValue(alias(base,"func_77960_j","getItemDamage"));
        if((id==null&&ore==null)||count==null)return null;
        Map<String,Object> spec=Json.obj("item",id,"meta",meta,"required_count",count,"ore_dict",ore);
        // Do not extract NBT. Label only non-NBT stacks via item-level default localization.
        if(Boolean.FALSE.equals(alias(base,"func_77942_o","hasTagCompound"))){Object item=alias(base,"func_77973_b","getItem");String name=bounded(alias(item,"func_77653_i","getItemStackDisplayName",base));if(name!=null)spec.put("display_name",name);}
        return spec;
    }
    private static List<?> rewardEntries(Object quest){Object rewards=call(quest,"getRewards");Object list=call(rewards,"getEntries");return list instanceof List?(List<?>)list:null;}
    private static Map<String,Object> rewardItem(Object big){Map<String,Object> row=itemRequirement(big);if(row!=null){row.put("configured_count",row.remove("required_count"));}return row;}
    /** Exact supported reward definition classes. A choice is a list of alternatives,
     * never a claim of which choice, whom the server granted it to, or actual received items. */
    private static Map<String,Object> rewardDefinitions(String qid){
        List<?> entries=rewardEntries(dbQuest(qid));Map<String,Object> out=Json.obj("reward_definition_available",entries!=null,
                "reward_definition_scope","client_synced_configured_rewards_not_received");
        if(entries==null)return out;
        out.put("reward_definition_count",entries.size());List<Object> values=new ArrayList<>();boolean truncated=entries.size()>MAX_REWARD_DEFINITIONS;
        int budget=MAX_REWARD_ITEMS,seen=0;
        for(Object entry:entries){if(seen++>=MAX_REWARD_DEFINITIONS)break;
            Integer index=intValue(call(entry,"getID"));Object reward=call(entry,"getValue");if(index==null||reward==null)continue;
            String type=label(call(reward,"getFactoryID"));if(type==null)continue;
            String cls=reward.getClass().getName();Map<String,Object> spec=Json.obj("reward_index",index,"reward_type",type);
            Object ignore=call(reward,"isIgnoreDisabled");if(ignore instanceof Boolean)spec.put("ignore_disabled",ignore);
            if(cls.equals("bq_standard.rewards.RewardItem")||cls.equals("bq_standard.rewards.RewardChoice")){
                Object items=cls.equals("bq_standard.rewards.RewardChoice")?Game.field(reward,"choices"):call(reward,"getItemOutputs");
                if(items instanceof List){List<?> list=(List<?>)items;List<Object> described=new ArrayList<>();int available=Math.min(budget,list.size());int read=0;
                    for(Object item:list){if(read++>=available)break;Map<String,Object> row=rewardItem(item);if(row!=null)described.add(row);}
                    boolean choice=cls.equals("bq_standard.rewards.RewardChoice");spec.put(choice?"choices":"items",described);
                    if(choice)spec.put("choice_selected_unknown",true);
                    spec.put("item_entries_defined",list.size());spec.put("entries_truncated",available<list.size());truncated|=available<list.size();budget-=available;
                }
            }else if(cls.equals("bq_standard.rewards.RewardXP")){
                spec.put("experience_amount",intValue(Game.field(reward,"amount")));Object levels=Game.field(reward,"levels");if(levels instanceof Boolean)spec.put("experience_as_levels",levels);
            }else if(cls.equals("bq_standard.rewards.RewardQuestCompletion")){
                Object target=Game.field(reward,"questNum");if(target instanceof UUID)spec.put("target_quest_id",target.toString());
            }
            values.add(spec);
        }
        out.put("reward_definitions",values);out.put("reward_definitions_truncated",truncated||values.size()<Math.min(entries.size(),MAX_REWARD_DEFINITIONS));return out;
    }
    /** The completion set is separate from its per-entry marked-claim flags. Called
     * only after Adapters.quests has admitted a stable dedicated-client observation. */
    static void observeRewardClaims(Set<String> completed,Map<String,String> states,Sink sink){
        if(states==null){rewardBaseline=null;rewardCompleted=null;return;}
        Map<String,String> now=new LinkedHashMap<>();for(Map.Entry<String,String> entry:states.entrySet())if(completed.contains(entry.getKey())&&
                ("unclaimed".equals(entry.getValue())||"claimed".equals(entry.getValue())||"forfeited".equals(entry.getValue())))now.put(entry.getKey(),entry.getValue());
        if(rewardBaseline==null){
            int claimed=0,unclaimed=0,forfeited=0;for(String state:now.values()){if(state.equals("claimed"))claimed++;else if(state.equals("forfeited"))forfeited++;else unclaimed++;}
            sink.emit("quest_reward_baseline",Json.obj("claimed_count",claimed,"unclaimed_count",unclaimed,"forfeited_count",forfeited,
                    "unknown_count",Math.max(0,completed.size()-now.size()),"completed_count",completed.size(),"reason","stable_local_flag_baseline_or_resync","recipient_verified",false,
                    "scope","local_completion_entry_flags_not_received_rewards"));
            rewardBaseline=now;rewardCompleted=new HashSet<>(completed);return;
        }
        List<String> changed=new ArrayList<>();for(Map.Entry<String,String> entry:now.entrySet()){
            String current=entry.getValue(),before=rewardBaseline.get(entry.getKey());
            if(!current.equals(before)&&(!current.equals("unclaimed")||(before!=null&&!before.equals("unclaimed"))))changed.add(entry.getKey());
        }
        Collections.sort(changed);
        if(changed.size()>12){List<Object> list=new ArrayList<>();int marked=0,forfeited=0;
            for(String id:changed){String current=now.get(id),before=rewardBaseline.get(id);if(current.equals("claimed"))marked++;else if(current.equals("forfeited"))forfeited++;
                if(list.size()<64)list.add(Json.obj("quest_id",id,"title",Adapters.questName(id),"claim_state",current,"previous_claim_state",before==null?"unobserved":before));}
            sink.emit("quest_reward_claim_batch_observed",Json.obj("quests",list,"count",changed.size(),"claimed_flag_count",marked,"forfeited_flag_count",forfeited,
                    "truncated",changed.size()>list.size(),"reward_definitions_included",false,"recipient_verified",false,
                    "evidence","newly_changed_bq_local_completion_entry_flags","attribution","unknown_party_or_admin_sync_possible"));
        }else for(String id:changed){
            String current=now.get(id),before=rewardBaseline.get(id);boolean newCompletion=rewardCompleted==null||!rewardCompleted.contains(id);
            Map<String,Object> out=Json.obj("quest_id",id,"title",Adapters.questName(id),"claim_state",current,"previous_claim_state",before==null?"unobserved":before,
                    "recipient_verified",false,"attribution","unknown_party_or_admin_sync_possible","timing","observation_not_reward_delivery_time",
                    "evidence",current.equals("forfeited")?"bq_local_completion_entry_reward_forfeited_flag":"bq_local_completion_entry_claimed_flag");
            out.putAll(rewardDefinitions(id));
            boolean transition= current.equals("claimed")&&("unclaimed".equals(before)||(before==null&&newCompletion));
            Object configured=out.get("reward_definition_count");boolean hasRewards=configured instanceof Number&&((Number)configured).intValue()>0;
            out.put("observation_context",before==null?(newCompletion?"completion_and_claim_newly_visible_same_poll":"previous_claim_state_unavailable"):"previously_synced_"+before);
            out.put("observed_claim_transition",transition);
            // Empty definitions, unavailable definitions, and a known forfeited/unmarked status are
            // state observations, not a claim/collection event. Even an actual true flag can belong
            // to all party claimants, rather than this player receiving a particular reward.
            sink.emit(transition&&hasRewards?"quest_reward_claim_state_observed":"quest_reward_state_observed",out);
        }
        rewardBaseline=now;rewardCompleted=new HashSet<>(completed);
    }
    /** Bounded rotating sample of visible incomplete quests. Initial observations and the first
     * sample after a rebaseline are silent. Only BQ built-in classes with verified in-memory
     * getUsersProgress(UUID) implementations may be sampled. No assumption that a delta means
     * the local player supplied items, nor that it happened at the observed instant. */
    static void sample(Object player,Set<String> completed,Sink sink){
        try{
            Map<?,?> defs=definitions();if(defs==null)return;
            Object local=call(Game.cls("betterquesting.api.api.QuestingAPI"),"getQuestingUUID",player);
            Object cache=call(player,"getExtendedProperties","betterquesting:quest_cache");Object visible=call(cache,"getVisibleQuests");
            if(!(local instanceof UUID)||!(visible instanceof Set)||((Set<?>)visible).size()>MAX_QUESTS)return;
            ArrayList<UUID> candidates=new ArrayList<>();for(Object id:(Set<?>)visible)if(id instanceof UUID&&!completed.contains(id.toString())&&defs.get(id)!=null)candidates.add((UUID)id);
            Collections.sort(candidates);if(candidates.isEmpty()){progress.clear();sampleCursor=0;return;}
            int samples=Math.min(SAMPLE_QUESTS,candidates.size());int emitted=0; int offset=Math.floorMod(sampleCursor,candidates.size());
            for(int n=0;n<samples;n++){
                UUID id=candidates.get((offset+n)%candidates.size());List<?> taskEntries=entries(defs.get(id));int checked=0;
                for(Object entry:taskEntries){if(checked++>=MAX_TASKS)break;
                    Object task=call(entry,"getValue"); Integer index=intValue(call(entry,"getID"));String cls=taskClass(task);
                    if(index==null || (!itemTask(cls)&&!fluidTask(cls)&&!huntTask(cls)))continue;
                    Object quantity=call(task,"getUsersProgress",local);List<Integer> current=new ArrayList<>();
                    boolean truncated=quantity instanceof int[] && ((int[])quantity).length>MAX_REQUIREMENTS;
                    if(quantity instanceof int[]){int[] values=(int[])quantity;for(int i=0;i<Math.min(values.length,MAX_REQUIREMENTS);i++)current.add(values[i]);}
                    else if(quantity instanceof Integer && huntTask(cls))current.add((Integer)quantity);else continue;
                    String key=id.toString()+":"+index;List<Integer> previous=progress.get(key);
                    if(previous==null){progress.put(key,current);continue;}
                    if(previous.equals(current))continue;
                    // Delay excess changes to future polls instead of emitting a flood.
                    if(emitted>=MAX_PROGRESS_RECORDS)continue;
                    progress.put(key,current);if(previous.size()!=current.size())continue;
                    Map<String,Object> condition=describeTask(index,task,MAX_REQUIREMENTS);if(condition==null)continue;
                    sink.emit("quest_condition_progress_observed",Json.obj("quest_id",id.toString(),"title",Adapters.questName(id.toString()),"task_index",index,"task_type",condition.get("task_type"),"condition",condition,"previous_counts",previous,"observed_counts",current,"counts_truncated",truncated,"evidence","client_synced_local_task_progress_sample","timing","observation_not_submission_time","attribution","unknown"));emitted++;
                }
            }
            sampleCursor=(offset+samples)%candidates.size();
        }catch(RuntimeException|LinkageError ignored){resetProgress();}
    }
}

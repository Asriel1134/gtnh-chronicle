package dev.chronicle;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.*;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** No network channel, no packet interception and no links to any optional mod at class-load time. */
@Mod(modid="gtnhchronicle",name="GTNH Chronicle",version=Journal.VERSION,acceptedMinecraftVersions="[1.7.10]",acceptableRemoteVersions="*")
public final class Chronicle implements Sink {
  private final AtomicInteger disconnects=new AtomicInteger(); private int handled;
  private Object endingWorld,player,world;
  private volatile Journal journal; private int tick;
  private final Set<String> techSeen=new HashSet<String>(); private Set<String> questState; private final Set<String> observedQuests=new HashSet<String>();
  private Object dimension; private Map<String,Object> scope; private String recordingMode;private Key key;private boolean diskWarning=false;
  private final Set<String> warnings=new HashSet<String>();

  @Mod.EventHandler public void init(FMLInitializationEvent event) {
    if(event.getSide()!=Side.CLIENT)return;
    FMLCommonHandler.instance().bus().register(this);MinecraftForge.EVENT_BUS.register(this);
    key=Key.create();
    try{Runtime.getRuntime().addShutdownHook(new Thread("GTNH Chronicle close"){public void run(){
      Journal j=journal;if(j!=null){j.close("jvm_shutdown");j.await(2200);}
    }});}catch(SecurityException denied){System.err.println("[GTNH Chronicle] Shutdown hook unavailable; use normal disconnect to finish exports.");}
  }
  @SubscribeEvent public void disconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent ignored){disconnects.incrementAndGet();}
  @SubscribeEvent public void onTick(TickEvent.ClientTickEvent event) {
    if(event.phase!=TickEvent.Phase.END)return;
    try{tick();}catch(RuntimeException e){warn("client_tick",e);}catch(LinkageError e){warn("client_tick",e);}
  }
  private void tick(){
    Object p=Game.player(),w=Game.world();
    int n=disconnects.get();
    if(n!=handled){handled=n;endingWorld=world;stop("disconnect");}
    if(p==null||w==null){stop("world_unloaded");endingWorld=null;return;}
    if(Adapters.playback()){stop("replay_viewer");endingWorld=null;return;}
    if(endingWorld!=null && endingWorld==w)return;
    endingWorld=null;
    if(journal!=null&&world!=w&&scope!=null){
      Map<String,Object> nextScope=WorldScopes.describe(Game.gameDir(),Game.mc(),p);
      Object previousId=scope.get("world_scope_id"),nextId=nextScope.get("world_scope_id");
      if(!Objects.equals(previousId,nextId))stop("connection_scope_changed");
    }
    if(journal==null){
      File dir=Game.gameDir(); if(dir==null)return;
      this.player=p;this.world=w;tick=0;questState=null;observedQuests.clear();techSeen.clear();dimension=null;recordingMode=null;diskWarning=false;
      Game.reset();Exploration.reset();Adapters.resetQuests(); if(key!=null)key.drain();
      journal=new Journal(new File(dir,"gtnh-chronicle/sessions").toPath());
      scope=WorldScopes.describe(dir,Game.mc(),p);Map<String,Object> profile=Profile.data();profile.putAll(scope);emit("session_start",profile);
    }
    player=p;world=w; tick++;
    if(journal.failed && !diskWarning){
      diskWarning=true;Key.notice(player,"GTNH Chronicle: timeline unavailable ("+journal.failType+"). Check disk space and permissions.");return;
    }
    if(journal.failed)return;
    if(tick==1 || tick%20==0){
      Map<String,Object> pos=Game.pose(player);
      Object dim=pos==null?null:pos.get("dim");if(dim!=null&&!dim.equals(dimension)){
        emit(dimension==null?"dimension_observed":"dimension_changed",Json.obj("from",dimension,"to",dim));dimension=dim;
      }
      Map<String,Object> rp=Adapters.replay();String mode=String.valueOf(rp.get("recording"))+"|"+String.valueOf(rp.get("replay_file"));
      if(!mode.equals(recordingMode)){recordingMode=mode;emit("replay_status",Json.obj("source","optional_client_adapter"));}
    }
    try{Game.tick(player,world,this);}catch(RuntimeException e){warn("observations",e);}catch(LinkageError e){warn("observations",e);}
    try{Exploration.tick(player,world,tick,this);}catch(RuntimeException e){warn("exploration",e);}catch(LinkageError e){warn("exploration",e);}
    if(tick==20 || tick%100==0){try{pollQuests();}catch(RuntimeException e){warn("quests",e);}catch(LinkageError e){warn("quests",e);}}
    if(key!=null && key.drain()){emit("bookmark",Json.obj("kind","manual","source","controls_key"));
      Key.notice(player,"GTNH Chronicle: bookmark added.");}
  }
  private void pollQuests(){
    Set<String> now=Adapters.quests(player);
    if(now==null){questState=null;QuestDetails.reset();return;} // next stable snapshot is a baseline
    if(questState==null || !now.containsAll(questState)){
      boolean first=questState==null;
      questState=new HashSet<String>(now);observedQuests.addAll(now);
      QuestDetails.reset();
      QuestDetails.ChapterSnapshot chapters=QuestDetails.snapshot(now);
      emit("quest_baseline",QuestDetails.baseline(now.size(),first?"sync_or_resync":"completion_set_replaced",chapters));
      QuestDetails.observeRewardClaims(now,Adapters.rewardStates(),this);
      QuestDetails.sample(player,now,this);return;
    }
    if(!now.equals(questState)){
      Set<String> before=questState;
      List<String> fresh=QuestDetails.fresh(before,now,observedQuests);questState=new HashSet<String>(now);
      QuestDetails.ChapterSnapshot chapters=QuestDetails.snapshot(now);
      if(fresh.size()>12){
        // Large imports/party sync can be noisy; preserve one aggregate without emitting milestone floods.
        emit("quest_batch_observed",QuestDetails.batch(fresh,chapters));
      } else {
        for(String id:fresh){Map<String,Object> data=QuestDetails.completion(id,chapters);
          data.put("evidence","newly_visible_in_client_sync");data.put("timing","observation_not_completion_time");emit("quest_completion_observed",data);}
      }
      QuestDetails.changedChapters(before,now,chapters,this);
    }
    QuestDetails.observeRewardClaims(now,Adapters.rewardStates(),this);
    QuestDetails.sample(player,now,this);
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public void interact(PlayerInteractEvent event){
    if(journal==null || !onClientThread() || event.isCanceled())return;
    try{Game.interact(event,player,world);}catch(RuntimeException e){warn("interaction",e);}catch(LinkageError e){warn("interaction",e);}
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public void attacked(AttackEntityEvent event){
    if(journal==null||!onClientThread()||event.isCanceled())return;
    try{Exploration.attack(event,player,world,tick,this);}catch(RuntimeException e){warn("combat",e);}catch(LinkageError e){warn("combat",e);}
  }
  @SubscribeEvent public void crafted(PlayerEvent.ItemCraftedEvent event){
    if(journal==null || !onClientThread())return;
    try{Game.crafted(event,player,this);}catch(RuntimeException e){warn("craft",e);}catch(LinkageError e){warn("craft",e);}
  }
  private boolean onClientThread(){return FMLCommonHandler.instance().getEffectiveSide()==Side.CLIENT;}
  @Override public void emit(String type,Map<String,Object> details){
    Journal j=journal;if(j==null || j.closed || j.failed)return;
    Map<String,Object> pose=Game.pose(player),replay=Adapters.replay();
    j.append(type,details,pose,replay);
    // Tech cues describe evidence, not a server-verified tier unlock. Simultaneous bulk quest
    // synchronization is not expanded into many artificial progression landmarks.
    Map<String,Object> notable=Exploration.notable(type,details);if(notable!=null)j.append("notable_item_observed",notable,pose,replay);
    Map<String,Object> marker=Tech.detect(type,details);
    if(marker!=null && techSeen.add(String.valueOf(marker.get("rule_id")))){
      Map<String,Object> cue=new LinkedHashMap<String,Object>(marker);cue.put("trigger_type",type);
      j.append("tech_milestone_observed",cue,pose,replay);
    }
  }
  private void stop(String reason){Journal j=journal;if(j==null)return;
    try{try{Game.finish(this);}catch(RuntimeException e){warn("end_observations",e);}catch(LinkageError e){warn("end_observations",e);}
      try{Exploration.finish(tick,this);}catch(RuntimeException e){warn("end_exploration",e);}catch(LinkageError e){warn("end_exploration",e);}
      emit("session_end",Json.obj("cause",reason));}finally{j.close(reason);journal=null;player=null;world=null;scope=null;Game.reset();Exploration.reset();Adapters.resetQuests();}}
  private void warn(String key,Throwable err){if(warnings.add(key)){System.err.println("[GTNH Chronicle] "+key+" observation unavailable: "+err.getClass().getSimpleName());}}
}

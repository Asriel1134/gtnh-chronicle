"""Offline Java 8 adapter integration harness with deliberately minimal optional-mod doubles.
Run: python tests/test_optional_adapters.py .build/deps/ecj.jar
No GTNH launch is implied by this test. Actual optional mod API is audited separately.
"""
import pathlib, subprocess, sys, tempfile
root = pathlib.Path(__file__).resolve().parents[1]
compiler = pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else root / ".build/deps/ecj.jar"
adapter = root / "src/main/java/dev/chronicle/Adapters.java"
sources = {
"com/replaymod/replay/ReplayModReplay.java": """
 package com.replaymod.replay;
 public class ReplayModReplay {
   public static ReplayModReplay instance = new ReplayModReplay();
   public Object handler; public Object getReplayHandler() { return handler; }
 }
 """,
"com/replaymod/recording/ReplayModRecording.java": """
 package com.replaymod.recording;
 import com.replaymod.recording.handler.ConnectionEventHandler;
 public class ReplayModRecording {
  public static ReplayModRecording instance = new ReplayModRecording();
  public ConnectionEventHandler connection = new ConnectionEventHandler();
  public ConnectionEventHandler getConnectionEventHandler() { return connection; }
 }
 """,
"com/replaymod/recording/handler/ConnectionEventHandler.java": """
 package com.replaymod.recording.handler;
 import com.replaymod.recording.packet.PacketListener;
 public class ConnectionEventHandler {
  public PacketListener listener; public PacketListener getPacketListener() { return listener; }
 }
 """,
"com/replaymod/recording/packet/PacketListener.java": """
 package com.replaymod.recording.packet;
 import java.nio.file.*; import java.util.concurrent.*;
 public class PacketListener {
  private final Path outputPath = Paths.get("private-directory","test.mcpr");
  private long startTime = 123456L;
  private ExecutorService saveService = Executors.newSingleThreadExecutor();
  public long timestamp = 123L;
  public long getCurrentDuration() { return timestamp; }
  public void close() { saveService.shutdown(); }
 }
 """,
"net/minecraft/client/Minecraft.java": """
 package net.minecraft.client;
 public class Minecraft {
  public static Minecraft instance = new Minecraft();
  public boolean integrated;
  public static Minecraft func_71410_x() { return instance; }
  public boolean func_71387_A() { return integrated; }
 }
 """,
"betterquesting/handlers/SaveLoadHandler.java": """
 package betterquesting.handlers;
 public class SaveLoadHandler {
  public static SaveLoadHandler INSTANCE = new SaveLoadHandler();
  private java.io.File dirProgress;
  public void setServerDirectory(boolean active) {
   dirProgress = active ? new java.io.File("dummy") : null;
  }
 }
 """,
"net/minecraft/entity/player/EntityPlayer.java": """
 package net.minecraft.entity.player;
 import java.util.UUID; import betterquesting.api2.cache.QuestCache;
 public class EntityPlayer {
  public UUID localUuid, serverUuid;
  public QuestCache cache = new QuestCache();
  public Object getExtendedProperties(String name) { return cache; }
 }
 """,
"betterquesting/api2/cache/QuestCache.java": """
 package betterquesting.api2.cache;
 import java.util.*;
 public class QuestCache { public Set<UUID> visible = new HashSet<>();
  public Set<UUID> getVisibleQuests() { return visible; } }
 """,
"betterquesting/api/api/QuestingAPI.java": """
 package betterquesting.api.api;
 import java.util.UUID; import net.minecraft.entity.player.EntityPlayer;
 public class QuestingAPI { public static UUID getQuestingUUID(EntityPlayer player) { return player.serverUuid; } }
 """,
"betterquesting/storage/NameCache.java": """
 package betterquesting.storage;
 import java.util.UUID; import java.util.HashMap;
 public class NameCache { public static NameCache INSTANCE = new NameCache();
  public HashMap<UUID,String> names = new HashMap<>();
  public String getName(UUID id) { return names.containsKey(id)? names.get(id) : id.toString(); } }
 """,
"betterquesting/api/questing/IQuest.java": """
 package betterquesting.api.questing;
 import java.util.UUID;
 public interface IQuest { public Object getCompletionInfo(UUID uuid); }
 """,
"betterquesting/questing/QuestDatabase.java": """
 package betterquesting.questing;
 import betterquesting.api.questing.IQuest;
 import java.util.*;
 public class QuestDatabase extends HashMap<UUID,IQuest> { public static QuestDatabase INSTANCE = new QuestDatabase(); public long revision; public long getDefinitionRevision() { return revision; } }
 """,
"betterquesting/api2/utils/QuestTranslation.java": """
 package betterquesting.api2.utils;
 import betterquesting.api.questing.IQuest; import java.util.UUID;
 public class QuestTranslation {
  public static String translateQuestName(UUID id,IQuest q) { return "A verified title"; }
 }
 """,
"dev/chronicle/OptionalPresent.java": """
 package dev.chronicle;
 import java.util.*;
 import java.lang.reflect.*;
 import net.minecraft.entity.player.EntityPlayer;
 import betterquesting.api.questing.IQuest;
 import betterquesting.questing.QuestDatabase; import betterquesting.storage.NameCache;
 import com.replaymod.recording.ReplayModRecording;
 import com.replaymod.recording.packet.PacketListener;
 import com.replaymod.replay.ReplayModReplay;
 public class OptionalPresent {
  static void check(boolean b, String message) { if(!b) throw new AssertionError(message); }
  static void stableTime() throws Exception {
    Field f=Adapters.class.getDeclaredField("candidateSince"); f.setAccessible(true);
    f.setLong(null,System.nanoTime()-16_000_000_000L);
  }
  public static void main(String[] argv) throws Exception {
    check(!Adapters.playback(),"initially no replay");
    check(Boolean.FALSE.equals(Adapters.replay().get("recording")),"no listener");
    PacketListener p=new PacketListener();
    ReplayModRecording.instance.connection.listener=p;
    Map<String,Object> r=Adapters.replay();
    check(Boolean.TRUE.equals(r.get("recording")),"active recorder");
    check(Long.valueOf(123L).equals(r.get("replay_ms")),"packet time");
    check(Long.valueOf(123456L).equals(r.get("recording_start_epoch_ms")),"date");
    check("test.mcpr".equals(r.get("replay_file")),"filename only");
    p.timestamp+=1;
    check(Long.valueOf(124L).equals(Adapters.replay().get("replay_ms")),"advancing time");
    ReplayModReplay.instance.handler=new Object();
    check(Adapters.playback(),"playback");
    check(Boolean.FALSE.equals(Adapters.replay().get("recording")),"excluded replay viewer");
    ReplayModReplay.instance.handler=null;
    p.close();
    check(Boolean.FALSE.equals(Adapters.replay().get("recording")),"stale shutdown executor");
    EntityPlayer player=new EntityPlayer();
    player.serverUuid=UUID.randomUUID(); player.localUuid=UUID.randomUUID();
    UUID first=UUID.randomUUID(), second=UUID.randomUUID(), other=UUID.randomUUID();
    Set<UUID> owners=new HashSet<>();
    owners.add(player.serverUuid);
    IQuest playerQuest = id -> owners.contains(id) ? new Object() : null;
    QuestDatabase.INSTANCE.put(first, playerQuest);
    QuestDatabase.INSTANCE.put(other, id -> id.equals(player.localUuid) ? new Object() : null);
    QuestDatabase.INSTANCE.put(second, id -> owners.contains(second) && id.equals(player.serverUuid) ? new Object() : null);
    check(Adapters.quests(player)==null,"not synchronized");
    NameCache.INSTANCE.names.put(player.serverUuid,"local player");
    check(Adapters.quests(player)==null,"visibility not synchronized");
    player.cache.visible.add(first);
    check(Adapters.quests(player)==null,"first baseline sample");
    stableTime(); check(Adapters.quests(player)==null,"second baseline sample");
    Set<String> baseline=Adapters.quests(player);
    check(baseline.equals(Collections.singleton(first.toString())),"personal progress only");
    owners.add(second);
    Set<String> fresh=Adapters.quests(player);
    check(fresh.contains(second.toString())&&fresh.size()==2,"new quest");
    check("A verified title".equals(Adapters.questName(first.toString())),"translation");
    owners.remove(second);
    check(Adapters.quests(player)==null,"revocation invalidates baseline");
    check(Adapters.quests(player)==null,"baseline not immediately recreated");
    Adapters.resetQuests();
    check(Adapters.quests(player)==null,"session reset");
    QuestDatabase.INSTANCE.clear();
    check(Adapters.quests(player)==null,"unloaded database");
    QuestDatabase.INSTANCE.put(first, playerQuest);
    net.minecraft.client.Minecraft.instance.integrated=true;
    check(Adapters.quests(player)==null,"integrated server disabled");
    net.minecraft.client.Minecraft.instance.integrated=false;
    betterquesting.handlers.SaveLoadHandler.INSTANCE.setServerDirectory(true);
    check(Adapters.quests(player)==null,"server progress directory disables reads");
    betterquesting.handlers.SaveLoadHandler.INSTANCE.setServerDirectory(false);
    check(Adapters.quests(player)==null,"new sync baseline");
    stableTime(); check(Adapters.quests(player)==null,"second baseline");
    check(Adapters.quests(player)!=null,"third baseline");
    QuestDatabase.INSTANCE.put(first, id -> new Object());
    check(Adapters.quests(player)==null,"same id, replacement definition invalidates baseline");
    stableTime(); check(Adapters.quests(player)==null,"second baseline");
    check(Adapters.quests(player)!=null,"third baseline");
    QuestDatabase.INSTANCE.revision++;
    check(Adapters.quests(player)==null,"changed revision invalidates baseline");
    System.out.println("Optional adapters: 29 checks passed.");
  }
 }
 """,
"dev/chronicle/OptionalAbsent.java": """
 package dev.chronicle;
 public class OptionalAbsent {
  public static void main(String[] argv) {
   if (Adapters.playback() || !Boolean.FALSE.equals(Adapters.replay().get("recording"))
       || Adapters.quests(new Object()) != null || Adapters.questName("bad") != null)
       throw new AssertionError("optional mods unavailable");
   System.out.println("Absent adapters: 4 checks passed.");
  }
 }
 """,
}
with tempfile.TemporaryDirectory() as tmp:
    path = pathlib.Path(tmp)
    for filename, content in sources.items():
        f = path / "src" / filename
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(content, encoding="utf8")
    src = path / "src"
    present = path / "present"
    absent = path / "absent"
    command = ["java", "-jar", str(compiler), "-8", "-proc:none", "-nowarn"]
    subprocess.run(command + ["-d", str(present), str(adapter)] + [str(p) for p in src.rglob("*.java")], check=True)
    subprocess.run(["java", "-cp", str(present), "dev.chronicle.OptionalPresent"], check=True)
    subprocess.run(command + ["-d", str(absent), str(adapter), str(src / "dev/chronicle/OptionalAbsent.java")], check=True)
    subprocess.run(["java", "-cp", str(absent), "dev.chronicle.OptionalAbsent"], check=True)

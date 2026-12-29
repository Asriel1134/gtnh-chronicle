package dev.chronicle;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

/**
 * Client-tick-only, read-only optional adapters. No dependency on an optional mod at link time.
 * API/class names are pinned against BQ 3.8.96-GTNH and ReplayMod GTNH release V2.0.
 */
final class Adapters {
    private Adapters() {}

    // Resolve lazily after FML initialization so optional mod classes are already installed.
    private static boolean replayPlaybackResolved;
    private static Field playbackInstance;
    private static Method getReplayHandler;
    private static boolean playbackApiUnknown;

    /**
     * If the optional replay API is present but unexpectedly inaccessible, fail closed:
     * avoid accidentally recording actions performed while watching a replay.
     */
    static boolean playback() {
        if (!replayPlaybackResolved) {
            replayPlaybackResolved = true;
            try {
                Class<?> c = Class.forName("com.replaymod.replay.ReplayModReplay");
                playbackInstance = c.getField("instance");
                getReplayHandler = c.getMethod("getReplayHandler");
            } catch (ClassNotFoundException absent) {
                return false;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
                playbackApiUnknown = true;
            }
        }
        if (playbackApiUnknown) return true;
        if (playbackInstance == null || getReplayHandler == null) return false;
        try {
            Object module = playbackInstance.get(null);
            return module != null && getReplayHandler.invoke(module) != null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            return true;
        }
    }

    private static boolean replayResolved;
    private static Field recordingInstance, outputPath, startTime, saveService;
    private static Method getConnection, getListener, getDuration;

    private static boolean resolveRecording() {
        if (!replayResolved) {
            replayResolved = true;
            try {
                Class<?> module = Class.forName("com.replaymod.recording.ReplayModRecording");
                Class<?> connection = Class.forName("com.replaymod.recording.handler.ConnectionEventHandler");
                Class<?> packetListener = Class.forName("com.replaymod.recording.packet.PacketListener");
                recordingInstance = module.getField("instance");
                getConnection = module.getMethod("getConnectionEventHandler");
                getListener = connection.getMethod("getPacketListener");
                getDuration = packetListener.getMethod("getCurrentDuration");
                outputPath = privateField(packetListener, "outputPath");
                startTime = privateField(packetListener, "startTime");
                saveService = privateField(packetListener, "saveService");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
                saveService = null;
            }
        }
        return saveService != null;
    }

    private static Field privateField(Class<?> cls, String name) throws ReflectiveOperationException {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /**
     * Journal snapshot of the movie clock. ReplayMod's public getCurrentDuration returns
     * lastSentPacket, including its pause adjustments, not a wall-clock subtraction.
     * The output path is intentionally reduced to the filename; the filename is the CURRENT
     * proposed output name, not a guarantee that the eventual replay wasn't renamed/split.
     * No marker is injected and no replay file is touched.
     */
    static Map<String, Object> replay() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recording", false);
        result.put("method", "unlinked");
        if (!resolveRecording()) {
            result.put("method", "unavailable");
            return result;
        }
        if (playback()) {
            result.put("method", "playback");
            return result;
        }
        try {
            Object module = recordingInstance.get(null);
            if (module == null) return result;
            Object connection = getConnection.invoke(module);
            if (connection == null) return result;
            Object listener = getListener.invoke(connection);
            if (listener == null) return result;
            Object executor = saveService.get(listener);
            if (!(executor instanceof ExecutorService) || ((ExecutorService) executor).isShutdown()) return result;
            Object duration = getDuration.invoke(listener);
            Object file = outputPath.get(listener);
            Object epoch = startTime.get(listener);
            if (!(duration instanceof Number) || !(epoch instanceof Number) || !(file instanceof Path)) return result;
            long ms = ((Number) duration).longValue();
            long start = ((Number) epoch).longValue();
            Path basename = ((Path)file).getFileName();
            if (basename == null || ms < 0 || start <= 0) return result;
            result.put("recording", true);
            result.put("method", "replaymod_last_packet");
            result.put("replay_ms", ms);
            result.put("replay_file", basename.toString());
            result.put("recording_start_epoch_ms", start);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            result.clear();
            result.put("recording", false);
            result.put("method", "unavailable");
        }
        return result;
    }

    private static boolean questResolved;
    private static Field questDatabaseField, nameCacheField, saveLoadHandler, dirProgress;
    private static Method getQuestingUuid, getName, getCompletionInfo, translateQuestName;
    private static Method getExtendedProps, getVisibleQuests, getRevision, getMinecraft, integratedRunning;
    private static UUID candidateOwner;
    private static Map<UUID, Object> candidateDefinitions;
    private static long candidateRevision;
    private static Set<String> candidateCompleted;
    private static long candidateSince;
    private static int equalPolls;
    private static boolean questReady;

    // The first sample is never an event. Login cache may send definitions, names, quest
    // progress and visibility in different packets; require owner/visibility/definition set
    // plus stable complete-set for ample grace time before returning the baseline.
    private static final long BASELINE_NANOS = 15_000_000_000L;
    private static final int BASELINE_POLLS = 3;

    // Independent claim-cache stability gate. An empty/no-longer-present claim flag,
    // revocation, repeat reset or party sync cannot create a flood of new rewards.
    private static boolean claimResolved;
    private static Class<?> claimTag;
    private static Method claimHasKey,claimGetBoolean;
    private static Map<String,String> candidateClaims;
    private static long claimSince;
    private static int claimPolls;
    private static boolean claimReady;

    private static boolean resolveClaims(){
        if(!claimResolved){claimResolved=true;
            try{
                claimTag=Class.forName("net.minecraft.nbt.NBTTagCompound");
                try{claimHasKey=claimTag.getMethod("func_150297_b",String.class,int.class);}
                catch(NoSuchMethodException mcp){claimHasKey=claimTag.getMethod("hasKey",String.class,int.class);}
                claimGetBoolean=alias(claimTag,"func_74767_n","getBoolean",String.class);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){claimTag=null;}
        }return claimTag!=null&&claimHasKey!=null&&claimGetBoolean!=null;
    }
    /** Only two typed flags from the actual local completion response; never copy or
     * serialize NBT, timestamps, names, player UUIDs, or inspect other completion entries. */
    private static String localClaimState(Object completion){
        if(!resolveClaims()||completion==null||!claimTag.isInstance(completion))return null;
        try{
            if(Boolean.TRUE.equals(claimHasKey.invoke(completion,"rewardForfeited",1))&&
                    Boolean.TRUE.equals(claimGetBoolean.invoke(completion,"rewardForfeited")))return "forfeited";
            if(!Boolean.TRUE.equals(claimHasKey.invoke(completion,"claimed",1)))return null;
            Object claimed=claimGetBoolean.invoke(completion,"claimed");
            return claimed instanceof Boolean?((Boolean)claimed?"claimed":"unclaimed"):null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
    }
    private static void resetClaims(){candidateClaims=null;claimSince=0;claimPolls=0;claimReady=false;}
    private static void acceptClaimSample(Map<String,String> current){
        if(current==null){resetClaims();return;}
        boolean regressed=false;
        if(candidateClaims!=null)for(Map.Entry<String,String> old:candidateClaims.entrySet()){
            String value=current.get(old.getKey());
            if(value==null||(!old.getValue().equals("unclaimed")&&!old.getValue().equals(value))){regressed=true;break;}
        }
        if(candidateClaims==null||regressed||(!claimReady&&!candidateClaims.equals(current))){
            candidateClaims=new LinkedHashMap<>(current);claimSince=System.nanoTime();claimPolls=1;claimReady=false;return;
        }
        if(!claimReady){claimPolls++;if(claimPolls>=BASELINE_POLLS&&System.nanoTime()-claimSince>=BASELINE_NANOS)claimReady=true;}
        candidateClaims=new LinkedHashMap<>(current);
    }
    /** A detached, stable map of local BQ completion-entry claim flags only; a marked
     * party member may not actually have received any reward, so do not infer delivery. */
    static Map<String,String> rewardStates(){
        return questReady&&claimReady&&candidateClaims!=null?Collections.unmodifiableMap(candidateClaims):null;
    }

    private static boolean resolveQuests() {
        if (!questResolved) {
            questResolved = true;
            try {
                Class<?> db = Class.forName("betterquesting.questing.QuestDatabase");
                Class<?> quest = Class.forName("betterquesting.api.questing.IQuest");
                Class<?> nameCache = Class.forName("betterquesting.storage.NameCache");
                Class<?> player = Class.forName("net.minecraft.entity.player.EntityPlayer");
                Class<?> cache = Class.forName("betterquesting.api2.cache.QuestCache");
                Class<?> questingApi = Class.forName("betterquesting.api.api.QuestingAPI");
                Class<?> translation = Class.forName("betterquesting.api2.utils.QuestTranslation");
                Class<?> saveLoad = Class.forName("betterquesting.handlers.SaveLoadHandler");
                Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
                saveLoadHandler = saveLoad.getField("INSTANCE");
                dirProgress = privateField(saveLoad, "dirProgress");
                getMinecraft = alias(mc, "func_71410_x", "getMinecraft");
                integratedRunning = alias(mc, "func_71387_A", "isIntegratedServerRunning");
                getRevision = db.getMethod("getDefinitionRevision");
                questDatabaseField = db.getField("INSTANCE");
                nameCacheField = nameCache.getField("INSTANCE");
                getQuestingUuid = questingApi.getMethod("getQuestingUUID", player);
                getName = nameCache.getMethod("getName", UUID.class);
                getCompletionInfo = quest.getMethod("getCompletionInfo", UUID.class);
                translateQuestName = translation.getMethod("translateQuestName", UUID.class, quest);
                // Forge-added method, unchanged by SRG. Use the synced player-specific BQ cache.
                getExtendedProps = player.getMethod("getExtendedProperties", String.class);
                getVisibleQuests = cache.getMethod("getVisibleQuests");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
                questDatabaseField = null;
            }
        }
        return questDatabaseField != null;
    }

    private static Method alias(Class<?> cls, String srg, String mcp,Class<?>...parameters)
        throws NoSuchMethodException {
        try { return cls.getMethod(srg,parameters); }
        catch (NoSuchMethodException notSrg) { return cls.getMethod(mcp,parameters); }
    }

    static void resetQuests() {
        candidateOwner = null;
        candidateDefinitions = null;
        candidateRevision = Long.MIN_VALUE;
        candidateCompleted = null;
        candidateSince = 0;
        equalPolls = 0;
        questReady = false;resetClaims();
    }

    private static Set<String> invalidateQuests() {
        resetQuests();
        return null;
    }

    /**
     * Call at most once every 100 game ticks. Returns a fresh completed-set only for the
     * actual local BQ identity (BQ API maps offline servers' non-vanilla UUID correctly).
     * Never uses isComplete(UUID), because that also reports global-by-any-person completion.
     * A concurrent/reloaded/unavailable/initial DB returns null; consumer must discard its
     * previous baseline. Polling cannot guarantee *exact* completion instants; a party
     * sync or imported progression can make completed quests newly observable as well.
     */
    static Set<String> quests(Object localPlayer) {
        if (localPlayer == null || playback() || !resolveQuests()) return invalidateQuests();
        try {
            // On the integrated server getCompletionInfo may invoke actual server progress
            // loading. Read strictly the dedicated-client in-memory state; fail closed if
            // the public integrated-server flag or BQ's server progress directory is active.
            Object mc = getMinecraft.invoke(null);
            if (mc == null || !Boolean.FALSE.equals(integratedRunning.invoke(mc))
                || dirProgress.get(saveLoadHandler.get(null)) != null)
                return invalidateQuests();
            Object identity = getQuestingUuid.invoke(null, localPlayer);
            if (!(identity instanceof UUID)) return invalidateQuests();
            UUID uuid = (UUID) identity;
            Object name = getName.invoke(nameCacheField.get(null), uuid);
            // Name cache returns UUID-as-string for unknown identity before login sync.
            if (!(name instanceof String) || name.equals(uuid.toString()) || ((String) name).isEmpty())
                return invalidateQuests();

            Object cache = getExtendedProps.invoke(localPlayer, "betterquesting:quest_cache");
            if (cache == null) return invalidateQuests();
            Object visible = getVisibleQuests.invoke(cache);
            if (!(visible instanceof Set<?>) || ((Set<?>) visible).isEmpty()) return invalidateQuests();

            Object db = questDatabaseField.get(null);
            if (!(db instanceof Map<?, ?>)) return invalidateQuests();
            Map<?, ?> definitions = (Map<?, ?>) db;
            if (definitions.isEmpty()) return invalidateQuests();

            long revision = ((Number)getRevision.invoke(db)).longValue();
            Map<UUID, Object> snapshot = new LinkedHashMap<>();
            boolean definitionChanged = candidateDefinitions == null || revision != candidateRevision;
            Set<String> completed = new LinkedHashSet<>();
            Map<String,String> claims=resolveClaims()?new LinkedHashMap<>():null;
            // BQ dedicated client keeps its own quest database and progress in memory.
            // getCompletionInfo does not load server disk data in this context.
            for (Map.Entry<?, ?> entry : definitions.entrySet()) {
                Object key = entry.getKey(), quest = entry.getValue();
                if (!(key instanceof UUID) || quest == null) continue;
                snapshot.put((UUID)key, quest);
                if (candidateDefinitions == null || candidateDefinitions.get(key) != quest)
                    definitionChanged = true;
                Object info = getCompletionInfo.invoke(quest, uuid);
                if (info != null) {
                    completed.add(key.toString());
                    if(claims!=null){String status=localClaimState(info);if(status!=null)claims.put(key.toString(),status);}
                }
            }
            if (snapshot.isEmpty()) return invalidateQuests();
            if (candidateDefinitions == null || candidateDefinitions.size() != snapshot.size()) definitionChanged = true;
            if (!uuid.equals(candidateOwner) || definitionChanged) {
                // Definitions changed: force consumer re-baseline; old/new sets may not be comparable.
                resetQuests();
                candidateOwner = uuid;
                candidateDefinitions = snapshot;
                candidateRevision = revision;
                candidateCompleted = completed;
                candidateSince = System.nanoTime();
                equalPolls = 1;
                acceptClaimSample(claims);
                return null;
            }
            acceptClaimSample(claims);
            if (!questReady) {
                if (!completed.equals(candidateCompleted)) {
                    candidateCompleted = completed;
                    candidateSince = System.nanoTime();
                    equalPolls = 1;
                    return null;
                }
                equalPolls++;
                if (equalPolls < BASELINE_POLLS || System.nanoTime() - candidateSince < BASELINE_NANOS)
                    return null;
                questReady = true;
            } else if (!completed.containsAll(candidateCompleted)) {
                // A bulk reset, party change, repeatable reset, or admin revocation: do not
                // treat subsequent full synchronization as new completions.
                resetQuests();
                return null;
            }
            candidateCompleted = completed;
            return Collections.unmodifiableSet(completed);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return invalidateQuests();
        }
    }

    /** Actual BQ default-language translation; may be the original quest's custom label. */
    static String questName(String uuid) {
        if (!resolveQuests() || uuid == null) return null;
        try {
            UUID key = UUID.fromString(uuid);
            Object db = questDatabaseField.get(null);
            if (!(db instanceof Map<?, ?>)) return null;
            Object quest = ((Map<?, ?>)db).get(key);
            if (quest == null) return null;
            Object value = translateQuestName.invoke(null, key, quest);
            if (!(value instanceof String)) return null;
            String name = ((String)value).trim();
            if (name.isEmpty()) return null;
            // Quest titles are useful documentary labels. Bound arbitrary server-custom labels.
            return name.length() > 256 ? name.substring(0, 256) : name;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return null;
        }
    }
}

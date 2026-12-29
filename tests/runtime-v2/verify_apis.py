#!/usr/bin/env python3
"""Static runtime API verification using original GTNH 2.9.3 production jars.
No launching a game, no redistribution. Sources pinned to pack manifest; ReplayMod
is the optional V2.0 fork supplied separately. Use Java 25 javap for GT's multi-release JAR."""
import argparse, csv, functools, hashlib, io, json, lzma, pathlib, re, subprocess, zipfile

p=argparse.ArgumentParser()
p.add_argument('--cache',required=True,type=pathlib.Path,help="Directory containing downloaded artifacts, see README")
p.add_argument('--javap',required=True,type=pathlib.Path)
p.add_argument('--forge',required=True,type=pathlib.Path)
p.add_argument('--srg-minecraft',type=pathlib.Path,help='Optional official RFG SRG Minecraft binary')
p.add_argument('--patched-source',type=pathlib.Path,help='Optional official RFG patched source jar')
a=p.parse_args()
base=a.cache.resolve(); javap=a.javap.resolve()
EXPECTED={
'pack-2.9.3.json':'a5a92c3532d433d37a82c6b535f6327b9ed4076adec322d6c01a40d3ca21ab0e',
'forgePatches.jar':'d23da7c37b2787b7b5581d40eac04df86550a053b1a850f42107115f59d75699',
'gt.jar':'2a41d8fb2efa751d8e00db95ad137d459526084010dac2818d8fd295c3c48071',
'bq.jar':'6a82e56ae46ff961005fd53c0741f265a95365e88afddc2f49d4c72fde49a38e',
'mui1-runtime.jar':'5f96ebc14bce67fdd63e6aef5c1dcd46e87982ebcfc2a57a966c40ff91aeb28e',
'mui2-runtime.jar':'941823db9138bf65f8e4a0f3bea9bf3b1378e39f30268ee0fd9432f9e4c35f90',
'replay.jar':'00d7b2ef2f7c70ca2dc0d99028f7eaaeb2787076716406cc9f23d8502cb9bb09',
'mcp-stable12.zip':'83d303a80071582cd07d41b35aa77c178d609a27c69c8472b794636eb50905b0',
'drawers.jar':'c665572acefc4b6e36e82f960e4fe8dfa05a9ba30e9ae5c96bdde4640a27488b',
'endless.jar':'9be2b3ae458a72f2cdeb3fb30b77d8528a1dcd64ef08fc69720b79335e5ce0d7',
'chunkapi.jar':'054e695ca938f20930fa59a97441df4a192ee10cd2cda77487c51a98ce06f00e',
'tc.jar':'9f7d657d8211b217b41db0a54b4b45806e0756776dd378400e7c307878f2b4d9',
'iguana.jar':'0f2b62dd3dfa348c3ab5392402b324a43ba365fe972d3c7604b1511adc320c79',
'tc-sources.jar':'0d4dafd8edf11df9d1f505d144c6e3725486f00eec9be9b2017a179e0782b851',
'iguana-sources.jar':'82e9a01972c5077c354fcb16a7cf1d5fbdc5fdd016873d47c99b1537d60a0a6b',
'minecraft-1.7.10-client.jar':'a4fc2284657544e0f4bcc964f927c2fda3e3a205178ed1d5d58883aaf9780cce'}
checks=0
def ck(condition,label):
 global checks
 if not condition: raise AssertionError(label)
 checks+=1
for f,h in EXPECTED.items():
 print(f,h)
 ck(hashlib.sha256((base/f).read_bytes()).hexdigest()==h,f+' SHA256')
  # Original release archived locally, not copied into recorder.
j=json.loads((base/'pack-2.9.3.json').read_text())
for name,version in {'GT5-Unofficial':'5.09.54.279','BetterQuesting':'3.8.96-GTNH','ModularUI':'1.3.5','ModularUI2':'2.3.99-1.7.10','lwjgl3ify':'3.1.0','StorageDrawers':'2.2.31-GTNH','TinkersConstruct':'1.14.126-GTNH','IguanaTweaksTConstruct':'2.7.15'}.items():
 ck(j['github_mods'][name]['version']==version,name+' manifest version')
for name,version in {'EndlessIDs':'1.7.4','Chunk API':'0.8.4'}.items():
 ck(j['external_mods'][name]['version']==version,name+' manifest version')
@functools.cache
def dis(jar,cls,major=21,code=False):
 return subprocess.check_output([str(javap),'--multi-release',str(major),'-cp',str(base/jar),'-p']+(['-c'] if code else [])+[cls],text=True)
def class_specs(jar,spec,versions=(21,)):
 for major in versions:
  for cls,parts in spec.items():
   data=dis(jar,cls,major)
   for name in parts: ck(name in data,cls+' '+name+' Java'+str(major))
class_specs('gt.jar',{
 'gregtech.api.metatileentity.BaseMetaTileEntity':['int getMetaTileID()','boolean isActive()','boolean isAllowedToWork()','boolean isSteampowered()','getMetaTileEntity()'],
 'gregtech.api.metatileentity.CommonBaseMetaTileEntity':['java.lang.String getLocalName()','getInventoryHandler()'],
 'gregtech.api.metatileentity.MetaTileEntity':['inventoryHandler;','getInventoryHandler()','getLocalNameKey()','getTieredVariant()'],
 'gregtech.api.metatileentity.implementations.MTEBasicMachine':['int mInputSlotCount;','mOutputItems;','int getInputSlot()','int getOutputSlot()','int getCircuitSlot()','getFluidOutputTank()','getRecipeMap()','boolean allowSelectCircuit()'],
 'gregtech.api.metatileentity.implementations.MTETieredMachineBlock':['public final byte mTier;'],
 'gregtech.api.metatileentity.implementations.MTEMultiBlockBase':['public boolean mMachine;','getErrorDisplayID()'],
 'gregtech.api.interfaces.metatileentity.IMetaTileEntity':['getLocalName()'],
 'gregtech.api.metatileentity.CommonMetaTileEntity':['mInventory;'],
 'gregtech.api.metatileentity.implementations.MTEBasicTank':['getFluidTank()'],
 'gregtech.common.blocks.GTBlockOre':['getMaterial(int)','isSmallOre(int)'],
 'gregtech.api.recipe.RecipeMap':['java.lang.String unlocalizedName;'],
 'gregtech.common.modularui2.widget.GTProgressWidget':['extends com.cleanroommc.modularui.widgets.ProgressWidget'],
 'gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTESteamMultiBlockBase':['class'],
 'gregtech.common.modularui2.sync.GhostCircuitSyncHandler':['registerIndexSync','IntSyncValue indexSync;'],
 
},versions=(21,25))
# Audit actual registered sync names and cache implementation. Neither cache-based observation
# nor an error bit constitutes the exact time of a server transaction.
for major in (21,25):
 ghost=dis('gt.jar','gregtech.common.modularui2.sync.GhostCircuitSyncHandler',major,True)
 ck('Field indexSync:Lcom/cleanroommc/modularui/value/sync/IntSyncValue' in ghost and 'PanelSyncManager.syncValue:(Ljava/lang/String;I' in ghost,'GT circuit index sync')
 ghost_widget=dis('gt.jar','gregtech.common.modularui2.widget.GhostCircuitSlotWidget',major,True)
 ck('String ghostCircuitIndex' in ghost_widget and 'GhostCircuitSyncHandler.registerIndexSync' in ghost_widget,'GT circuit index sync name')
 single=dis('gt.jar','gregtech.common.gui.modularui.singleblock.base.MTEBasicMachineBaseGui',major,True)
 for entry in ('class gregtech/common/modularui2/widget/GTProgressWidget','class com/cleanroommc/modularui/value/sync/DoubleSyncValue','MTEBasicMachine.getFluidTank:','MTEBasicMachine.getFluidOutputTank:'):
  ck(entry in single,'GT single GUI '+entry)
 gui=dis('gt.jar','gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui',major,True)
 sync=gui[gui.index(' registerSyncValues('):]
 for name in ('machine','errorID','progressTime','maxProgressTime','itemOutput','fluidOutput'):
  ck(re.search(r'// String '+name+r'\s',sync) is not None,'GT multiblock sync name '+name)
class_specs('mui2-runtime.jar',{
 'com.cleanroommc.modularui.screen.GuiContainerWrapper':['getScreen()'],
 'com.cleanroommc.modularui.screen.ModularScreen':['getContainer()','getMainPanel()'],
 'com.cleanroommc.modularui.screen.ModularContainer':['getGuiData()','getPlayer()','getSyncManager()','isClient()','isClientOnly()'],
 'com.cleanroommc.modularui.factory.PosGuiData':['getX()','getY()','getZ()','getTileEntity()'],
 'com.cleanroommc.modularui.factory.GuiData':['getWorld()','getPlayer()'],
 'com.cleanroommc.modularui.widgets.slot.ModularSlot':['isPhantom()','getSyncHandler()','isPlayerSlot('],
 'com.cleanroommc.modularui.utils.item.SlotItemHandler':['getItemHandler()','private final int index;'],
 'com.cleanroommc.modularui.value.sync.ModularSyncManager':['getMainPSM()','getCursorItem()'],
 'com.cleanroommc.modularui.value.sync.PanelSyncManager':['getSyncHandlerFromMapKey(java.lang.String)','syncHandlers;','boolean isInitialised()'],
 'com.cleanroommc.modularui.value.sync.ItemSlotSH':['private net.minecraft.item.ItemStack lastStoredItem;','getSlot()','isPlayerSlot()','isPhantom()'],
 'com.cleanroommc.modularui.value.sync.BooleanSyncValue':['java.lang.Boolean getValue()','private boolean cache;'],
 'com.cleanroommc.modularui.value.sync.IntSyncValue':['java.lang.Integer getValue()','private int cache;'],
 'com.cleanroommc.modularui.value.sync.CursorSlotSyncHandler':['readOnClient(int, net.minecraft.network.PacketBuffer)'],
 'com.cleanroommc.modularui.widgets.ProgressWidget':['IDoubleValue<?> getDoubleValue()'],
 'com.cleanroommc.modularui.api.value.IDoubleValue':['double getDoubleValue()'],
 'com.cleanroommc.modularui.api.widget.IWidget':['getChildren()'],
 'com.cleanroommc.modularui.value.sync.FluidSlotSyncHandler':['getFluidTank()','net.minecraftforge.fluids.FluidStack getValue()'],
 'com.cleanroommc.modularui.value.sync.GenericListSyncHandler':['java.util.List<T> getValue()'],
})
# Version 2.1: the actual modular UI cursor is the vanilla cursor, not an extra stack.
r=dis('mui2-runtime.jar','com.cleanroommc.modularui.value.sync.ModularSyncManager',21,True)
r=r[r.index('public net.minecraft.item.ItemStack getCursorItem();'):r.index('public void setCursorItem(')]
ck('InventoryPlayer.func_70445_o:' in r,'MUI2 uses same vanilla stack')
r=dis('mui2-runtime.jar','com.cleanroommc.modularui.value.sync.CursorSlotSyncHandler',21,True)
ck('InventoryPlayer.func_70437_b:' in r and 'InventoryPlayer.func_70445_o:' in r,'actual cursor sync reads/writes one vanilla cursor')
class_specs('drawers.jar',{
 'com.jaquadro.minecraft.storagedrawers.client.gui.GuiDrawers':['TileEntityDrawers tileDrawers;'],
 'com.jaquadro.minecraft.storagedrawers.inventory.ContainerDrawers':['getStorageInventory()','getStorageSlots()','getUpgradeSlots()'],
 'com.jaquadro.minecraft.storagedrawers.inventory.InventoryStorage':['TileEntityDrawers tile;'],
 'com.jaquadro.minecraft.storagedrawers.block.tile.TileEntityDrawers':['getDrawerCount()','getDrawer(int)','isDrawerEnabled(int)'],
 'com.jaquadro.minecraft.storagedrawers.api.storage.IDrawer':['getStoredItemPrototype()','getStoredItemCopy()','getStoredItemCount()'],
})
r=dis('drawers.jar','com.jaquadro.minecraft.storagedrawers.core.handlers.GuiHandler',21,True)
r=r[r.index('public java.lang.Object getClientGuiElement('):]
ck('World.func_147438_o:' in r and 'GuiDrawers."<init>"' in r,'drawer UI constructed from actual client world tile')
r=dis('drawers.jar','com.jaquadro.minecraft.storagedrawers.inventory.InventoryStorage',21,True)
r=r[r.index('public net.minecraft.item.ItemStack func_70301_a('):r.index('public net.minecraft.item.ItemStack func_70298_a(')]
ck('InventorySnapshot.takeSnapshot:' in r and 'StorageRenderItem.overrideStack:' in r,'avoid side-effecting StorageDrawers read path')
class_specs('endless.jar',{
 'com.falsepattern.endlessids.mixin.helpers.ChunkBiomeHook':['short[] getBiomeShortArray()'],
})
r=dis('endless.jar','com.falsepattern.endlessids.mixin.mixins.common.biome.vanilla.ChunkMixin',21,True)
ck('eid$emergencyCrash()' in r and 'crashGetBiomeArray' in r and 'UnsupportedOperationException' in r,'EID forbids vanilla biome array getter')
r=r[r.index('public net.minecraft.world.biome.BiomeGenBase func_76591_a('):r.index('public short[] getBiomeShortArray()')]
ck('65535' in r and 'saload' in r and 'ishl' in r and 'ior' in r,'EID extended id sentinel and row-major index')
ck('World.field_72995_K:Z' in r and 'BiomeGenBase.field_76771_b:' in r,'EID client uninitialized biome falls back to ocean')
r=dis('endless.jar','com.falsepattern.endlessids.managers.BiomeManager',21,True)
r=r[r.index('public void readFromBuffer('):r.index('public boolean chunkPrivilegedAccess()')]
ck('ChunkBiomeHook.getBiomeShortArray:' in r and 'ShortBuffer.get:([S)' in r,'actual EID synced short-array packet handling')
# Original vanilla artifact classes are audited with exact Forge SRG map below; never redistribute them.
r=dis('minecraft-1.7.10-client.jar','bjd',21,True)
exists=r[r.index('public boolean a(int, int);'):r.index('public void b(int, int);')]
ck('iconst_1' in exists and 'ireturn' in exists,'client ChunkProviderClient.chunkExists is always true')
provide=r[r.index('public apx d(int, int);'):r.index('public boolean a(boolean, qk);')]
ck('qd.a:(J)Ljava/lang/Object;' in provide and 'Field b:Lapx;' in provide and 'new ' not in provide,'client provideChunk is map lookup with EmptyChunk fallback, no generation')
for n,ret in [('apx','iconst_0'),('apw','iconst_1')]:
 r=dis('minecraft-1.7.10-client.jar',n,21,True)
 frag=r[r.index('public boolean g();'):]
 ck(ret in frag[:130],n+' isEmpty behavior')
r=dis('minecraft-1.7.10-client.jar','bjb',21,True)
r=r[r.index('public void a(gn);'):]
# No server inventory object or coords for these windows. Type 0=chest with InventoryBasic;
# type 9=hopper with newly allocated TileEntityHopper, *not* world TE.
ck(re.search(r'0: 76',r) is not None and 'new           #' in r and 'class rh' in r and 'Method rh."<init>":(Ljava/lang/String;ZI)V' in r,'chest OpenWindow creates synthetic InventoryBasic')
ck(re.search(r'9: 113',r) is not None and 'class api' in r and 'Method api."<init>":()V' in r,'hopper OpenWindow creates synthetic TileEntityHopper')
class_specs('mui1-runtime.jar',{
 'com.gtnewhorizons.modularui.common.internal.wrapper.ModularUIContainer':['getContext()'],
 'com.gtnewhorizons.modularui.api.forge.SlotItemHandler':['getItemHandler()','private final int index;'],
 'com.gtnewhorizons.modularui.common.internal.wrapper.ModularGui':['getContext()']})
# readOnClient writes synchronized slot cache; checkUpdate early-closes on client. Slot writes
# may alias lastStoredItem and code can force cache updates, so still observe not causally attribute.
s=dis('mui2-runtime.jar','com.cleanroommc.modularui.value.sync.ItemSlotSH',21,True)
r=s[s.index(' public void readOnClient'):s.index(' public void readOnServer')]
ck('NetworkUtils.readItemStack:' in r and 'lastStoredItem:Lnet/minecraft/item/ItemStack' in r,'client slot sync cache binary')
r=s[s.index(' private void checkUpdate('):s.index(' public void readOnClient')]
ck('PanelSyncManager.isClient:()Z' in r and 'return' in r,'server-only checkUpdate')
for cls,typ in (('BooleanSyncValue','Boolean'),('IntSyncValue','Integer')):
 s=dis('mui2-runtime.jar','com.cleanroommc.modularui.value.sync.'+cls,21,True)
 r=s[s.index('public java.lang.'+typ+' getValue();'):s.index('public boolean getBoolValue();' if typ=='Boolean' else 'public int getIntValue();')]
 ck('Field cache:' in r and 'getter' not in r,'getValue cache semantics')
class_specs('bq.jar',{
 'betterquesting.questing.QuestDatabase':['getDefinitionRevision()','INSTANCE;'],
 'betterquesting.questing.QuestLineDatabase':['INSTANCE;','UuidDatabase'],
 'betterquesting.api2.storage.IUuidDatabase':['extends com.google.common.collect.BiMap'],
 'betterquesting.api2.storage.UuidDatabase':['entrySet()','keySet()'],
 'betterquesting.api.questing.IQuest':['getTasks()','getCompletionInfo(java.util.UUID)'],
 'betterquesting.api.properties.IPropertyContainer':['getProperty(betterquesting.api.properties.IPropertyType'],
 'betterquesting.api.properties.NativeProps':['LOGIC_TASK;'],
 'betterquesting.api2.utils.QuestTranslation':['translateQuestLineName(java.util.UUID, betterquesting.api.questing.IQuestLine)','translateQuestName(java.util.UUID, betterquesting.api.questing.IQuest)'],
 'betterquesting.api.questing.tasks.ITask':['getFactoryID()'],
 'betterquesting.api2.storage.IDatabase':['getEntries()'],
 'betterquesting.api2.storage.DBEntry':['int getID()','T getValue()'],
 'betterquesting.api.utils.BigItemStack':['getBaseStack()','getOreDict()','public int stackSize;'],
 'bq_standard.tasks.TaskRetrieval':['requiredItems;','int[] getUsersProgress(java.util.UUID)','ignoreNBT;','partialMatch;','consume;','groupDetect;','autoConsume;','requireOnlyOneItem;'],
 'bq_standard.tasks.TaskOptionalRetrieval':['extends bq_standard.tasks.TaskRetrieval'],
 'bq_standard.tasks.TaskCrafting':['requiredItems;','int[] getUsersProgress(java.util.UUID)','allowCraft;','allowSmelt;','allowAnvil;'],
 'bq_standard.tasks.TaskFluid':['requiredFluids;','int[] getUsersProgress(java.util.UUID)','ignoreNbt;'],
 'bq_standard.tasks.TaskHunt':['idName;','required;','damageType;','java.lang.Integer getUsersProgress(java.util.UUID)'],
 'bq_standard.tasks.TaskLocation':['name;','dim;','biome;','structure;','range;','hideInfo;'],
})
for task,typ in (('TaskRetrieval','int[]'),('TaskCrafting','int[]'),('TaskFluid','int[]'),('TaskHunt','java.lang.Integer')):
 s=dis('bq.jar','bq_standard.tasks.'+task,21,True)
 m=s[s.index('public '+typ+' getUsersProgress('):s.index('public '+typ+' readUserProgressFromNBT')]
 ck('Field userProgress:Ljava/util/TreeMap;' in m and 'TreeMap.get' in m and 'loadFrom' not in m,task+' in-memory progress')
class_specs('replay.jar',{
 'com.replaymod.replay.ReplayModReplay':['getReplayHandler()','instance;'],
 'com.replaymod.recording.ReplayModRecording':['instance;','getConnectionEventHandler()'],
 'com.replaymod.recording.handler.ConnectionEventHandler':['getPacketListener()'],
 'com.replaymod.recording.packet.PacketListener':['getCurrentDuration()','outputPath;','startTime;','saveService;'],
})
r=dis('replay.jar','com.replaymod.recording.packet.PacketListener',21,True);r=r[r.index(' getCurrentDuration()'):]
ck('lastSentPacket:' in r[:500],'ReplayMod actual packet clock')
with zipfile.ZipFile(a.forge) as z: mapping=lzma.decompress(z.read('deobfuscation_data-1.7.10.lzma')).decode()
with zipfile.ZipFile(base/'mcp-stable12.zip') as z:
 for f,spec in {
 'fields.csv':{'field_75225_a':'slotIndex','field_75224_c':'inventory','field_75222_d':'slotNumber','field_75151_b':'inventorySlots','field_75152_c':'windowId','field_147002_h':'inventorySlots','field_71070_bA':'openContainer','field_71069_bz':'inventoryContainer','field_70457_g':'itemStack','field_75155_e':'lowerChestInventory','field_70477_b':'upperChest','field_70478_c':'lowerChest','field_76635_g':'xPosition','field_76647_h':'zPosition','field_76636_d':'isChunkLoaded','field_76651_r':'blockBiomeArray','field_145850_b':'worldObj','field_145851_c':'xCoord','field_145848_d':'yCoord','field_145849_e':'zCoord','field_76756_M':'biomeID','field_76791_y':'biomeName'},
 'methods.csv':{'func_72807_a':'getBiomeGenForCoords','func_75211_c':'getStack','func_75219_a':'getSlotStackLimit','func_70445_o':'getItemStack','func_70437_b':'setItemStack','func_85151_d':'getLowerChestInventory','func_90010_a':'isPartOfLargeChest','func_72863_F':'getChunkProvider','func_73154_d':'provideChunk','func_73149_a':'chunkExists','func_76621_g':'isEmpty','func_150568_d':'getBiome'},
 }.items():
  table={r['searge']:r['name'] for r in csv.DictReader(io.TextIOWrapper(z.open(f),'utf8'))}
  for srgn,n in spec.items():
   ck(table.get(srgn)==n,srgn+' name '+n);ck('/'+srgn in mapping,srgn+' Forge mapping')
for entry in ('FD: aal/a net/minecraft/inventory/ContainerHopper/field_94538_a','CL: api net/minecraft/tileentity/TileEntityHopper','CL: rh net/minecraft/inventory/InventoryBasic','CL: bfs net/minecraft/client/gui/GuiHopper','CL: bfi net/minecraft/client/gui/inventory/GuiChest','CL: bjd net/minecraft/client/multiplayer/ChunkProviderClient','CL: apx net/minecraft/world/chunk/Chunk','CL: apw net/minecraft/world/chunk/EmptyChunk','MD: bjb/a (Lgn;)V net/minecraft/client/network/NetHandlerPlayClient/func_147265_a'):
 ck(entry in mapping,'official owner map '+entry)

# 2.2: exact TiC and Iguana production classes plus release sources. GT's TGregworks
# registers materials in the same TiC registry; it is not a distinct AOE tool engine.
class_specs('tc.jar',{
 'tconstruct.library.tools.ToolCore':['getPartAmount()','getDamage(net.minecraft.item.ItemStack)'],
 'tconstruct.library.tools.AOEHarvestTool':['int breakRadius;','int breakDepth;','extends tconstruct.library.tools.HarvestTool'],
 'tconstruct.library.tools.HarvestTool':['isEffective(net.minecraft.block.Block, int)'],
 'tconstruct.items.tools.Hammer':['extends tconstruct.library.tools.AOEHarvestTool'],
 'tconstruct.items.tools.Excavator':['extends tconstruct.library.tools.AOEHarvestTool'],
 'tconstruct.items.tools.LumberAxe':['extends tconstruct.library.tools.AOEHarvestTool'],
 'tconstruct.items.tools.Battleaxe':['extends tconstruct.library.tools.AOEHarvestTool'],
 'tconstruct.items.tools.Scythe':['extends tconstruct.library.tools.Weapon'],
 'tconstruct.library.TConstructRegistry':['toolMaterials;','getMaterial(int)'],
 'tconstruct.library.tools.ToolMaterial':['java.lang.String materialName;','localizedName()'],
 'tconstruct.tools.inventory.CraftingStationContainer':['worldObj;','posX;','posY;','posZ;','craftMatrix;','craftResult;','logic;','player;'],
 'tconstruct.tools.gui.CraftingStationGui':['class'],
 'tconstruct.tools.logic.CraftingStationLogic':['class'],
})
r=dis('tc.jar','tconstruct.library.tools.ToolCore',21,True)
r=r[r.index('public int getDamage(net.minecraft.item.ItemStack)'):r.index('public int getDisplayDamage(')]
ck('Item.setDamage:' in r and 'String Damage' in r and 'String TotalDurability' in r,'TiC damage getter writes raw metadata, use numeric whitelist instead')
r=dis('tc.jar','tconstruct.library.tools.AOEHarvestTool',21,True)
for val in ('World.field_72995_K','String InfiTool','String Broken','String Width++','String Height++','BlockSideHitListener.getSideHit','isEffective:','AoEExclusionList.isBlockExcluded','breakRadius:I','breakDepth:I'):
 ck(val in r,'TiC actual AOE semantics '+val)
r=dis('tc.jar','tconstruct.library.TConstructRegistry',21,True)
r=r[r.index('public static tconstruct.library.tools.ToolMaterial getMaterial(int)'):r.index('public static tconstruct.library.tools.ToolMaterial getMaterial(java.lang.String)')]
ck('Map.get:' in r or 'HashMap.get:' in r,'registered material ID map')
ck('MaterialID.Wood' in r or 'iconst_0' in r,'unknown ID fallback not safe')
with zipfile.ZipFile(base/'tc-sources.jar') as z:
 src=z.read('tconstruct/library/crafting/ToolBuilder.java').decode()
 for key in ('Head','Handle','Accessory','Extra','TotalDurability','BaseDurability','Damage','Attack','MiningSpeed','HarvestLevel','Unbreaking','Modifiers'):
  ck('setInteger("'+key+'"' in src,'TiC exact builder numeric key '+key)
 for mod,key in [('ModLapis','Lapis'),('ModRedstone','Redstone'),('ModAttack','ModAttack'),('ModBlaze','Blaze')]:
  src=z.read('tconstruct/modifiers/tools/'+mod+'.java').decode()
  ck('"'+key+'"' in src and 'getIntArray(key)' in src and 'keyPair[0]' in src,'TiC modifier numeric counter '+key)
 src=z.read('tconstruct/tools/inventory/SlotCraftingStation.java').decode()
 ck('consumeIngredients(player, stack)' in src and 'instanceof IModifyable' in src and 'super.onPickupFromSlot(player, stack)' in src,'TiC custom modification path and vanilla fallback')
with zipfile.ZipFile(base/'iguana-sources.jar') as z:
 src=z.read('iguanaman/iguanatweakstconstruct/leveling/LevelingLogic.java').decode()
 ck('TAG_LEVEL = "ToolLevel"' in src and 'setInteger(TAG_LEVEL, 1)' in src and 'TAG_IS_BOOSTED = "HarvestLevelModified"' in src,'Iguana exact level/boost fields')
class_specs('iguana.jar',{'iguanaman.iguanatweakstconstruct.leveling.LevelingLogic':['TAG_LEVEL;','getLevel(net.minecraft.nbt.NBTTagCompound)','isBoosted(net.minecraft.nbt.NBTTagCompound)']})
class_specs('bq.jar',{
 'betterquesting.api.questing.IQuest':['getRewards()'],
 'betterquesting.api.questing.rewards.IReward':['getFactoryID()'],
 'bq_standard.rewards.RewardItem':['getItemOutputs()'],
 'bq_standard.rewards.RewardChoice':['choices;','getItemOutputs()'],
 'bq_standard.rewards.RewardXP':['int amount;','boolean levels;'],
 'bq_standard.rewards.RewardQuestCompletion':['java.util.UUID questNum;'],
})
r=dis('bq.jar','betterquesting.questing.QuestInstance',21,True)
claim=r[r.index('public void claimReward('):]
ck('PartyManager.getRewardClaimants:' in claim and 'String claimed' in claim and 'String rewardForfeited' in claim,'actual claimant flags party-wide, no actor inference')
complete=r[r.index('public net.minecraft.nbt.NBTTagCompound getCompletionInfo('):r.index('public void setCompletionInfo(')]
ck('requireProgressLoaded:' in complete and 'HashMap.get:' in complete,'local quest completion record lookup')
for major in (21,25):
 r=dis('gt.jar','gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui',major,True)
 sync=r[r.index(' registerSyncValues('):]
 for key in ('shutdownReason','checkRecipeResult','machineActive'):
  ck(re.search(r'// String '+key+r'\s',sync) is not None,'GT diagnostic cache '+key)
 for val in ('GenericSyncValue.builder:','ShutdownReasonAdapter','CheckRecipeResultAdapter'):
  ck(val in sync,'GT diagnostic adapter '+val)
class_specs('mui2-runtime.jar',{'com.cleanroommc.modularui.value.sync.AbstractGenericSyncValue':['getValue()']})
class_specs(str(a.forge.resolve()),{'cpw.mods.fml.common.gameevent.PlayerEvent$ItemCraftedEvent':['crafting;','craftMatrix;'],
       'net.minecraftforge.event.entity.player.AttackEntityEvent':['target;'],'net.minecraftforge.event.entity.player.PlayerEvent':['entityPlayer;']})
if a.srg_minecraft:
 class_specs(str(a.srg_minecraft.resolve()),{
  'net.minecraft.client.Minecraft':['func_147104_D()','func_71387_A()','func_71401_C()'],
  'net.minecraft.client.multiplayer.ServerData':['field_78845_b;'],
  'net.minecraft.server.MinecraftServer':['func_71270_I()'],
  'net.minecraft.entity.EntityLivingBase':['float func_110143_aJ()','float func_110138_aP()'],
  'net.minecraft.entity.EntityList':['func_75621_b(net.minecraft.entity.Entity)'],
  'net.minecraft.entity.Entity':['field_70170_p;'],
  'net.minecraft.inventory.ContainerPlayer':['field_75181_e;','field_75179_f;'],
  'net.minecraft.inventory.ContainerWorkbench':['field_75162_e;','field_75160_f;'],
  'net.minecraft.client.gui.inventory.GuiInventory':['class'],
  'net.minecraft.client.gui.inventory.GuiCrafting':['class'],
  'net.minecraft.inventory.InventoryCrafting':['func_70302_i_()','func_70301_a(int)'],
  'net.minecraft.entity.player.InventoryPlayer':['field_70461_c;'],
  'net.minecraft.item.ItemStack':['field_77991_e;','func_77978_p()'],
  'net.minecraft.item.Item':['field_77699_b;'],
  'net.minecraft.nbt.NBTTagCompound':['func_150297_b(java.lang.String, int)','func_74764_b(java.lang.String)','func_74762_e(java.lang.String)','func_74759_k(java.lang.String)','func_74775_l(java.lang.String)','func_74767_n(java.lang.String)'],
 })
if a.patched_source:
 with zipfile.ZipFile(a.patched_source) as z:
  src=z.read('net/minecraft/inventory/SlotCrafting.java').decode()
  src=src[src.index('public void func_82870_a('):]
  ck(src.index('firePlayerCraftingEvent(')<src.index('field_75239_a.func_70298_a('),'Forge callback pre-consumption exact source')


class_specs('tc.jar',{
 'tconstruct.tools.items.Bowstring':['class'],
 'tconstruct.tools.items.Fletching':['class'],
 'tconstruct.library.tools.BowstringMaterial':['extends tconstruct.library.tools.CustomMaterial'],
 'tconstruct.library.tools.FletchingMaterial':['extends tconstruct.library.tools.CustomMaterial'],
 'tconstruct.library.tools.CustomMaterial':['materialID;','craftingItem;'],
 'tconstruct.library.tools.DynamicToolPart':['customMaterialClass;'],
 'tconstruct.library.TConstructRegistry':['getCustomMaterial(int, java.lang.Class'],
 'tconstruct.library.tools.ToolCore':['getHeadItem()','getHandleItem()','getAccessoryItem()','getExtraItem()'],
})
with zipfile.ZipFile(base/'tc-sources.jar') as z:
 src=z.read('tconstruct/library/TConstructRegistry.java').decode()
 ck('mat.getClass().equals(clazz) && mat.materialID == materialID' in src,'exact custom material type + ID, no fallback')
 src=z.read('tconstruct/items/tools/Shortbow.java').decode()
 ck('return TinkerWeaponry.bowstring;' in src,'shortbow handle uses specific bowstring item')
 src=z.read('tconstruct/weaponry/weapons/Crossbow.java').decode()
 ck('return TinkerWeaponry.bowstring;' in src,'crossbow accessory uses specific bowstring item')
 src=z.read('tconstruct/items/tools/Arrow.java').decode()
 ck('return TinkerWeaponry.fletching;' in src,'arrow accessory uses specific fletching item')
class_specs('gt.jar',{
 'gregtech.api.structure.error.PositionedStructureError':['final int x;','final int y;','final int z;','expectedBlocks;'],
 'gregtech.api.structure.error.TranslatableStructureError':['TranslatableText message;','message()'],
 'gregtech.api.structure.error.SingletonStructureError':['String langKey;','langKey()'],
 'gregtech.api.structure.error.LangText':['String key;','key()'],
},versions=(21,25))

print('ACTUAL_PINNED_BINARY_STATIC_PASS assertions='+str(checks))

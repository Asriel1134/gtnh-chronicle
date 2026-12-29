package audit;
import com.gtnewhorizons.retrofuturabootstrap.Main;
import com.gtnewhorizons.retrofuturabootstrap.RfbSystemClassLoader;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

/** Genuine pinned MUI2 primitives & BQ chapter map classes loaded by RFB. No MC world. */
public final class RfbBinaryFixture {
  static Class<?> c(ClassLoader l,String n) throws Exception {
    Class<?> type=Class.forName(n,true,l);
    if(type.getClassLoader()!=l||type.getModule().isNamed())
      throw new AssertionError("Dependency not in actual RFB launch child: "+n);
    return type;
  }
  static void ck(boolean x,String reason){if(!x)throw new AssertionError(reason);}
  // The isolated vanilla registry is populated only for one synthetic test item.
  static void checkCallRegistry(Method call,Object registry,Object item) throws Exception {
    call.invoke(null,registry,new String[]{"func_148756_a"},new Object[]{32765,"fixture:chronicle_storage",item});
    Object key=call.invoke(null,registry,new String[]{"func_148750_c"},new Object[]{item});
    ck("fixture:chronicle_storage".equals(key),"fixture synthetic item registered");
  }
  private static Method cookingGrid(Class<?> capture) throws Exception {
    Method m=capture.getDeclaredMethod("grid",Object.class);m.setAccessible(true);return m;
  }
  public static void main(String[] argv) throws Exception {
    Main.compatLoader=(RfbSystemClassLoader)ClassLoader.getSystemClassLoader();
    Main.launchLoader=Main.compatLoader.getChildLoader();
    ClassLoader child=(ClassLoader)Main.launchLoader;
    Thread.currentThread().setContextClassLoader(child);
    System.out.println("RFB version="+Main.rfbVersion()+" java="+System.getProperty("java.version"));
    Class<?> gtIds=c(child,"gregtech.api.enums.MetaTileEntityIDs");
    Object hammer=gtIds.getField("STEAM_FORGE_HAMMER").get(null), hpHammer=gtIds.getField("HP_STEAM_FORGE_HAMMER").get(null);
    ck(gtIds.getField("ID").getInt(hammer)==112 && gtIds.getField("ID").getInt(hpHammer)==113,
       "real GT enum registration for the prior real user test");
    Class<?> db=c(child,"betterquesting.api2.storage.UuidDatabase");
    Object obj=db.getConstructor().newInstance();
    ck(obj instanceof Map,"BQ UUID database no longer Map");
    @SuppressWarnings("unchecked") Map<UUID,String> m=(Map<UUID,String>)obj;
    UUID id=new UUID(1,2);m.put(id,"fixture");
    ck(m.containsKey(id)&&"fixture".equals(m.get(id)),"BQ actual chapter map semantics");
    Class<?> entry=c(child,"betterquesting.api2.storage.DBEntry");
    Object row=entry.getConstructor(int.class,Object.class).newInstance(5,"fixture");
    ck(Objects.equals(entry.getMethod("getID").invoke(row),5)&&Objects.equals(entry.getMethod("getValue").invoke(row),"fixture"),"BQ DBEntry");
    // ValueSyncHandler#getValue() methods have an ordinary cache; demonstrate loading the
    // actual API classes instead of asserting a caller's mocks alone.
    // Their reflective methods may require MC types when enumerated; explicitly use
    // method handles where possible to avoid eagerly resolving unrelated signatures.
    Class<?> b=c(child,"com.cleanroommc.modularui.value.sync.BooleanSyncValue");
    Class<?> i=c(child,"com.cleanroommc.modularui.value.sync.IntSyncValue");
    java.lang.invoke.MethodHandles.Lookup lookup=java.lang.invoke.MethodHandles.publicLookup();
    java.lang.invoke.MethodHandle ctorB=lookup.findConstructor(b, java.lang.invoke.MethodType.methodType(void.class,BooleanSupplier.class));
    java.lang.invoke.MethodHandle ctorI=lookup.findConstructor(i, java.lang.invoke.MethodType.methodType(void.class,IntSupplier.class));
    try {
      AtomicBoolean boolSrc=new AtomicBoolean(true); AtomicInteger intSrc=new AtomicInteger(29);
      Object bv=ctorB.invoke((BooleanSupplier)boolSrc::get), iv=ctorI.invoke((IntSupplier)intSrc::get);
      Object beforeB=lookup.findVirtual(b,"getValue",java.lang.invoke.MethodType.methodType(Boolean.class)).invoke(bv);
      Object beforeI=lookup.findVirtual(i,"getValue",java.lang.invoke.MethodType.methodType(Integer.class)).invoke(iv);
      ck(Boolean.TRUE.equals(beforeB) && Integer.valueOf(29).equals(beforeI),"initial actual ValueSync caches");
      boolSrc.set(false);intSrc.set(64);
      ck(Boolean.TRUE.equals(lookup.findVirtual(b,"getValue",java.lang.invoke.MethodType.methodType(Boolean.class)).invoke(bv)),
         "getValue must read stable cache, not directly invoke getter");
      ck(Integer.valueOf(29).equals(lookup.findVirtual(i,"getValue",java.lang.invoke.MethodType.methodType(Integer.class)).invoke(iv)),
         "getValue must read stable integer cache");
      Class<?> registrar=c(child,"com.cleanroommc.modularui.value.sync.ISyncRegistrar");
      Object key=lookup.findStatic(registrar,"makeSyncKey",java.lang.invoke.MethodType.methodType(String.class,String.class,int.class)).invoke("machine",0);
      ck("machine:0".equals(key),"exact MUI2 sync cache key");
      if(argv.length>0){
        Class<?> game=c(child,"dev.chronicle.Game");
        Method call=game.getDeclaredMethod("call",Object.class,String[].class,Object[].class);
        call.setAccessible(true);
        ck(Objects.equals(call.invoke(null,bv,new String[]{"getValue"},new Object[0]),beforeB),"release Game.call boolean cache");
        ck(Objects.equals(call.invoke(null,iv,new String[]{"getValue"},new Object[0]),beforeI),"release Game.call integer cache");
        ck(Objects.equals(call.invoke(null,row,new String[]{"getID"},new Object[0]),5),"release Game.call DBEntry.getID");
        ck(Objects.equals(call.invoke(null,row,new String[]{"getValue"},new Object[0]),"fixture"),"release Game.call DBEntry.getValue");
        Method field=game.getDeclaredMethod("field",Object.class,String[].class);
        field.setAccessible(true);
        ck(Objects.equals(field.invoke(null,hammer,new String[]{"ID"}),112),"release Game.field real GT machine identifier");
        System.out.println("RFB_RELEASE_REFLECTION_PASS actual GT ID, MUI2 and BQ primitives");
        if(argv.length>1 && "real-srg-mc".equals(argv[1])){
          // Actual linked game classes, not a running world. Synthetic ByteBuf, local cache only.
          Class<?> packetC=c(child,"net.minecraft.network.PacketBuffer");
          Class<?> byteBuf=c(child,"io.netty.buffer.ByteBuf");
          Class<?> unpooled=c(child,"io.netty.buffer.Unpooled");
          Object raw=unpooled.getMethod("buffer").invoke(null);
          Object packet=packetC.getConstructor(byteBuf).newInstance(raw);
          byteBuf.getMethod("writeBoolean",boolean.class).invoke(raw,false);
          packetC.getMethod("func_150787_b",int.class).invoke(packet,321);
          lookup.findVirtual(b,"read",java.lang.invoke.MethodType.methodType(void.class,packetC)).invoke(bv,packet);
          lookup.findVirtual(i,"read",java.lang.invoke.MethodType.methodType(void.class,packetC)).invoke(iv,packet);
          ck(Boolean.FALSE.equals(call.invoke(null,bv,new String[]{"getValue"},new Object[0])),"actual B sync read via PacketBuffer");
          ck(Integer.valueOf(321).equals(call.invoke(null,iv,new String[]{"getValue"},new Object[0])),"actual I sync read via PacketBuffer");
          byteBuf.getMethod("release").invoke(raw);
          // Actual BQ in-memory progress implementations; no server, quest DB or user data.
          Class<?> taskBase=c(child,"bq_standard.tasks.base.TaskProgressableBase");
          java.lang.reflect.Field progress=taskBase.getDeclaredField("userProgress");
          progress.setAccessible(true);
          for(String n:new String[]{"TaskRetrieval","TaskCrafting","TaskFluid","TaskHunt"}){
            Class<?> cl=c(child,"bq_standard.tasks."+n); Object task=cl.getConstructor().newInstance();
            @SuppressWarnings("unchecked") Map<UUID,Object> map=(Map<UUID,Object>)progress.get(task);
            UUID other=new UUID(3,4);Object initial;
            if(n.equals("TaskHunt")){
              initial=call.invoke(null,task,new String[]{"getUsersProgress"},new Object[]{id});
              ck(Integer.valueOf(0).equals(initial),"hunt progress initial");
              map.put(id,7);map.put(other,89);
              ck(Integer.valueOf(7).equals(call.invoke(null,task,new String[]{"getUsersProgress"},new Object[]{id})),"hunt progress local");
            } else {
              java.lang.reflect.Field req=cl.getField(n.equals("TaskFluid")?"requiredFluids":"requiredItems");
              @SuppressWarnings("unchecked") List<Object> list=(List<Object>)req.get(task);
              list.add(null);list.add(null); // only list size matters; no material data consumed
              initial=call.invoke(null,task,new String[]{"getUsersProgress"},new Object[]{id});
              ck(initial instanceof int[] && Arrays.equals((int[])initial,new int[]{0,0}),n+" initial");
              map.put(id,new int[]{3,4});map.put(other,new int[]{8,9});
              Object updated=call.invoke(null,task,new String[]{"getUsersProgress"},new Object[]{id});
              ck(updated instanceof int[] && Arrays.equals((int[])updated,new int[]{3,4}),n+" progress for only local identity");
            }
          }
          if(argv.length>2 && argv[2].startsWith("v21")){
            boolean v21Release=argv[2].equals("v21");
            // The actual client cursor field and method are tested on an isolated
            // InventoryPlayer with no player/world. CursorAccessor is production code,
            // and null owner / null item are only used to avoid game initialization.
            Class<?> inventoryClass=c(child,"net.minecraft.entity.player.InventoryPlayer");
            Class<?> playerClass=Class.forName("net.minecraft.entity.player.EntityPlayer",false,child);
            Object inventory=lookup.findConstructor(inventoryClass,java.lang.invoke.MethodType.methodType(void.class,playerClass)).invoke((Object)null);
            Class<?> stackClass=c(child,"net.minecraft.item.ItemStack");
            Class<?> itemClass=Class.forName("net.minecraft.item.Item",false,child);
            Object stack=lookup.findConstructor(stackClass,java.lang.invoke.MethodType.methodType(void.class,itemClass,int.class,int.class)).invoke(null,17,4);
            lookup.findVirtual(inventoryClass,"func_70437_b",java.lang.invoke.MethodType.methodType(void.class,stackClass)).invoke(inventory,stack);
            if(v21Release){
            Class<?> cursor=c(child,"dev.chronicle.InventoryCapture$CursorAccessor");
            java.lang.reflect.Constructor<?> cc=cursor.getDeclaredConstructor(Class.class);cc.setAccessible(true);
            Object accessor=cc.newInstance(inventoryClass);
            Method read=cursor.getDeclaredMethod("read",Object.class);read.setAccessible(true);
            ck(read.invoke(accessor,inventory)==stack,"release InventoryCapture.CursorAccessor exact real SRG cursor");
            ck(field.invoke(null,inventory,new String[]{"field_70457_g"})==stack,"real cursor field identity");
            lookup.findVirtual(inventoryClass,"func_70437_b",java.lang.invoke.MethodType.methodType(void.class,stackClass)).invoke(inventory,(Object)null);
            ck(read.invoke(accessor,inventory)==null,"release InventoryCapture.CursorAccessor distinguishes empty from unavailable");
            } else {
              ck(field.invoke(null,inventory,new String[]{"field_70457_g"})==stack,"real cursor field identity");
              ck(call.invoke(null,inventory,new String[]{"func_70445_o"},new Object[0])==stack,"real cursor accessor identity");
            }
            Class<?> providerClass=c(child,"net.minecraft.client.multiplayer.ChunkProviderClient");
            Class<?> worldClass=Class.forName("net.minecraft.world.World",false,child);
            Class<?> chunkClass=c(child,"net.minecraft.world.chunk.Chunk");
            Object provider=lookup.findConstructor(providerClass,java.lang.invoke.MethodType.methodType(void.class,worldClass)).invoke((Object)null);
            java.lang.invoke.MethodHandle lookupChunk=lookup.findVirtual(providerClass,"func_73154_d",java.lang.invoke.MethodType.methodType(chunkClass,int.class,int.class));
            Object blank=lookupChunk.invoke(provider,-14,9);
            ck("net.minecraft.world.chunk.EmptyChunk".equals(blank.getClass().getName()),"actual absent chunk returns EmptyChunk");
            ck(Boolean.TRUE.equals(call.invoke(null,provider,new String[]{"func_73149_a"},new Object[]{-14,9})),"actual client chunkExists true even missing");
            Object loaded=lookup.findVirtual(providerClass,"func_73158_c",java.lang.invoke.MethodType.methodType(chunkClass,int.class,int.class)).invoke(provider,-14,9);
            ck(lookupChunk.invoke(provider,-14,9)==loaded,"actual loaded chunk lookup identity");
            ck(Boolean.FALSE.equals(call.invoke(null,loaded,new String[]{"func_76621_g"},new Object[0])),"actual real loaded chunk nonempty");
            ck(Integer.valueOf(-14).equals(field.invoke(null,loaded,new String[]{"field_76635_g"})),"actual negative chunk coordinate");
            ck(Integer.valueOf(9).equals(field.invoke(null,loaded,new String[]{"field_76647_h"})),"actual positive chunk coordinate");
            ck(Boolean.TRUE.equals(field.invoke(null,loaded,new String[]{"field_76636_d"})),"actual chunk loaded flag");
            Object ba=field.invoke(null,loaded,new String[]{"field_76651_r"});
            ck(ba instanceof byte[] && ((byte[])ba).length==256 && (((byte[])ba)[15]&255)==255,"actual raw biome data uninitialized sentinel");
            if(v21Release){
              Class<?> travel=c(child,"dev.chronicle.Travel");
              Method column=travel.getDeclaredMethod("columnBiome",Object.class,int.class,int.class);
              column.setAccessible(true);
              ck(Integer.valueOf(-1).equals(column.invoke(null,loaded,-209,144)),"release rejects actual untouched vanilla biome sentinel");
              byte[] bytes=(byte[])ba; int idx=((144&15)<<4)|(-209&15);bytes[idx]=42;
              ck(Integer.valueOf(42).equals(column.invoke(null,loaded,-209,144)),"release reads actual vanilla column raw id at negative coords");
              ck((bytes[idx]&255)==42,"release must not modify biome data");
            }
            Object syntheticItem=lookup.findConstructor(itemClass,java.lang.invoke.MethodType.methodType(void.class)).invoke();
            Object registry=field.invoke(null,itemClass,new String[]{"field_150901_e"});
            checkCallRegistry(call,registry,syntheticItem);
            Object storageStack=lookup.findConstructor(stackClass,java.lang.invoke.MethodType.methodType(void.class,itemClass,int.class,int.class)).invoke(syntheticItem,12,3);
            Object playerStack=lookup.findConstructor(stackClass,java.lang.invoke.MethodType.methodType(void.class,itemClass,int.class,int.class)).invoke(syntheticItem,53,3);
            call.invoke(null,inventory,new String[]{"func_70299_a"},new Object[]{0,playerStack});
            Class<?> inventoryInterface=Class.forName("net.minecraft.inventory.IInventory",false,child);
            Class<?> basic=c(child,"net.minecraft.inventory.InventoryBasic");
            Class<?> chest=c(child,"net.minecraft.inventory.ContainerChest");
            Class<?> hopper=c(child,"net.minecraft.inventory.ContainerHopper");
            for(int size:new int[]{5,27,54}){
              // Actual vanilla classes, synthetic backing as per MP OpenWindow.
              Object storage=size==5
                  ?lookup.findConstructor(c(child,"net.minecraft.tileentity.TileEntityHopper"),java.lang.invoke.MethodType.methodType(void.class)).invoke()
                  :lookup.findConstructor(basic,java.lang.invoke.MethodType.methodType(void.class,String.class,boolean.class,int.class)).invoke("fixture",false,size);
              call.invoke(null,storage,new String[]{"func_70299_a"},new Object[]{0,storageStack});
              Object storageWindow=size==5
                  ?lookup.findConstructor(hopper,java.lang.invoke.MethodType.methodType(void.class,inventoryClass,inventoryInterface)).invoke(inventory,storage)
                  :lookup.findConstructor(chest,java.lang.invoke.MethodType.methodType(void.class,inventoryInterface,inventoryInterface)).invoke(inventory,storage);
              Object backing=size==5 ? field.invoke(null,storageWindow,new String[]{"field_94538_a"}):
                  call.invoke(null,storageWindow,new String[]{"func_85151_d"},new Object[0]);
              ck(backing==storage,"real backing association for displayed storage");
              Object sl=field.invoke(null,storageWindow,new String[]{"field_75151_b"});
              ck(sl instanceof List && ((List<?>)sl).size()==size+36,"real window slot topology");
              int owned=0;
              for(Object slot:(List<?>)sl)if(field.invoke(null,slot,new String[]{"field_75224_c"})==storage)owned++;
              ck(owned==size,"actual slot identity excludes all player slots");
              if(v21Release){
                Class<?> capture=c(child,"dev.chronicle.StorageCapture");
                Class<?> bound=c(child,"dev.chronicle.StorageCapture$Bound");
                java.lang.reflect.Constructor<?> bc=bound.getDeclaredConstructors()[0];bc.setAccessible(true);
                Object descriptor=bc.newInstance(storageWindow,null,storage,null,size==5?"hopper":size==27?"chest":"double_chest","vanilla_displayed_container","unbound_current_client_container",null,null,null,null);
                Method snap=capture.getDeclaredMethod("snapshot",bound);snap.setAccessible(true);
                Object result=snap.invoke(null,descriptor);
                ck(result instanceof Map && ((Map<?,?>)result).size()==size,"release storage snapshot exact actual GUI-owned slot count");
                Object first=((Map<?,?>)result).get(0);
                ck(first instanceof Map && Integer.valueOf(12).equals(((Map<?,?>)first).get("count")),"release reads true storage count, not player count");
                long nonempty=((Map<?,?>)result).values().stream().filter(Objects::nonNull).count();
                ck(nonempty==1,"release must not leak player-owned slot into storage snapshot");
              }
            }
            if(argv.length>3&&argv[3].equals("v22")){
              Class<?> nbt=c(child,"net.minecraft.nbt.NBTTagCompound");
              Object tag=lookup.findConstructor(nbt,java.lang.invoke.MethodType.methodType(void.class)).invoke();
              call.invoke(null,tag,new String[]{"func_74768_a"},new Object[]{"Damage",123});
              call.invoke(null,tag,new String[]{"func_74757_a"},new Object[]{"Broken",false});
              call.invoke(null,tag,new String[]{"func_74772_a"},new Object[]{"ToolLevel",Long.valueOf(5)});
              Class<?> capture=c(child,"dev.chronicle.ToolCapture");
              Method integer=capture.getDeclaredMethod("integer",Object.class,String.class);integer.setAccessible(true);
              ck(Integer.valueOf(123).equals(integer.invoke(null,tag,"Damage")),"release typed numeric reader real NBTTagCompound");
              ck(integer.invoke(null,tag,"Missing")==null&&integer.invoke(null,tag,"ToolLevel")==null,"release rejects missing or wrong typed numeric tag");
              Method bool=capture.getDeclaredMethod("bool",Map.class,Object.class,String.class,String.class);bool.setAccessible(true);
              Map<String,Object> mapped=new HashMap<>();
              bool.invoke(null,mapped,tag,"Broken","broken");
              bool.invoke(null,mapped,tag,"Width++","aoe_width_expanded");
              ck(Boolean.FALSE.equals(mapped.get("broken"))&&Boolean.FALSE.equals(mapped.get("aoe_width_expanded")),"release exact actual boolean, absent defaults false");
              ck(Boolean.FALSE.equals(call.invoke(null,tag,new String[]{"func_74764_b"},new Object[]{"Width++"})),"read-only absence remains absent");
              ck(Integer.valueOf(123).equals(call.invoke(null,tag,new String[]{"func_74762_e"},new Object[]{"Damage"})),"read-only damage remains unchanged");
              Object vanillaTool=lookup.findConstructor(itemClass,java.lang.invoke.MethodType.methodType(void.class)).invoke();
              java.lang.reflect.Field durability=itemClass.getDeclaredField("field_77699_b");durability.setAccessible(true);durability.setInt(vanillaTool,500);
              call.invoke(null,registry,new String[]{"func_148756_a"},new Object[]{32764,"minecraft:chronicle_fixture_tool",vanillaTool});
              Object toolStack=lookup.findConstructor(stackClass,java.lang.invoke.MethodType.methodType(void.class,itemClass,int.class,int.class)).invoke(vanillaTool,1,11);
              call.invoke(null,toolStack,new String[]{"func_77982_d"},new Object[]{tag});
              Method describe=capture.getDeclaredMethod("describeStack",Object.class);describe.setAccessible(true);
              Object equipment=describe.invoke(null,toolStack);
              ck(equipment instanceof Map<?,?>,"release actual vanilla equipment descriptor");
              Map<?,?> desc=(Map<?,?>)equipment;
              ck("vanilla_damageable".equals(desc.get("tool_family"))&&Integer.valueOf(11).equals(desc.get("damage"))&&Integer.valueOf(500).equals(desc.get("max_durability"))&&Integer.valueOf(0).equals(desc.get("meta")),"actual raw vanilla equipment durability and variant");
              ck(Integer.valueOf(11).equals(field.invoke(null,toolStack,new String[]{"field_77991_e"})),"read-only actual ItemStack metadata remains unchanged");
              Class<?> matrixType=c(child,"net.minecraft.inventory.InventoryCrafting");
              Class<?> containerType=Class.forName("net.minecraft.inventory.Container",false,child);
              Object backing=lookup.findConstructor(basic,java.lang.invoke.MethodType.methodType(void.class,String.class,boolean.class,int.class)).invoke("fixture",false,27);
              Object ownerWindow=lookup.findConstructor(chest,java.lang.invoke.MethodType.methodType(void.class,inventoryInterface,inventoryInterface)).invoke(inventory,backing);
              Class<?> craftingCapture=c(child,"dev.chronicle.CraftingCapture");
              Method grid=cookingGrid(craftingCapture);
              for(int width:new int[]{2,3}){
                Object matrix=lookup.findConstructor(matrixType,java.lang.invoke.MethodType.methodType(void.class,containerType,int.class,int.class)).invoke(ownerWindow,width,width);
                call.invoke(null,matrix,new String[]{"func_70299_a"},new Object[]{width*width-1,storageStack});
                Object snapshot=grid.invoke(null,matrix);
                ck(snapshot!=null,"actual vanilla crafting matrix recognized");
                java.lang.reflect.Field slots=snapshot.getClass().getDeclaredField("slots");slots.setAccessible(true);
                Map<?,?> actualSlots=(Map<?,?>)slots.get(snapshot);
                ck(actualSlots.size()==width*width&&actualSlots.values().stream().filter(Objects::nonNull).count()==1,"actual crafting matrix size and only matching slot");
                ck(Integer.valueOf(12).equals(((Map<?,?>)actualSlots.get(width*width-1)).get("count")),"actual last crafting slot true stack count");
              }
              System.out.println("RFB_V22_CRAFT_GRID_REAL_SRG_PASS actual 2x2 / 3x3 InventoryCrafting snapshots from packaged code");
              System.out.println("RFB_V22_TOOL_NBT_REAL_SRG_PASS typed numeric/boolean and untouched absent/malformed keys");
            }
            System.out.println("RFB_V21_CURSOR_CHUNK_REAL_SRG_PASS actual SRG cursor accessor, missing/loaded chunk distinction, untouched biome sentinel");
            System.out.println("RFB_V21_STORAGE_REAL_SRG_PASS actual hopper (5), chest (27), double chest (54) backing slots, excluding player slots");
          }
          System.out.println("RFB_ACTUAL_SRG_MC_TEST_PASS MUI2 decoded synthetic local PacketBuffer; four BQ real task progress implementations");
        }
      }
      System.out.println("RFB_ACTUAL_BINARY_PRIMITIVES_PASS GT IDs 112/113, BQ map and DBEntry, MUI2 sync caches B="+beforeB+" I="+beforeI);
    } catch(Throwable t) { throw new AssertionError("MUI primitive cache smoke failed",t); }
  }
}

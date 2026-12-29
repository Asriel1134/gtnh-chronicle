package com.cleanroommc.modularui.widgets.slot;
import com.cleanroommc.modularui.value.sync.ItemSlotSH;
public class ModularSlot {private final Object handler;private final int index;public final ItemSlotSH sync=new ItemSlotSH();public ModularSlot(Object h,int i){handler=h;index=i;}public Object getItemHandler(){return handler;}public int getSlotIndex(){return index;}public ItemSlotSH getSyncHandler(){return sync;}}

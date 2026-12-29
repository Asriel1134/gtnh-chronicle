package com.cleanroommc.modularui.screen;
import com.cleanroommc.modularui.value.sync.*;import java.util.*;
public class ModularContainer {
 public final Object p;public Object data;public final List<Object> field_75151_b=new ArrayList<>();public int field_75152_c=9;
 public final ModularSyncManager sync=new ModularSyncManager();
 public ModularContainer(Object p,Object data){this.p=p;this.data=data;}
 public Object getPlayer(){return p;}public Object getGuiData(){return data;}public boolean isClientOnly(){return false;}
 public ModularSyncManager getSyncManager(){return sync;}
}

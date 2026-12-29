package com.cleanroommc.modularui.value.sync;
import java.util.*;
public class PanelSyncManager {public final Map<String,Object> values=new LinkedHashMap<>();public final Map<String,Object> syncHandlers=values;public boolean initialized=true;public boolean isInitialised(){return initialized;}public Object getSyncHandlerFromMapKey(String key){return values.get(key);}}

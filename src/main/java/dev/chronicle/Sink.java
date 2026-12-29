package dev.chronicle;
import java.util.Map;
/** Client thread only. Details must be JSON values and detached from Minecraft state. */
public interface Sink { void emit(String type, Map<String,Object> details); }

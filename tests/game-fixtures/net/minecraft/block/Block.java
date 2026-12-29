package net.minecraft.block;
import java.util.*;
public class Block {
 public static final Reg field_149771_c=new Reg();
 public final String name;
 public Block(String n){name=n;}
 public static class Reg {
  public String func_148750_c(Object o){return ((Block)o).name;}
 }
}

package net.minecraft.item;
public class Item {
 public static final Reg field_150901_e=new Reg();
 public final String name;
 public Item(String n){name=n;}
 public boolean func_77614_k(){return false;}
 public String func_77653_i(Object stack){return name;}
 public static class Reg {
  public String func_148750_c(Object o){return ((Item)o).name;}
 }
}

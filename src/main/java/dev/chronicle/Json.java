package dev.chronicle;
import java.util.*;
/** Small dependency-free JSON writer. Never reflect into game objects. */
final class Json {
  static Map<String,Object> obj(Object... kv){
    Map<String,Object> m=new LinkedHashMap<String,Object>();
    for(int i=0;i+1<kv.length;i+=2){m.put((String)kv[i],kv[i+1]);} return m;
  }
  static String encode(Object o){StringBuilder b=new StringBuilder(320);write(b,o,Integer.MAX_VALUE);return b.toString();}
  static String encodeLimited(Object o,int max){
    StringBuilder b=new StringBuilder(320);try{write(b,o,max);return b.length()<=max?b.toString():null;}
    catch(SizeLimit tooLarge){return null;}
  }
  private static final class SizeLimit extends RuntimeException {
    private static final long serialVersionUID=1L;
    @Override public synchronized Throwable fillInStackTrace(){return this;}
  }
  private static void write(StringBuilder b,Object o,int max){
    if(b.length()>max)throw new SizeLimit();
    if(o==null){b.append("null");return;}
    if(o instanceof String){b.append('"');String s=(String)o;
      for(int i=0;i<s.length();i++){if((i&255)==0 && b.length()>max)throw new SizeLimit();char c=s.charAt(i);
        if(c=='"' || c=='\\'){b.append('\\').append(c);}
        else if(c<32 || Character.isSurrogate(c)) {b.append("\\u");for(int j=12;j>=0;j-=4)b.append("0123456789abcdef".charAt((c>>j)&15));}
        else b.append(c);
      }b.append('"');return;
    }
    if(o instanceof Number){double n=((Number)o).doubleValue(); b.append(Double.isNaN(n)||Double.isInfinite(n)?"null":o.toString());return;}
    if(o instanceof Boolean){b.append(o.toString());return;}
    if(o instanceof Map){b.append('{');boolean first=true;for(Object en:((Map<?,?>)o).entrySet()){
      Map.Entry<?,?> e=(Map.Entry<?,?>)en;if(!(e.getKey() instanceof String))continue;
      if(!first)b.append(',');first=false;write(b,e.getKey(),max);b.append(':');write(b,e.getValue(),max);
    }b.append('}');return;}
    if(o instanceof Iterable){b.append('[');boolean first=true;for(Object value:(Iterable<?>)o){if(!first)b.append(',');first=false;write(b,value,max);}b.append(']');return;}
    throw new IllegalArgumentException("Non JSON event value");
  }
}

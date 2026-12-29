package dev.chronicle;
import cpw.mods.fml.common.discovery.asm.ASMModParser;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Run Forge 1614's actual ASM parser against every release class. */
public final class FMLScan {
    public static void main(String[] args) throws Exception {
        int n=0;boolean entry=false;
        try(ZipFile jar=new ZipFile(args[0])){
            for(Enumeration<? extends ZipEntry> e=jar.entries();e.hasMoreElements();){
                ZipEntry z=e.nextElement();
                if(!z.getName().endsWith(".class"))continue;
                try(InputStream s=jar.getInputStream(z)){
                    ASMModParser parser=new ASMModParser(s);
                    parser.validate();
                    n++;
                    if("dev.chronicle.Chronicle".equals(parser.getASMType().getClassName())){
                        String annotations=parser.getAnnotations().toString();
                        if(!annotations.contains("gtnhchronicle"))throw new AssertionError("FML ASM parser did not discover Chronicle modid: "+annotations);
                        entry=true;
                    }
                }
            }
        }
        if(!entry || n<1)throw new AssertionError("No FML entry class");
        System.out.println("ACTUAL_FML_ASM_DISCOVERY_PASS classes="+n);
    }
}

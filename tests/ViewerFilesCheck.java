package dev.chronicle;
import java.nio.file.*;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;

public class ViewerFilesCheck {
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static void eq(Path p,byte[] b)throws Exception{if(!Arrays.equals(Files.readAllBytes(p),b))throw new AssertionError("Wrong bytes "+p.getFileName());}
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]),home=root.resolve("owned");Files.createDirectories(home);
        byte[] first=bytes("generated one"),second=bytes("generated two"),custom=bytes("my unrelated file");
        Path page=home.resolve(ViewerFiles.FILE),receipt=home.resolve(ViewerFiles.RECEIPT);
        ViewerFiles.install(home,first);eq(page,first);
        ViewerFiles.install(home,second);eq(page,second);
        byte[] oldReceipt=Files.readAllBytes(receipt);
        ViewerFiles.install(home,second);eq(page,second);eq(receipt,oldReceipt);
        Files.write(page,custom);
        ViewerFiles.install(home,first);eq(page,custom);eq(receipt,oldReceipt);
        Path alt=home.resolve("Chronicle-Studio-"+Journal.VERSION+".html");eq(alt,first);
        ViewerFiles.install(home,second);eq(alt,first);eq(page,custom);
        Path unowned=root.resolve("unowned");Files.createDirectories(unowned);Files.write(unowned.resolve(ViewerFiles.FILE),custom);
        Files.write(unowned.resolve(ViewerFiles.RECEIPT),custom);
        ViewerFiles.install(unowned,first);eq(unowned.resolve(ViewerFiles.FILE),custom);eq(unowned.resolve(ViewerFiles.RECEIPT),custom);
        Path link=root.resolve("link"),other=root.resolve("target.html");
        Files.createDirectories(link);Files.write(other,custom);
        try{
            Files.createSymbolicLink(link.resolve(ViewerFiles.FILE),other);
            ViewerFiles.install(link,first);eq(other,custom);
            if(!Files.isSymbolicLink(link.resolve(ViewerFiles.FILE)))throw new AssertionError("link replaced");
        }catch(UnsupportedOperationException|AccessDeniedException unavailable){System.out.println("SKIP symbolic-link test: unsupported platform");}
        System.out.println("PASS stable viewer first install, managed digest update, same bytes, user edit conflict, alternate existing, unrelated receipt, symlink preservation.");
    }
}

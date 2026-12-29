package dev.chronicle;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** One writer per live connection. No game or optional-mod objects on the I/O thread. */
final class Journal {
  static final int CAPACITY=1536;
  static final int MAX_ROW_CHARS=122880;
  static final String VERSION="2.2.0";
  static final long MAX_QUEUED_CHARS=6L*1024*1024; // bound retained JSON+CSV independent of event count
  static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
  final String id; final Path folder;final long startNs,startUtc;
  final ArrayBlockingQueue<SessionReport.Entry> queue;
  final SessionReport report=new SessionReport();
  final AtomicLong dropped=new AtomicLong(), queuedChars=new AtomicLong(), droppedMemory=new AtomicLong(); final CountDownLatch done=new CountDownLatch(1);
  final Thread writer; volatile boolean closed=false,failed=false; volatile String failType="";
  private volatile long oversizedCompacted=0; private long nextSeq=0; private long written=0; private String reason=""; private long endUtc;
  Journal(Path root) {this(root,CAPACITY);}
  Journal(Path root,int capacity) {
    startUtc=System.currentTimeMillis();startNs=System.nanoTime();
    id=STAMP.format(Instant.ofEpochMilli(startUtc))+"-"+UUID.randomUUID().toString().substring(0,12);
    folder=root.resolve(id);queue=new ArrayBlockingQueue<SessionReport.Entry>(capacity);
    writer=new Thread(new Runnable(){public void run(){drain();}},"GTNH Chronicle journal");
    writer.setDaemon(true);writer.start();
  }
  synchronized void append(String type,Map<String,Object> data,Map<String,Object> pose,Map<String,Object> replay){
    if(closed||failed)return;
    Map<String,Object> m=Json.obj("v",2,"session",id,"seq",++nextSeq,"type",type,"utc_ms",System.currentTimeMillis(),
      "session_ms",(System.nanoTime()-startNs)/1000000L,"position",pose,"replay",replay,"data",data);
    String line=Json.encodeLimited(m,MAX_ROW_CHARS);
    if(line==null){
      // Do not emit a broken JSON line / silently vanish if a modded server supplies extreme data.
      Map<String,Object> lean=Json.obj("details_truncated",true,"reason","oversize_row","limit_chars",MAX_ROW_CHARS);
      String[] keys={"quest_id","title","count","item","display_name","machine_name","machine_meta_id","block_x","block_y","block_z","block_dim","evidence","attribution"};
      for(String k:keys){Object v=data.get(k);if(v instanceof Number||v instanceof Boolean)lean.put(k,v);
        else if(v instanceof String){String t=(String)v;lean.put(k,t.substring(0,Math.min(180,t.length())));}}
      data=lean; m.put("data",lean); line=Json.encodeLimited(m,MAX_ROW_CHARS);
      if(line==null){m.put("replay",null);m.put("position",null);pose=null;replay=null;line=Json.encode(m);}
      oversizedCompacted++;
    }
    String csv=Cue.row(m,type,data,pose,replay);
    SessionReport.Entry entry=new SessionReport.Entry(line,csv,m,type,data,replay);
    long cost=entry.cost();
    if(queuedChars.addAndGet(cost)>MAX_QUEUED_CHARS){queuedChars.addAndGet(-cost);dropped.incrementAndGet();droppedMemory.incrementAndGet();return;}
    if(!queue.offer(entry)){queuedChars.addAndGet(-cost);dropped.incrementAndGet();}
  }
  synchronized void close(String why){
    if(closed)return;reason=why;endUtc=System.currentTimeMillis();closed=true;
  }
  boolean await(long millis){try{return done.await(millis,TimeUnit.MILLISECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();return false;}}
  private Map<String,Object> manifest(String status){
    return Json.obj("v",2,"recorder","GTNH Chronicle","version",VERSION,"target_pack","GTNH 2.9.3","session",id,
      "started_utc_ms",startUtc,"ended_utc_ms",closed?Long.valueOf(endUtc):null,"state",status,"reason",closed?reason:null,
      "events","events.jsonl","cue_sheet","shots.csv","session_summary","summary.json","written_events",written,"dropped_queue_full",dropped.get(),"dropped_queue_memory_budget",droppedMemory.get(),"oversize_compacted_attempts",oversizedCompacted,
      "scope","local_client_observations","contains_video",false,"failed_type",failed?failType:null);
  }
  private void manifestFile(String status)throws IOException{
    Path temp=folder.resolve("manifest.tmp");Files.write(temp,(Json.encode(manifest(status))+"\n").getBytes(StandardCharsets.UTF_8));
    try{Files.move(temp,folder.resolve("manifest.json"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
    catch(AtomicMoveNotSupportedException e){Files.move(temp,folder.resolve("manifest.json"),StandardCopyOption.REPLACE_EXISTING);}
  }
  private void drain(){
    try{Files.createDirectories(folder.getParent()); Files.createDirectory(folder); ViewerFiles.offer(folder.getParent().getParent()); manifestFile("recording");
      try(BufferedWriter out=Files.newBufferedWriter(folder.resolve("events.jsonl"),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
          BufferedWriter cues=Files.newBufferedWriter(folder.resolve("shots.csv"),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW)){
        cues.write(0xFEFF);cues.write(Cue.HEAD);cues.newLine();
        long last=System.nanoTime(),lastManifest=last;
        while(!closed||!queue.isEmpty()){
          SessionReport.Entry line=queue.poll(200,TimeUnit.MILLISECONDS);if(line!=null){queuedChars.addAndGet(-line.cost());out.write(line.json);out.newLine();written++;report.accept(line);if(line.csv!=null){cues.write(line.csv);cues.newLine();}}
          long now=System.nanoTime();
          if(now-last>=1000000000L){out.flush();cues.flush();last=now;}
          if(now-lastManifest>=30_000_000_000L){out.flush();cues.flush();manifestFile("recording");lastManifest=now;}
        }
      } Files.write(folder.resolve("summary.json"),(Json.encode(report.finish(id,written,dropped.get(),droppedMemory.get()))+"\n").getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE_NEW); manifestFile("closed");
    }catch(Exception e){failed=true;failType=e.getClass().getSimpleName();try{if(Files.isDirectory(folder))manifestFile("failed");}catch(IOException|SecurityException ignored){} System.err.println("[GTNH Chronicle] Timeline write failed: "+failType+". Check disk space/permissions.");}
    finally{done.countDown();}
  }
}

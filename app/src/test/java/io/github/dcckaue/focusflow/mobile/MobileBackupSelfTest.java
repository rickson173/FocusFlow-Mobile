package io.github.dcckaue.focusflow.mobile;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
public class MobileBackupSelfTest {
    static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
    interface Op{void run()throws Exception;}
    static void fails(Op op)throws Exception{n++;try{op.run();throw new AssertionError("expected exception "+n);}catch(IOException|IllegalArgumentException expected){}}
    static String id(){return UUID.randomUUID().toString();}
    static MobileData.Entity entity(String type,String key,Map<String,String> map){return new MobileData.Entity(type,key,1,id(),MobileData.json(map));}
    static byte[] zip(String manifest,String records,String extra)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(bytes)){
            for(String[] e:new String[][]{{"manifest.json",manifest},{"registros.json",records}}){z.putNextEntry(new ZipEntry(e[0]));z.write(e[1].getBytes(StandardCharsets.UTF_8));z.closeEntry();}
            if(extra!=null){z.putNextEntry(new ZipEntry(extra));z.write(1);z.closeEntry();}
        }return bytes.toByteArray();
    }
    static List<MobileData.Entity> load(Path file,byte[] bytes)throws Exception{Files.write(file,bytes);return MobileDumpCodec.readFile(file.toFile());}
    public static void main(String[] args)throws Exception{
        Path file=Files.createTempFile("ff-dump-test",".zip");
        try{
            String goal=id();Map<String,String> task=MobileData.task("Estudar ☕");task.put("goal",goal);task.put("description","Texto \"data\": e quebra\nlinha");
            var g=entity("GOAL",goal,MobileData.goal("Objetivo",3,LocalDate.of(2026,1,1)));
            var t=entity("TASK",id(),task);
            MobileFocus f=MobileFocus.start(false,25,Instant.parse("2026-01-01T00:00:00Z"),"","","","");
            var active=entity("FOCUS","active",f.fields());
            var history=entity("SESSION",f.interval,f.history());
            List<MobileData.Entity> original=Arrays.asList(t,history,g,active);
            ByteArrayOutputStream output=new ByteArrayOutputStream();MobileDumpCodec.write(output,original);byte[] good=output.toByteArray();
            var restored=load(file,good);check(MobileDumpCodec.sameRecords(original,restored));check(MobileDumpCodec.sameRecords(original,MobileDumpCodec.read(new ByteArrayInputStream(good))));
            var ordered=MobileDumpCodec.restorable(restored);check(ordered.size()==3);check(ordered.get(0).type.equals("GOAL"));check(ordered.stream().noneMatch(e->e.type.equals("FOCUS")));
            fails(()->load(file,Arrays.copyOf(good,good.length-22)));
            fails(()->load(file,Arrays.copyOf(good,good.length/2)));
            fails(()->load(file,new byte[]{1,2,3}));
            String manifest="{\"format\":\"focusflow-mobile-dump\",\"version\":1,\"createdAt\":\"2026-01-01T00:00:00Z\",\"records\":0}";
            check(load(file,zip(manifest,"[]",null)).isEmpty());
            fails(()->load(file,zip(manifest,"[]","../other")));
            fails(()->load(file,zip(manifest.replace("\"records\":0","\"records\":1"),"[]",null)));
            fails(()->load(file,zip(manifest.replace("\"version\":1","\"version\":2"),"[]",null)));
            fails(()->load(file,zip(manifest,"[{}]",null)));
            fails(()->MobileDumpCodec.write(new ByteArrayOutputStream(),Arrays.asList(t)));
            fails(()->MobileDumpCodec.write(new ByteArrayOutputStream(),Arrays.asList(g,g)));
            check(!MobileDumpCodec.sameRecords(original,ordered));
            check(!MobileDumpCodec.sameRecords(original,Arrays.asList(g,history,t,active)));
            byte[] bad=good.clone();
            // Damage a central-directory CRC without touching the valid local record.
            for(int i=0;i<bad.length-20;i++)if(bad[i]==0x50&&bad[i+1]==0x4b&&bad[i+2]==1&&bad[i+3]==2){bad[i+16]^=1;break;}
            fails(()->load(file,bad));
            // Compressed archive copy is bounded before decoding.
            InputStream huge=new InputStream(){long remaining=32L*1024*1024+1;public int read(){return remaining-- > 0?0:-1;}public int read(byte[] b,int o,int len){if(remaining<=0)return -1;int n=(int)Math.min(remaining,len);remaining-=n;return n;}};
            fails(()->MobileDumpCodec.copyBounded(huge,new OutputStream(){public void write(int b){}public void write(byte[] b,int o,int len){}}));
            check(MobileSyncRetry.next(100,false,100)==1000);check(MobileSyncRetry.next(1000,false,100)==2000);check(MobileSyncRetry.next(16000,false,100)==30000);check(MobileSyncRetry.next(Long.MAX_VALUE,false,100)==30000);check(MobileSyncRetry.next(30000,true,100)==100);check(MobileSyncRetry.next(30000,true,250)==250);
            var D=MobileSyncOverview.data(true,false,true,false,false,0,false,1,true,2,0);check(D==MobileSyncOverview.Data.INCOMING);
            check(MobileSyncOverview.data(true,false,true,false,false,0,false,1,true,0,2)==MobileSyncOverview.Data.REVIEW);
            check(MobileSyncOverview.data(true,false,true,false,false,1,false,1,true,2,2)==MobileSyncOverview.Data.CONFLICT);
            check(MobileSyncOverview.data(true,false,true,false,false,0,false,1,true,0,0)==MobileSyncOverview.Data.VERIFIED);
        }finally{Files.deleteIfExists(file);}
        System.out.println("MobileBackup: "+n+" checks OK");
    }
}

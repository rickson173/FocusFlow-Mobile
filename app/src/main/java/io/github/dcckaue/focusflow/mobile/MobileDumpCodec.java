package io.github.dcckaue.focusflow.mobile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.zip.*;

/** Portable v1 dump codec. No Android dependencies. */
final class MobileDumpCodec {
    private MobileDumpCodec(){}
    static void write(OutputStream destination,List<MobileData.Entity> rows)throws IOException{
        List<MobileData.Entity> active=new ArrayList<>();for(var e:rows)if(!e.deleted())active.add(e);
        try{restorable(active);}catch(RuntimeException ex){throw new IOException("Registros não podem ser restaurados",ex);}
        try(ZipOutputStream zip=new ZipOutputStream(destination)){
            int count=0;for(var e:rows)if(!e.deleted())count++;
            zip.putNextEntry(new ZipEntry("manifest.json"));emit(zip,"{\"format\":\"focusflow-mobile-dump\",\"version\":1,\"createdAt\":\""+Instant.now()+"\",\"records\":"+count+"}");zip.closeEntry();
            zip.putNextEntry(new ZipEntry("registros.json"));emit(zip,"[\n");boolean first=true;
            for(var e:rows){if(e.deleted())continue;MobileData.validate(e.type,e.fields);if(!first)emit(zip,",\n");first=false;
                Map<String,String> fields=new TreeMap<>();fields.put("type",e.type);fields.put("id",e.id);fields.put("version",Long.toString(e.version));fields.put("eventId",e.eventId);
                String header=MobileData.json(fields);emit(zip,header.substring(0,header.length()-1)+",\"data\":"+e.payload+"}");}
            emit(zip,"\n]\n");zip.closeEntry();
        }
    }
    private static final int MAX_BYTES=32*1024*1024, MAX_RECORDS=100000;
    /** Read only the two files produced by version 1. Nothing is extracted to disk. */
    static List<MobileData.Entity> read(InputStream source)throws IOException{
        Map<String,String> entries=new HashMap<>();int total=0;
        // Bound compressed input as well as expanded content.
        InputStream limited=new FilterInputStream(source){long used;private void add(long n)throws IOException{if(n>0&&(used+=n)>MAX_BYTES)throw new IOException("Dump muito grande");}public int read()throws IOException{int b=super.read();if(b!=-1)add(1);return b;}public int read(byte[] b,int o,int l)throws IOException{int n=super.read(b,o,l);add(n);return n;}};
        try(ZipInputStream zip=new ZipInputStream(limited)){
            for(ZipEntry entry;(entry=zip.getNextEntry())!=null;){
                String name=entry.getName();if(entry.isDirectory()||(!name.equals("manifest.json")&&!name.equals("registros.json"))||entries.containsKey(name))throw new IOException("Arquivo inesperado no Dump");
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];
                for(int n;(n=zip.read(buf))!=-1;){if(n>MAX_BYTES-total||name.equals("manifest.json")&&out.size()+n>4096)throw new IOException("Dump muito grande");total+=n;out.write(buf,0,n);}
                String value=StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();entries.put(name,value);zip.closeEntry();
            }
        }
        return parse(entries);
    }
    private static List<MobileData.Entity> parse(Map<String,String> entries)throws IOException{
        if(entries.size()!=2)throw new IOException("Dump incompleto");
        try{
            // The original exporter writes this fixed manifest with a numeric count.
            String manifest=entries.get("manifest.json");String prefix="{\"format\":\"focusflow-mobile-dump\",\"version\":1,\"createdAt\":\"",separator="\",\"records\":";
            if(!manifest.startsWith(prefix)||!manifest.endsWith("}"))throw new IllegalArgumentException();int end=manifest.indexOf(separator,prefix.length());if(end<0)throw new IllegalArgumentException();Instant.parse(manifest.substring(prefix.length(),end));int count=Integer.parseInt(manifest.substring(end+separator.length(),manifest.length()-1));if(count<0||count>MAX_RECORDS)throw new IllegalArgumentException();
            String data=entries.get("registros.json");int pos=space(data,0);if(pos>=data.length()||data.charAt(pos++)!='[')throw new IllegalArgumentException();List<MobileData.Entity> rows=new ArrayList<>();pos=space(data,pos);
            if(pos<data.length()&&data.charAt(pos)!=']')while(true){
                if(rows.size()>=count||pos>=data.length()||data.charAt(pos)!='{')throw new IllegalArgumentException();int stop=objectEnd(data,pos);String row=data.substring(pos,stop);int split=row.indexOf(",\"data\":");if(split<0)throw new IllegalArgumentException();
                Map<String,String> header=MobileData.decode(row.substring(0,split)+"}");if(!header.keySet().equals(new HashSet<>(Arrays.asList("type","id","eventId","version"))))throw new IllegalArgumentException();String payload=row.substring(split+8,row.length()-1);long version=Long.parseLong(header.get("version"));rows.add(new MobileData.Entity(header.get("type"),header.get("id"),version,header.get("eventId"),payload));
                pos=space(data,stop);if(pos>=data.length())throw new IllegalArgumentException();if(data.charAt(pos)==']')break;if(data.charAt(pos++)!=',')throw new IllegalArgumentException();pos=space(data,pos);
            }
            if(pos>=data.length()||data.charAt(pos++)!=']'||space(data,pos)!=data.length()||rows.size()!=count)throw new IllegalArgumentException();restorable(rows);return Collections.unmodifiableList(rows);
        }catch(RuntimeException ex){throw new IOException("Dump inválido ou incompatível",ex);}
    }
    private static int space(String s,int p){while(p<s.length()&&Character.isWhitespace(s.charAt(p)))p++;return p;}
    private static int objectEnd(String s,int p){int depth=0;boolean quoted=false,escaped=false;for(int i=p;i<s.length();i++){char c=s.charAt(i);if(quoted){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='"')quoted=false;}else if(c=='"')quoted=true;else if(c=='{'){if(++depth>2)throw new IllegalArgumentException();}else if(c=='}'&&--depth==0)return i+1;}throw new IllegalArgumentException();}
    private static void uuid(String id){if(!UUID.fromString(id).toString().equals(id))throw new IllegalArgumentException("Identificador inválido");}
    /** Validate before starting the DB transaction. Keep historical references to deleted records. */
    static List<MobileData.Entity> restorable(List<MobileData.Entity> rows){
        if(rows.size()>MAX_RECORDS)throw new IllegalArgumentException("Muitos registros");Set<String> keys=new HashSet<>(),events=new HashSet<>(),goals=new HashSet<>();List<MobileData.Entity> ordered=new ArrayList<>();
        for(var e:rows){if(e.deleted()||e.version<1||e.payload.length()>1000000||!keys.add(e.type+":"+e.id)||!events.add(e.eventId))throw new IllegalArgumentException("Registro inválido ou duplicado");uuid(e.eventId);MobileData.validate(e.type,e.fields);
            if(e.type.equals(MobileFocus.TYPE)){if(!e.id.equals(MobileFocus.ID))throw new IllegalArgumentException("Foco inválido");continue;}
            if(!MobileMerge.record(e.type))throw new IllegalArgumentException("Tipo inválido");uuid(e.id);if(e.type.equals("GOAL"))goals.add(e.id);ordered.add(e);
        }
        for(var e:ordered)if(e.type.equals("TASK")&&!e.field("goal").isEmpty()&&!goals.contains(e.field("goal")))throw new IllegalArgumentException("Objetivo de tarefa ausente");
        ordered.sort(Comparator.comparingInt((MobileData.Entity e)->e.type.equals("GOAL")?0:e.type.equals("TASK")?1:2).thenComparing(e->e.id));return ordered;
    }
    private static void emit(OutputStream out,String value)throws IOException{out.write(value.getBytes(StandardCharsets.UTF_8));}
    /** Validate the ZIP directory as well as each entry's content and CRC. */
    static List<MobileData.Entity> readFile(File file)throws IOException{
        if(file.length()>MAX_BYTES)throw new IOException("Dump muito grande");
        Map<String,String> values=new HashMap<>();
        try(ZipFile archive=new ZipFile(file)){
            if(archive.size()!=2)throw new IOException("Dump incompleto ou inesperado");
            Enumeration<? extends ZipEntry> entries=archive.entries();long total=0;
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();String name=e.getName();
                if(e.isDirectory()||(!"manifest.json".equals(name)&&!"registros.json".equals(name))||values.containsKey(name)||e.getSize()<0||e.getSize()>MAX_BYTES||e.getCrc()<0)throw new IOException("Arquivo inesperado no Dump");
                int limit=name.equals("manifest.json")?4096:MAX_BYTES;
                if(e.getSize()>limit||e.getSize()>MAX_BYTES-total)throw new IOException("Dump muito grande");
                ByteArrayOutputStream out=new ByteArrayOutputStream();CRC32 crc=new CRC32();byte[] buf=new byte[8192];
                try(InputStream in=archive.getInputStream(e)){
                    for(int n;(n=in.read(buf))!=-1;){if(n>limit-out.size()||n>MAX_BYTES-total)throw new IOException("Dump muito grande");total+=n;crc.update(buf,0,n);out.write(buf,0,n);}
                }
                if(out.size()!=e.getSize()||crc.getValue()!=e.getCrc())throw new IOException("Dump corrompido");
                String value=StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();
                values.put(name,value);
            }
        }
        return parse(values);
    }
    /** Copy an externally selected file into bounded app-private staging. */
    static void copyBounded(InputStream in,OutputStream out)throws IOException{
        byte[] buffer=new byte[8192];long size=0;
        for(int n;(n=in.read(buffer))!=-1;){if(n==0)continue;if((size+=n)>MAX_BYTES)throw new IOException("Dump muito grande");out.write(buffer,0,n);}
    }
    static boolean sameRecords(List<MobileData.Entity> a,List<MobileData.Entity> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++){var x=a.get(i);var y=b.get(i);if(!x.type.equals(y.type)||!x.id.equals(y.id)||x.version!=y.version||!x.eventId.equals(y.eventId)||!Objects.equals(x.payload,y.payload))return false;}
        return true;
    }
}

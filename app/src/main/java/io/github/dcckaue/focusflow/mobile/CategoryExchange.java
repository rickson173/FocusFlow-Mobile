package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Bounded category metadata exchange, independent of task/session event cursors. */
final class CategoryExchange {
    static final int LIMIT=2*1024*1024;
    static final String NONE="Sem categoria";
    private static long revision;
    static synchronized long revision(){return revision;}
    static final class Entry {
        final String id,name,icon,color,to;final boolean translated;
        Entry(String id,String name,String icon,String color,boolean translated,String to){this.id=id;this.name=name;this.icon=icon;this.color=color;this.translated=translated;this.to=to;}
        static Entry alias(String id,String to){return new Entry(id,null,null,null,false,to);}
        public boolean equals(Object o){if(!(o instanceof Entry))return false;Entry e=(Entry)o;return Objects.equals(id,e.id)&&Objects.equals(name,e.name)&&Objects.equals(icon,e.icon)&&Objects.equals(color,e.color)&&translated==e.translated&&Objects.equals(to,e.to);}
        public int hashCode(){return Objects.hash(id,name,icon,color,translated,to);}
    }
    static Map<String,Entry> defaults(){
        Map<String,Entry> m=new TreeMap<>();
        String[][] d={{"Trabalho","briefcase","#60a5fa"},{"Estudo","graduation_cap","#a78bfa"},{"Lazer","gamepad","#4ade80"},{"Filmes e séries","film","#f472b6"},{"Tecnologia","code","#38bdf8"},{"Leitura","book","#fbbf24"},{"Organização","calendar","#818cf8"},{"Bem-estar","heart","#2dd4bf"},{"Finanças","money","#34d399"},{"Criatividade","paint_brush","#fb923c"}};
        for(String[] a:d)m.put(a[0],new Entry(a[0],a[0],a[1],a[2],true,null));return m;
    }
    static Map<String,Entry> read(Path file)throws IOException{
        if(Files.notExists(file))return defaults();
        if(Files.size(file)>LIMIT)throw new IOException("Category catalog too large");
        return decode(Files.readAllBytes(file));
    }
    private static String req(Properties p,String key)throws IOException{String v=p.getProperty(key);if(v==null)throw new IOException("Missing category field");return v;}
    static Map<String,Entry> decode(byte[] bytes)throws IOException{
        if(bytes.length<1||bytes.length>LIMIT)throw new IOException("Invalid category size");
        try{
            Properties p=new Properties();p.load(new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8));
            if(!"1".equals(p.getProperty("schema")))throw new IOException("Category schema unsupported");
            int n=Integer.parseInt(req(p,"count")),a=Integer.parseInt(req(p,"redirects"));
            if(n<0||n>1000||a<0||a>10000)throw new IOException("Invalid category count");
            Map<String,Entry> out=new TreeMap<>();
            for(int i=0;i<n;i++){
                String k="entry."+i+".",id=req(p,k+"id"),flag=req(p,k+"default");
                if(!flag.equals("true")&&!flag.equals("false"))throw new IOException("Invalid default flag");
                Entry e=new Entry(id,req(p,k+"name"),req(p,k+"icon"),req(p,k+"color").toLowerCase(Locale.ROOT),Boolean.parseBoolean(flag),null);
                if(out.putIfAbsent(id,e)!=null)throw new IOException("Duplicate category ID");
            }
            for(int i=0;i<a;i++){String k="redirect."+i+".",id=req(p,k+"id");if(out.putIfAbsent(id,Entry.alias(id,req(p,k+"to")))!=null)throw new IOException("Duplicate redirect");}
            validate(out);return out;
        }catch(RuntimeException e){throw new IOException("Invalid category catalog",e);}
    }
    static String resolve(Map<String,Entry> m,String id)throws IOException{
        Set<String> seen=new HashSet<>();
        while(m.containsKey(id)&&m.get(id).to!=null){if(!seen.add(id))throw new IOException("Category redirect cycle");id=m.get(id).to;}
        return id;
    }
    static void validate(Map<String,Entry> m)throws IOException{
        int n=0,a=0;Set<String> names=new HashSet<>();
        for(Entry e:m.values()){
            if(e.id.trim().isEmpty()||e.id.length()>80||!e.id.equals(e.id.trim())||e.id.equals(NONE)||e.id.equals("@all-categories"))throw new IOException("Invalid category ID");
            if(e.to!=null){a++;String target=resolve(m,e.id);if(!target.equals(NONE)&&(!m.containsKey(target)||m.get(target).to!=null))throw new IOException("Missing redirect target");continue;}
            n++;if(e.name.trim().isEmpty()||e.name.length()>80||!e.icon.matches("[a-z0-9_]{1,80}")||!e.color.matches("#[0-9a-fA-F]{6}")||e.translated&&(!defaults().containsKey(e.id)||!e.name.equals(e.id)))throw new IOException("Invalid category metadata");
            if(!names.add(e.name.toLowerCase(Locale.ROOT)))throw new IOException("Duplicate category name: "+e.name);
        }
        if(n>1000||a>10000)throw new IOException("Category limit");
    }
    static byte[] encode(Map<String,Entry> map)throws IOException{
        validate(map);Properties p=new Properties();p.setProperty("schema","1");int n=0,a=0;
        for(Entry e:new TreeMap<>(map).values()){
            if(e.to!=null){String k="redirect."+(a++)+".";p.setProperty(k+"id",e.id);p.setProperty(k+"to",e.to);}
            else{String k="entry."+(n++)+".";p.setProperty(k+"id",e.id);p.setProperty(k+"name",e.name);p.setProperty(k+"icon",e.icon);p.setProperty(k+"color",e.color);p.setProperty(k+"default",Boolean.toString(e.translated));}
        }
        p.setProperty("count",Integer.toString(n));p.setProperty("redirects",Integer.toString(a));
        ByteArrayOutputStream b=new ByteArrayOutputStream();try(Writer w=new OutputStreamWriter(b,StandardCharsets.UTF_8)){p.store(w,"FocusFlow categories");}
        if(b.size()>LIMIT)throw new IOException("Category limit");return b.toByteArray();
    }
    static final class Conflict extends IOException{Conflict(String message){super(message);}}
    static Map<String,Entry> merge(Map<String,Entry> base,Map<String,Entry> pc,Map<String,Entry> phone)throws IOException{
        Map<String,Entry> out=new TreeMap<>();Set<String> ids=new TreeSet<>(pc.keySet());ids.addAll(phone.keySet());
        List<String> conflicts=new ArrayList<>();
        for(String id:ids){
            Entry a=pc.get(id),b=phone.get(id),old=base.get(id),v;
            // Absence without a redirect is not a deletion. Never discard a category on this basis.
            if(a==null)v=b;else if(b==null||a.equals(b))v=a;else if(a.equals(old))v=b;else if(b.equals(old))v=a;
            else {conflicts.add(id);continue;}out.put(id,v);
        }
        if(!conflicts.isEmpty())throw new Conflict("Conflito de categorias: "+String.join(", ",conflicts.subList(0,Math.min(5,conflicts.size()))));
        try{validate(out);}catch(IOException e){throw new Conflict(e.getMessage());}return out;
    }
    static synchronized byte[] exchange(Path file,byte[] base,byte[] phone)throws IOException{
        Map<String,Entry> pc=read(file),merged=merge(decode(base),pc,decode(phone));
        byte[] bytes=encode(merged);if(!pc.equals(merged))writeCatalog(file,bytes);return bytes;
    }
    static synchronized void writeCatalog(Path file,byte[] bytes)throws IOException{
        decode(bytes); // Validate before writing; retain prior file.
        if(Files.exists(file))atomic(file.resolveSibling(file.getFileName()+".sync-backup"),Files.readAllBytes(file));
        atomic(file,bytes);revision++;
    }
    static void atomic(Path file,byte[] bytes)throws IOException{
        Path parent=file.toAbsolutePath().getParent();Files.createDirectories(parent);Path tmp=Files.createTempFile(parent,"ff-cat-",".tmp");
        try{Files.write(tmp,bytes);try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}
    }
}

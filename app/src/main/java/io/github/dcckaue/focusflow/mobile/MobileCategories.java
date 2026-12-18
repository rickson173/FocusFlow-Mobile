package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Desktop-compatible IDs and metadata. No category writes or sync changes in build 045. */
final class MobileCategories {
    static final String NONE = "Sem categoria";
    static final class Entry {
        final String id, icon, color;
        Entry(String id, String icon, String color) { this.id=id; this.icon=icon; this.color=color; }
    }
    static final class Art {
        final String id, portuguese, path;
        Art(String id, String portuguese, String path) { this.id=id; this.portuguese=portuguese; this.path=path; }
        String label(boolean english) {
            if (!english) return portuguese;
            String name=id.replace('_',' ');
            return Character.toUpperCase(name.charAt(0))+name.substring(1);
        }
    }
    private static final Map<String,Entry> DEFAULTS;
    static {
        Map<String,Entry> m=new LinkedHashMap<>();
        String[][] entries={
            {"Trabalho","briefcase","#60a5fa"},{"Estudo","graduation_cap","#a78bfa"},
            {"Lazer","gamepad","#4ade80"},{"Filmes e séries","film","#f472b6"},
            {"Tecnologia","code","#38bdf8"},{"Leitura","book","#fbbf24"},
            {"Organização","calendar","#818cf8"},{"Bem-estar","heart","#2dd4bf"},
            {"Finanças","money","#34d399"},{"Criatividade","paint_brush","#fb923c"}
        };
        for(String[] a:entries)m.put(a[0],new Entry(a[0],a[1],a[2]));
        DEFAULTS=Collections.unmodifiableMap(m);
    }
    private MobileCategories(){}
    static List<String> defaultIds(){
        List<String> ids=new ArrayList<>();ids.add(NONE);ids.addAll(DEFAULTS.keySet());return ids;
    }
    static Entry get(String id) {
        Entry known=DEFAULTS.get(id);
        // Unknown IDs are deliberately retained, not mapped to a different category.
        return known!=null?known:new Entry(id==null||id.isEmpty()?NONE:id,"tag","#94a3b8");
    }
    static boolean isDefault(String id){return NONE.equals(id)||DEFAULTS.containsKey(id);}
    static Map<String,Art> readArt(InputStream input)throws IOException {
        Map<String,Art> out=new LinkedHashMap<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            for(String line;(line=r.readLine())!=null;){
                String[] a=line.split("\t",3);
                if(a.length!=3||!a[0].matches("[a-z0-9_]+")||a[1].isEmpty()||a[2].trim().isEmpty()||out.containsKey(a[0]))throw new IOException("Invalid category artwork");
                out.put(a[0],new Art(a[0],a[1],a[2]));
            }
        }
        if(out.size()!=200||!out.containsKey("tag"))throw new IOException("Incomplete category artwork");
        for(Entry e:DEFAULTS.values())if(!out.containsKey(e.icon))throw new IOException("Missing default icon: "+e.icon);
        return Collections.unmodifiableMap(out);
    }
    static List<Art> search(Map<String,Art> art,String query){
        String q=normalize(query==null?"":query);
        List<Art> found=new ArrayList<>();
        for(Art a:art.values())if(normalize(a.id.replace('_',' ')+" "+a.portuguese).contains(q))found.add(a);
        return found;
    }
    private static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).trim();}
}

package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Local metadata only. IDs remain compatible with Desktop; task/goal payloads are not rewritten. */
final class MobileCategoryCatalog {
    static final class Item {
        final String id,name,icon,color;
        final boolean translatedDefault;
        Item(String id,String name,String icon,String color,boolean translatedDefault){
            this.id=id;this.name=name;this.icon=icon;this.color=color;this.translatedDefault=translatedDefault;
        }
        MobileCategories.Entry art(){return new MobileCategories.Entry(id,icon,color);}
    }
    private final Path file;
    private final Set<String> iconIds;
    private Map<String,Item> entries=defaults();
    private Map<String,String> redirects=new LinkedHashMap<>();
    private boolean writable=true;
    MobileCategoryCatalog(Path file,Collection<String> iconIds){
        this.file=file;this.iconIds=new HashSet<>(iconIds);
    }
    private static Map<String,Item> defaults(){
        Map<String,Item> out=new LinkedHashMap<>();
        for(String id:MobileCategories.defaultIds())if(!MobileCategories.NONE.equals(id)){
            MobileCategories.Entry e=MobileCategories.get(id);out.put(id,new Item(id,id,e.icon,e.color,true));
        }
        return out;
    }
    boolean writable(){return writable;}
    List<Item> all(){return new ArrayList<>(entries.values());}
    boolean contains(String id){return entries.containsKey(id);}
    // Unknown synced IDs remain exact and display neutral metadata until configured locally.
    String resolve(String id){
        if(id==null||id.isEmpty())return MobileCategories.NONE;
        java.util.Set<String> seen=new java.util.HashSet<>();while(redirects.containsKey(id)&&seen.add(id))id=redirects.get(id);return id;
    }
    Item get(String id){
        id=resolve(id);Item item=entries.get(id);if(item!=null)return item;
        MobileCategories.Entry e=MobileCategories.get(id);
        return new Item(e.id,e.id,e.icon,e.color,MobileCategories.isDefault(e.id));
    }
    void load()throws IOException{
        if(Files.notExists(file))return;
        try{
            Map<String,CategoryExchange.Entry> state=CategoryExchange.read(file);
            Map<String,Item> loaded=new LinkedHashMap<>();Map<String,String> aliases=new LinkedHashMap<>();
            for(CategoryExchange.Entry e:state.values()){
                if(e.to!=null){aliases.put(e.id,e.to);continue;}
                Item item=new Item(e.id,e.name,e.icon,e.color,e.translated);validate(item);loaded.put(item.id,item);
            }
            entries=loaded;redirects=aliases;
        }catch(IOException|RuntimeException ex){writable=false;throw new IOException("Category catalog preserved",ex);}
    }
    private static String required(Properties p,String key)throws IOException{
        String v=p.getProperty(key);if(v==null)throw new IOException("Missing field");return v;
    }
    private void validate(Item e){
        if(e.id.trim().isEmpty()||e.id.length()>80||!e.id.equals(e.id.trim())||MobileCategories.NONE.equals(e.id)||"@all-categories".equals(e.id)
            ||e.name.trim().isEmpty()||e.name.length()>80||!e.color.matches("#[0-9a-fA-F]{6}")||!iconIds.contains(e.icon)
            ||(e.translatedDefault&&(!MobileCategories.isDefault(e.id)||!e.name.equals(e.id))))
            throw new IllegalArgumentException("Invalid category");
    }
    String save(String id,String name,String icon,String color)throws IOException{
        if(!writable)throw new IOException("Read-only category catalog");
        if(id==null)id="cat-"+UUID.randomUUID();
        if(redirects.containsKey(id))throw new IllegalArgumentException("Redirected category");
        name=name.trim();
        for(String reserved:Arrays.asList("Sem categoria","Todas as categorias","No category","All categories","@all-categories"))
            if(reserved.equalsIgnoreCase(name))throw new IllegalArgumentException("Reserved category name");
        Item e=new Item(id,name,icon,color.toLowerCase(Locale.ROOT),MobileCategories.isDefault(id)&&name.equals(id));validate(e);
        for(Item other:entries.values())if(!id.equals(other.id)&&other.name.equalsIgnoreCase(name))throw new IllegalArgumentException("Duplicate category name");
        if(!entries.containsKey(id)&&entries.size()>=1000)throw new IllegalArgumentException("Too many categories");
        Map<String,Item> next=new LinkedHashMap<>(entries);next.put(id,e);persist(next,redirects);return id;
    }
    void remove(String id,boolean linked)throws IOException{
        if(linked||MobileCategories.isDefault(id)||!entries.containsKey(id))throw new IllegalArgumentException("Category cannot be removed");
        Map<String,Item> next=new LinkedHashMap<>(entries);next.remove(id);Map<String,String> aliases=new LinkedHashMap<>(redirects);aliases.put(id,MobileCategories.NONE);persist(next,aliases);
    }
    private void persist(Map<String,Item> next,Map<String,String> aliases)throws IOException{
        if(!writable)throw new IOException("Read-only category catalog");
        Map<String,CategoryExchange.Entry> state=new TreeMap<>();
        for(Item item:next.values())state.put(item.id,new CategoryExchange.Entry(item.id,item.name,item.icon,item.color,item.translatedDefault,null));
        for(var alias:aliases.entrySet())state.put(alias.getKey(),CategoryExchange.Entry.alias(alias.getKey(),alias.getValue()));
        CategoryExchange.atomic(file,CategoryExchange.encode(state));entries=next;redirects=new LinkedHashMap<>(aliases);
    }
}

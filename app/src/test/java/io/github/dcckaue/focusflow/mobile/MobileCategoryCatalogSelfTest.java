package io.github.dcckaue.focusflow.mobile;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
public class MobileCategoryCatalogSelfTest {
    static int n;
    static void check(boolean c){n++;if(!c)throw new AssertionError("check "+n);}
    public static void main(String[] args)throws Exception{
        Set<String> icons=MobileCategories.readArt(new FileInputStream(args[0])).keySet();
        Path dir=Files.createTempDirectory("ff-categories-");Path file=dir.resolve("categories-local.properties");
        MobileCategoryCatalog c=new MobileCategoryCatalog(file,icons);c.load();
        check(c.all().size()==10);check(c.get("Estudo").translatedDefault);
        String id=c.save(null,"Meu projeto","star","#ABCDEF");
        check(id.startsWith("cat-"));check(c.get(id).name.equals("Meu projeto"));check(c.get(id).color.equals("#abcdef"));
        c.save(id,"Projeto renomeado","tag","#a78bfa");
        check(c.get(id).name.equals("Projeto renomeado"));check(c.all().size()==11);
        c.save("Estudo","Estudar","book","#112233");check(!c.get("Estudo").translatedDefault);
        String foreign="cat-"+UUID.randomUUID();c.save(foreign,"Importada","tag","#334455");check(c.get(foreign).id.equals(foreign));
        MobileCategoryCatalog restored=new MobileCategoryCatalog(file,icons);restored.load();
        check(restored.get(id).name.equals("Projeto renomeado"));
        java.time.LocalDate today=java.time.LocalDate.of(2026,12,18);
        Map<String,String> task=MobilePlanning.task(null,"Tarefa","",id,"",today,"NORMAL");
        MobileData.Entity entity=new MobileData.Entity(MobileData.TASK,UUID.randomUUID().toString(),1,UUID.randomUUID().toString(),MobileData.json(task));
        check(MobilePlanning.tasks(Collections.singletonList(entity),"projeto renomeado",0,"","",null,today,key->restored.get(key).name).size()==1);
        check(entity.field("category").equals(id));check(restored.get("Estudo").icon.equals("book"));
        try{restored.save(null,"projeto renomeado","tag","#ffffff");throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        try{restored.save(null,"Sem categoria","tag","#ffffff");throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        try{restored.save(null,"Teste","invalid","#ffffff");throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        try{restored.remove(id,true);throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        try{restored.remove("Estudo",false);throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        restored.remove(id,false);check(!restored.contains(id));check(restored.resolve(id).equals(MobileCategories.NONE));
        Files.writeString(file,"broken",StandardCharsets.UTF_8);
        MobileCategoryCatalog broken=new MobileCategoryCatalog(file,icons);
        try{broken.load();throw new AssertionError();}catch(IOException expected){n++;}
        check(!broken.writable());try{broken.save(null,"X","tag","#ffffff");throw new AssertionError();}catch(IOException expected){n++;}
        check(Files.readString(file).equals("broken"));
        Files.delete(file);Files.delete(dir);
        System.out.println("MobileCategoryCatalog: "+n+" checks OK");
    }
}

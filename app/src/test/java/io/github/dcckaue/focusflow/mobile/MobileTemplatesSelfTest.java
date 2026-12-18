package io.github.dcckaue.focusflow.mobile;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

public final class MobileTemplatesSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    public static void main(String[] args)throws Exception{
        Path file=Files.createTempDirectory("ff-models-").resolve("models.properties");
        MobileTemplates store=new MobileTemplates(file);
        Function<String,String> identity=Function.identity();
        check(store.load().isEmpty());
        check(MobileTemplates.BUILTINS.size()==90);
        Set<String> ids=new HashSet<>(),cats=new HashSet<>();
        for(MobileTemplates.Template t:MobileTemplates.BUILTINS){
            check(ids.add(t.id)&&!t.personal&&!t.title(true).isBlank()&&!t.description(true).isBlank()&&t.title.length()<=120);
            cats.add(t.category);
        }
        check(cats.size()==10);
        check(MobileTemplates.search(store.load(),false,"","anotacoes",identity,identity).size()>0);
        check(MobileTemplates.search(store.load(),false,"Tecnologia","fix a bug",identity,identity).size()==1);
        check(MobileTemplates.search(store.load(),true,"","",identity,identity).isEmpty());
        String cat="cat-"+UUID.randomUUID(),newCat="cat-"+UUID.randomUUID();
        check(store.add(" Meu modelo ",cat,"Descrição\nLinha 2","ALTA"));
        check(!store.add("Meu modelo",cat,"Descrição\nLinha 2","ALTA"));
        List<MobileTemplates.Template> saved=new MobileTemplates(file).load();
        check(saved.size()==1&&saved.get(0).personal&&saved.get(0).title(true).equals("Meu modelo"));
        check(saved.get(0).description(true).equals("Descrição\nLinha 2")&&saved.get(0).priority.equals("ALTA"));
        Function<String,String> redirect=id->id.equals(cat)?newCat:id;
        check(MobileTemplates.search(saved,true,newCat,"descricao",redirect,identity).size()==1);
        check(MobileTemplates.search(saved,true,"","nome renomeado",redirect,id->id.equals(cat)?"Nome renomeado":id).size()==1);
        LocalDate date=LocalDate.of(2027,1,4);
        MobileTaskDraft draft=new MobileTaskDraft(null,date);String goal=UUID.randomUUID().toString();draft.goal=goal;
        draft.applyTemplate(saved.get(0),true,redirect);
        check(draft.due.equals(date)&&draft.goal.equals(goal)&&draft.category.equals(newCat)&&draft.priority.equals("ALTA"));
        check(draft.fields().get("done").equals("false")&&draft.title.equals("Meu modelo"));
        draft.applyTemplate(MobileTemplates.BUILTINS.get(0),true,identity);
        check(draft.title.equals("Review notes")&&draft.due.equals(date)&&draft.goal.equals(goal));
        check(store.remove(saved.get(0).id)&&store.load().isEmpty());
        check(!store.remove("builtin-1")&&MobileTemplates.BUILTINS.size()==90);
        try{store.add("",cat,"","NORMAL");throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        Files.writeString(file,"format=999\ncount=1\n");
        byte[] invalid=Files.readAllBytes(file);
        try{store.add("Do not replace",cat,"","NORMAL");throw new AssertionError();}catch(java.io.IOException expected){n++;}
        check(Arrays.equals(invalid,Files.readAllBytes(file)));
        System.out.println("MobileTemplates: "+n+" checks OK");
    }
}

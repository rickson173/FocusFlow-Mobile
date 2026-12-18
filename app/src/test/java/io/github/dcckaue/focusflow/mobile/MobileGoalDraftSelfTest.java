package io.github.dcckaue.focusflow.mobile;
import java.time.LocalDate;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

public final class MobileGoalDraftSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity entity(String type,Map<String,String> fields){return new MobileData.Entity(type,UUID.randomUUID().toString(),1,UUID.randomUUID().toString(),MobileData.json(fields));}
    public static void main(String[] args)throws Exception{
        LocalDate now=LocalDate.of(2027,1,4),past=now.minusDays(30);
        MobileGoalDraft d=new MobileGoalDraft(null);
        check(!d.changed()&&d.target()==15&&!d.validName()&&d.period.equals("WEEKLY"));
        d.amount="200";check(d.step(1)==200);d.amount="1";check(d.step(-1)==1);d.amount="";check(!d.validTarget()&&d.step(1)==2);
        d.name="My goal";d.amount="0";check(!d.validTarget());d.amount="201";check(!d.validTarget());
        d.amount="15";check(d.changed()&&d.fields(now).get("revisions").equals(now+",15,WEEKLY"));
        Map<String,String> orig=MobilePlanning.goal(null,"Estudar inglês"," descrição ","Estudo",5,"WEEKLY",past);
        orig.put("archived","true");orig.put("description","x".repeat(2001));orig.put("name","x".repeat(140));orig.put("category","cat-"+UUID.randomUUID());
        MobileData.Entity old=entity(MobileData.GOAL,orig);MobileGoalDraft edit=new MobileGoalDraft(old);
        check(!edit.changed()&&edit.fields(now).equals(orig));edit.amount="9";edit.period="MONTHLY";
        Map<String,String> revised=edit.fields(now);
        check(revised.get("archived").equals("true")&&revised.get("category").equals(orig.get("category"))&&revised.get("description").equals(orig.get("description")));
        check(revised.get("revisions").equals(past+",5,WEEKLY;"+now+",9,MONTHLY"));
        MobileGoalDraft newRevision=new MobileGoalDraft(entity(MobileData.GOAL,revised));newRevision.amount="10";
        check(newRevision.fields(now).get("revisions").equals(past+",5,WEEKLY;"+now+",10,MONTHLY"));
        MobileData.Entity goal=entity(MobileData.GOAL,MobilePlanning.goal(null,"Inglês","Vocabulário","Estudo",5,"WEEKLY",past));
        List<MobileData.Entity> rows=Arrays.asList(old,goal,entity(MobileData.TASK,MobileData.task("Inglês")),entity(MobileData.GOAL,null));
        check(MobileGoalDraft.filter(rows,"ingles","Estudo",Function.identity(),Function.identity()).equals(Collections.singletonList(goal)));
        check(MobileGoalDraft.filter(rows,"","estudo",Function.identity(),Function.identity()).size()==1);
        check(MobileGoalDraft.filter(rows,"","",Function.identity(),Function.identity()).size()==2);
        check(MobileTemplates.GOALS.size()==74);
        Set<String> ids=new HashSet<>();
        for(MobileTemplates.Template t:MobileTemplates.GOALS)check(ids.add(t.id)&&t.target>=1&&t.target<=200&&Arrays.asList(MobilePlanning.PERIODS).contains(t.period)&&!t.title(true).isBlank());
        MobileTemplates.Template model=MobileTemplates.GOALS.get(0);d.applyTemplate(model,true,Function.identity());
        check(d.name.equals("Study English")&&d.target()==15&&d.period.equals("WEEKLY"));
        check(MobileTemplates.search(Collections.emptyList(),false,"Estudo","study english",Function.identity(),Function.identity(),true).size()==1);
        Path dir=Files.createTempDirectory("ff-goal-models");MobileTemplates store=new MobileTemplates(dir.resolve("goals.properties"),true);
        check(store.addGoal("Personal","Estudo","Descrição",9,"DAILY"));check(!store.addGoal("Personal","Estudo","Descrição",9,"DAILY"));check(store.addGoal("Personal","Estudo","Descrição",10,"DAILY"));
        List<MobileTemplates.Template> saved=store.load();check(saved.size()==2&&saved.get(0).target==9&&saved.get(1).target==10&&saved.get(0).period.equals("DAILY"));
        check(store.remove(saved.get(0).id)&&store.load().size()==1);
        check(new MobileTemplates(dir.resolve("tasks.properties")).load().isEmpty());
        try{store.addGoal("Bad","Estudo","",0,"DAILY");throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        try{d.applyTemplate(MobileTemplates.BUILTINS.get(0),false,Function.identity());throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        System.out.println("MobileGoalDraft: "+n+" checks OK");
    }
}

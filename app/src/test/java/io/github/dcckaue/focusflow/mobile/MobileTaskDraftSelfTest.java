package io.github.dcckaue.focusflow.mobile;
import java.time.LocalDate;
import java.util.*;

public final class MobileTaskDraftSelfTest {
    static int n;
    static void check(boolean value){if(!value)throw new AssertionError("Check "+(++n));n++;}
    static MobileData.Entity entity(String type,Map<String,String> fields){
        return new MobileData.Entity(type,UUID.randomUUID().toString(),1,UUID.randomUUID().toString(),MobileData.json(fields));
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,18);
        MobileTaskDraft d=new MobileTaskDraft(null,today);
        check(!d.changed()&&!d.validTitle()&&d.due.equals(today)&&"NORMAL".equals(d.priority));
        d.title="  Test task  ";d.description=" detail ";d.priority="ALTA";
        check(d.validTitle()&&d.changed());
        Map<String,String> fields=d.fields();
        check(fields.get("title").equals("Test task")&&fields.get("description").equals("detail"));
        check(fields.get("due").equals(today.toString())&&fields.get("done").equals("false")&&fields.get("priority").equals("ALTA"));
        d.due=null;check(d.fields().get("due").isEmpty());
        d.title=" ";check(!d.validTitle());
        d.title="x".repeat(121);check(!d.validTitle());
        d.title="ok";d.description="x".repeat(2001);check(!d.validDescription());
        fields.put("done","true");fields.put("goal",UUID.randomUUID().toString());
        fields.put("category","cat-"+UUID.randomUUID());fields.put("title","x".repeat(150));fields.put("description"," ".repeat(2001));
        MobileData.Entity old=entity(MobileData.TASK,fields);
        MobileTaskDraft edit=new MobileTaskDraft(old,today.plusDays(10));
        check(!edit.changed()&&edit.validTitle()&&edit.validDescription());
        check(edit.fields().equals(old.fields));
        edit.due=today.plusDays(1);edit.priority="BAIXA";
        Map<String,String> edited=edit.fields();
        check(edit.changed()&&edited.get("done").equals("true")&&edited.get("goal").equals(old.field("goal")));
        check(edited.get("category").equals(old.field("category"))&&edited.get("description").equals(old.field("description")));
        edit.title="y".repeat(150);check(!edit.validTitle());
        edit.title=old.field("title");edit.description="x".repeat(2001);check(!edit.validDescription());
        MobileData.Entity active=entity(MobileData.GOAL,MobileData.goal("Active",2,today));
        Map<String,String> archive=MobileData.goal("Archived",3,today);archive.put("archived","true");
        MobileData.Entity archived=entity(MobileData.GOAL,archive);
        MobileData.Entity deleted=entity(MobileData.GOAL,null);
        List<MobileData.Entity> rows=Arrays.asList(old,archived,deleted,active);
        check(MobileTaskDraft.goalOptions(rows,"").equals(Collections.singletonList(active)));
        check(MobileTaskDraft.goalOptions(rows,archived.id).equals(Arrays.asList(active,archived)));
        check(MobileTaskDraft.goalOptions(rows,deleted.id).equals(Collections.singletonList(active)));
        System.out.println("MobileTaskDraft: "+n+" checks OK");
    }
}

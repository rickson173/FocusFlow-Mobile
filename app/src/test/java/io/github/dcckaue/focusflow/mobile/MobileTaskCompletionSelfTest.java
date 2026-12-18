package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileTaskCompletionSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    private static MobileData.Entity entity(String type,String id,Map<String,String> fields){return new MobileData.Entity(type,id,1,UUID.randomUUID().toString(),MobileData.json(fields));}
    public static void main(String[] args){
        Instant start=Instant.parse("2027-01-08T10:00:00Z");
        String taskId=UUID.randomUUID().toString(),goalId=UUID.randomUUID().toString();
        Map<String,String> fields=MobilePlanning.task(null,"Read","Description","Estudo",goalId,null,"ALTA");
        MobileData.Entity task=entity(MobileData.TASK,taskId,fields);
        MobileFocus f=MobileFocus.start(false,25,start,goalId,taskId,"Goal","Read");
        Instant end=start.plusSeconds(1500);
        MobileData.Entity session=entity(MobileData.SESSION,f.interval,f.history());
        MobileTaskCompletion.Offer offer=MobileTaskCompletion.verify(f,end,session,task);
        check(offer!=null&&offer.matches(f.interval,taskId)&&!MobilePlanning.done(task));
        // Finishing an interval, by itself, does not mutate the task.
        check(!MobilePlanning.done(task)&&!Boolean.parseBoolean(fields.get("done")));
        check(MobileTaskCompletion.verify(f,end.minusSeconds(1),session,task)==null);
        check(MobileTaskCompletion.verify(f,end,null,task)==null);
        check(MobileTaskCompletion.verify(f,end,entity(MobileData.SESSION,UUID.randomUUID().toString(),f.history()),task)==null);
        check(MobileTaskCompletion.verify(f,end,session,entity(MobileData.TASK,UUID.randomUUID().toString(),fields))==null);
        check(MobileTaskCompletion.verify(f,end,session,entity(MobileData.TASK,taskId,null))==null);
        Map<String,String> done=MobileTaskCompletion.confirmedFields(offer,task);
        check("true".equals(done.get("done"))&&!MobilePlanning.done(task));
        Map<String,String> original=new TreeMap<>(done);original.put("done","false");check(original.equals(task.fields));
        check(MobileTaskCompletion.verify(f,end,session,entity(MobileData.TASK,taskId,done))==null);
        MobileFocus rest=MobileFocus.start(true,5,start,"","","","");
        check(MobileTaskCompletion.verify(rest,start.plusSeconds(300),session,task)==null);
        MobileFocus noTask=MobileFocus.start(false,25,start,goalId,"","Goal","");
        check(MobileTaskCompletion.verify(noTask,end,entity(MobileData.SESSION,noTask.interval,noTask.history()),task)==null);
        MobileFocus paused=f.toggle(start.plusSeconds(60));
        check(MobileTaskCompletion.verify(paused,end.plusSeconds(1000),session,task)==null);
        Map<String,String> desktop=new TreeMap<>(f.history());desktop.put("end",end.plusSeconds(2).toString());
        check(MobileTaskCompletion.verify(f,end.plusSeconds(2),entity(MobileData.SESSION,f.interval,desktop),task)!=null);
        desktop.put("task",UUID.randomUUID().toString());
        check(MobileTaskCompletion.verify(f,end.plusSeconds(2),entity(MobileData.SESSION,f.interval,desktop),task)==null);
        try{MobileTaskCompletion.confirmedFields(offer,entity(MobileData.TASK,UUID.randomUUID().toString(),fields));throw new AssertionError("Unlinked task accepted");}catch(IllegalStateException expected){checks++;}
        System.out.println("MobileTaskCompletion: "+checks+" checks OK");
    }
}

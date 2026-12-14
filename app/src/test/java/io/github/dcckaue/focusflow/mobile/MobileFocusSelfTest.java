package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileFocusSelfTest {
    static int count;
    static void check(boolean v){count++;if(!v)throw new AssertionError("Check "+count);}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("Accepted invalid state");}catch(IllegalArgumentException|IllegalStateException expected){count++;}}
    public static void main(String[] args){
        Instant t=Instant.parse("2026-12-13T21:00:00Z");String task=UUID.randomUUID().toString(),goal=UUID.randomUUID().toString(),device=UUID.randomUUID().toString();
        MobileFocus f=MobileFocus.start(false,25,t,goal,task,"Java","Estudar");check(f.remainingAt(t)==1500000);check(f.remainingAt(t.plusSeconds(5))==1495000);check(f.remainingAt(t.minusSeconds(5))==1500000);check(f.remainingAt(t.plusSeconds(10),-5000)==1495000);check(MobileFocus.action(null,f).equals("START"));
        MobileFocus paused=f.toggle(t.plusSeconds(600));check(!paused.running());check(paused.remainingAt(t.plusSeconds(3000))==900000);check(MobileFocus.action(f,paused).equals("PAUSE"));
        MobileFocus resume=paused.toggle(t.plusSeconds(1200));check(resume.running());check(resume.remainingAt(t.plusSeconds(2100))==0);check(resume.deadline().equals(t.plusSeconds(2100)));check(MobileFocus.action(paused,resume).equals("RESUME"));
        check(MobileFocus.from(MobileData.decode(MobileData.json(resume.fields()))).fields().equals(resume.fields()));check(resume.history().get("end").equals(t.plusSeconds(2100).toString()));check(resume.history().get("start").equals(t.toString()));check(resume.history().get("task").equals(task));MobileData.validate(MobileData.SESSION,resume.history());MobileData.validate(MobileFocus.TYPE,resume.fields());
        MobileData.Event start=new MobileData.Event(device,1,"FOCUS","active",null,MobileData.json(f.fields()),t,"START");MobileData.Entity h=new MobileData.Entity("FOCUS","active",1,start.id,start.after);MobileData.Event p=new MobileData.Event(device,2,"FOCUS","active",h,MobileData.json(paused.fields()),paused.observed,"PAUSE");check(p.parent.equals(start.id)&&p.version==2&&p.action.equals("PAUSE"));MobileData.Entity head=new MobileData.Entity("FOCUS","active",2,p.id,p.after);MobileData.Event finish=new MobileData.Event(device,3,"FOCUS","active",head,null,t.plusSeconds(2100),"FINISH");check(finish.after==null&&finish.action.equals("FINISH"));MobileData.Entity tomb=new MobileData.Entity("FOCUS","active",3,finish.id,null);MobileData.Event next=new MobileData.Event(device,4,"FOCUS","active",tomb,MobileData.json(f.fields()),t,"START");check(next.base==3&&next.parent.equals(finish.id));
        MobileFocus rest=MobileFocus.start(true,5,t,goal,task,"x","y");check(rest.rest()&&rest.fields().size()==7&&rest.goal.isEmpty());rejects(rest::history);rejects(()->MobileFocus.start(true,61,t,"","","",""));rejects(()->MobileFocus.start(false,181,t,"","","",""));rejects(()->f.toggle(t.plusSeconds(1500)));rejects(()->MobileFocus.action(f,rest));check(MobileFocus.display(1001).equals("00:02"));check(MobileFocus.display(0).equals("00:00"));check(MobileFocus.display(10800000).equals("180:00"));
        MobileData.Entity session=new MobileData.Entity("SESSION",resume.interval,1,UUID.randomUUID().toString(),MobileData.json(resume.history()));MobileData.Dashboard d=new MobileData.Dashboard(Arrays.asList(session,h),LocalDate.of(2026,12,13),ZoneId.of("UTC"));check(d.pomodoros==1&&d.minutes==25);check(new MobileData.Dashboard(Collections.singletonList(h),LocalDate.of(2026,12,13),ZoneId.of("UTC")).pomodoros==0);
        System.out.println("MobileFocus: "+count+" checks OK");
    }
}

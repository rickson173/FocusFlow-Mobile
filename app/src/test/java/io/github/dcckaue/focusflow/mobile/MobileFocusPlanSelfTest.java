package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileFocusPlanSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity goal(String title,boolean archived){return MobileDashboardSnapshotSelfTest.goal(title,LocalDate.of(2026,12,1),archived);}
    static MobileData.Entity task(String title,String goal,LocalDate due,boolean done){
        Map<String,String> m=MobilePlanning.task(null,title,"","Estudo",goal,due,"NORMAL");m.put("done",Boolean.toString(done));return MobileDashboardSnapshotSelfTest.entity(MobileData.TASK,m);
    }
    static void reject(Runnable r){try{r.run();throw new AssertionError("Accepted invalid plan");}catch(IllegalStateException|IllegalArgumentException expected){n++;}}
    public static void main(String[] args){
        LocalDate d=LocalDate.of(2026,12,18);Instant t=Instant.parse("2026-12-18T12:00:00Z");
        MobileData.Entity g=goal("Álgebra",false),g2=goal("Zen",false),archive=goal("Archived",true);
        MobileData.Entity a=task("Alpha",g.id,d,false),b=task("Beta",g.id,d.minusDays(1),false),c=task("Undated",g.id,null,false),done=task("Done",g.id,d,true),other=task("Other",g2.id,d,false),unlinked=task("Free","",d,false),archived=task("Archived",archive.id,d,false);
        List<MobileData.Entity> rows=new ArrayList<>(Arrays.asList(g2,g,archive,a,b,c,done,other,unlinked,archived,MobileDashboardSnapshotSelfTest.entity(MobileData.TASK,null)));
        List<MobileData.Entity> selectable=MobileFocusPlan.selectableTasks(rows);
        check(selectable.size()==5&&selectable.containsAll(Arrays.asList(a,b,c,other,unlinked)));
        check(!selectable.contains(done)&&!selectable.contains(archived));
        check(selectable.get(0)==b&&selectable.get(selectable.size()-1)==c);
        for(MobileData.Entity available:selectable)check(MobileFocusPlan.forTask(rows,available.id).task==available);
        check(MobileFocusPlan.selectableTasks(Collections.emptyList()).isEmpty());
        MobileFocusPlan p=new MobileFocusPlan(rows,g.id,a.id);
        check(p.valid()&&p.goal==g&&p.task==a);
        check(p.goals.equals(Arrays.asList(g,g2))&&p.tasks.equals(Arrays.asList(b,a,c)));
        check(new MobileFocusPlan(rows,"","").valid());
        check(new MobileFocusPlan(rows,"",unlinked.id).valid());
        check(!new MobileFocusPlan(rows,g.id,other.id).valid());
        check(!new MobileFocusPlan(rows,g.id,done.id).valid());
        check(!new MobileFocusPlan(rows,archive.id,archived.id).valid());
        check(!new MobileFocusPlan(rows,"bad","").goalValid);
        check(!new MobileFocusPlan(rows,g.id,"bad").taskValid);
        MobileFocus f=MobileFocusPlan.start(false,25,t,p);
        check(f.minutes==25&&f.task.equals(a.id)&&f.goal.equals(g.id)&&f.taskName.equals("Alpha")&&f.goalName.equals("Álgebra"));
        MobileData.validate(MobileFocus.TYPE,f.fields());
        MobileFocus rest=MobileFocusPlan.start(true,5,t,new MobileFocusPlan(rows,archive.id,archived.id));
        check(rest.rest()&&rest.goal.isEmpty()&&rest.task.isEmpty());
        reject(()->MobileFocusPlan.start(false,25,t,new MobileFocusPlan(rows,g.id,other.id)));
        reject(()->MobileFocusPlan.start(false,181,t,p));
        reject(()->MobileFocusPlan.start(true,61,t,p));
        check(MobileFocusPlan.effectiveMinutes(false,0,50)==50&&MobileFocusPlan.effectiveMinutes(false,25,50)==25);
        check(MobileFocusPlan.effectiveMinutes(true,90,10)==10&&MobileFocusPlan.effectiveMinutes(true,0,0)==1&&MobileFocusPlan.effectiveMinutes(false,0,300)==180);
        MobileFocusPlan.Display ready=new MobileFocusPlan.Display(null,false,50,t);
        check(ready.state==MobileFocusPlan.State.READY&&ready.percent()==0&&ready.elapsed()==0&&!ready.controlsEnabled());
        MobileFocusPlan.Display running=new MobileFocusPlan.Display(f,true,5,t.plusSeconds(750));
        check(!running.rest&&running.total==1500000&&running.remaining==750000&&running.percent()==50&&running.elapsed()==750000&&running.controlsEnabled());
        MobileFocus paused=f.toggle(t.plusSeconds(750));
        MobileFocusPlan.Display pause=new MobileFocusPlan.Display(paused,false,25,t.plusSeconds(5000));
        check(pause.state==MobileFocusPlan.State.PAUSED&&pause.remaining==750000&&pause.controlsEnabled());
        MobileFocusPlan.Display wait=new MobileFocusPlan.Display(f,false,25,t.plusSeconds(1500));
        check(wait.state==MobileFocusPlan.State.WAITING&&wait.percent()==100&&!wait.controlsEnabled());
        check(new MobileFocusPlan.Display(f,false,25,t.minusSeconds(30)).percent()==0);
        check(new MobileFocusPlan.Display(rest,false,50,t.plusSeconds(60)).rest);
        MobileFocus restored=MobileFocus.from(MobileData.decode(MobileData.json(paused.fields())));
        check(restored.interval.equals(f.interval)&&new MobileFocusPlan.Display(restored,false,90,t.plusSeconds(6000)).remaining==750000);
        MobileFocus next=restored.toggle(t.plusSeconds(6000));check(next.remainingAt(t.plusSeconds(6750))==0&&next.history().get("minutes").equals("25"));
        // One-tap Play uses the clicked task, not any prior prepared selection.
        MobileFocusPlan direct=MobileFocusPlan.forTask(rows,other.id);
        MobileFocus started=MobileFocusPlan.start(false,50,t,direct);
        check(started.running()&&!started.rest()&&started.task.equals(other.id)&&started.goal.equals(g2.id)&&started.minutes==50);
        check(started.taskName.equals("Other")&&started.goalName.equals("Zen")&&started.remainingAt(t)==3000000);
        MobileFocus free=MobileFocusPlan.start(false,25,t,MobileFocusPlan.forTask(rows,unlinked.id));
        check(free.task.equals(unlinked.id)&&free.goal.isEmpty()&&free.running());
        reject(()->MobileFocusPlan.forTask(rows,done.id));
        reject(()->MobileFocusPlan.forTask(rows,archived.id));
        reject(()->MobileFocusPlan.forTask(rows,UUID.randomUUID().toString()));
        rows.remove(a);check(!new MobileFocusPlan(rows,g.id,a.id).valid());reject(()->MobileFocusPlan.forTask(rows,a.id));
        rows.remove(g);check(!new MobileFocusPlan(rows,g.id,"").valid());
        System.out.println("MobileFocusPlan: "+n+" checks OK");
    }
}

package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;

public final class MobileDashboardSnapshotSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity entity(String type,Map<String,String> fields){return new MobileData.Entity(type,UUID.randomUUID().toString(),1,"event",MobileData.json(fields));}
    static MobileData.Entity task(String title,LocalDate due,String priority,boolean done){
        Map<String,String> fields=MobilePlanning.task(null,title,"","Estudo","",due,priority);fields.put("done",Boolean.toString(done));return entity(MobileData.TASK,fields);
    }
    static MobileData.Entity goal(String title,LocalDate date,boolean archived){
        Map<String,String> fields=MobilePlanning.goal(null,title,"","Estudo",3,"WEEKLY",date);fields.put("archived",Boolean.toString(archived));return entity(MobileData.GOAL,fields);
    }
    static MobileData.Entity session(String end,int minutes,String goal){
        Map<String,String> f=new TreeMap<>();f.put("goal",goal);f.put("task","");f.put("goalName","Goal");f.put("taskName","");f.put("end",end);f.put("start",Instant.parse(end).minusSeconds(minutes*60L).toString());f.put("minutes",Integer.toString(minutes));return entity(MobileData.SESSION,f);
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2027,1,4);ZoneId zone=ZoneId.of("America/Recife");
        MobileData.Entity old=task("Late",today.minusDays(1),"BAIXA",false),high=task("High",today,"ALTA",false),normal=task("Normal",today,"NORMAL",false),later=task("Later",today.plusDays(1),"ALTA",false),unscheduled=task("No date",null,"ALTA",false),done=task("Complete",today,"ALTA",true);
        MobileData.Entity first=goal("Álgebra",today.minusDays(6),false),second=goal("Zen",today.minusDays(6),false),archive=goal("Archived",today.minusDays(6),true);
        MobileData.Entity a=session("2027-01-05T02:30:00Z",20,first.id),b=session("2027-01-04T14:00:00Z",50,second.id),c=session("2027-01-03T14:00:00Z",25,""),d=session("2026-12-30T14:00:00Z",45,""),before=session("2026-12-26T14:00:00Z",10,""),future=session("2027-01-05T04:00:00Z",50,"");
        List<MobileData.Entity> rows=Arrays.asList(done,later,normal,old,unscheduled,high,second,archive,first,future,before,d,c,b,a,entity(MobileData.TASK,null),entity(MobileData.SESSION,null));
        MobileData.Dashboard stats=new MobileData.Dashboard(rows,today,zone);
        MobileDashboardSnapshot s=new MobileDashboardSnapshot(rows,stats,zone);
        check(s.pending.equals(Arrays.asList(old,high,normal,later,unscheduled)));
        check(s.dueToday==2&&s.overdue==1&&s.stats.openTasks==5&&s.stats.doneTasks==1);
        check(s.dueTodayTasks.equals(Arrays.asList(high,normal))&&s.overdueTasks.equals(Arrays.asList(old)));
        check(Collections.disjoint(s.dueTodayTasks,s.overdueTasks)&&s.dueTodayTasks.size()==s.dueToday&&s.overdueTasks.size()==s.overdue);
        check(!s.dueTodayTasks.contains(done)&&!s.overdueTasks.contains(unscheduled)&&!s.dueTodayTasks.contains(later));
        try{s.dueTodayTasks.clear();throw new AssertionError("Mutable list");}catch(UnsupportedOperationException expected){n++;}
        LocalDate tomorrow=today.plusDays(1);
        MobileDashboardSnapshot next=new MobileDashboardSnapshot(rows,new MobileData.Dashboard(rows,tomorrow,zone),zone);
        check(next.dueTodayTasks.equals(Arrays.asList(later))&&next.overdueTasks.equals(Arrays.asList(old,high,normal)));
        check(next.dueToday==1&&next.overdue==3);
        check(s.activeGoals.equals(Arrays.asList(first,second))&&s.stats.activeGoals==2);
        check(s.sessions.equals(Arrays.asList(a,b,c,d,before)));
        check(s.stats.minutes==70&&s.stats.pomodoros==2&&s.stats.streak==2);
        check(s.weekMinutes==140&&s.weekSessions==4&&s.weekActiveDays==3);
        check(MobileDashboardSnapshot.preview(s.pending,3).equals(Arrays.asList(old,high,normal)));
        check(MobileDashboardSnapshot.preview(s.sessions,3).equals(Arrays.asList(a,b,c)));
        check(MobileDashboardSnapshot.preview(s.activeGoals,3).size()==2&&MobileDashboardSnapshot.preview(s.pending,-1).isEmpty());
        MobileGoalDetails detail=new MobileGoalDetails(first,rows,s.sessions,today,zone);
        check(detail.current.count==1&&detail.current.minutes==20);
        MobileDashboardSnapshot empty=new MobileDashboardSnapshot(Collections.emptyList(),new MobileData.Dashboard(Collections.emptyList(),today,zone),zone);
        check(empty.dueTodayTasks.isEmpty()&&empty.overdueTasks.isEmpty()&&empty.dueToday==0&&empty.overdue==0);
        check(empty.pending.isEmpty()&&empty.activeGoals.isEmpty()&&empty.sessions.isEmpty()&&empty.weekMinutes==0&&empty.weekActiveDays==0);
        System.out.println("MobileDashboardSnapshot: "+n+" checks OK");
    }
}

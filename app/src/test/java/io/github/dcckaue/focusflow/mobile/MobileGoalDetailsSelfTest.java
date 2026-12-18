package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;

public final class MobileGoalDetailsSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity entity(String type,String id,Map<String,String> fields){return new MobileData.Entity(type,id,1,UUID.randomUUID().toString(),MobileData.json(fields));}
    static MobileData.Entity task(String goal,String title,LocalDate date,boolean done){
        Map<String,String> f=MobilePlanning.task(null,title,"","Estudo",goal,date,"NORMAL");f.put("done",Boolean.toString(done));
        return entity(MobileData.TASK,UUID.randomUUID().toString(),f);
    }
    static MobileData.Entity session(String goal,int minutes,String end){
        Map<String,String> f=new TreeMap<>();f.put("goal",goal);f.put("goalName","Test");f.put("task","");f.put("taskName","");f.put("minutes",Integer.toString(minutes));f.put("end",end);f.put("start",Instant.parse(end).minusSeconds(60L*minutes).toString());
        return entity(MobileData.SESSION,UUID.randomUUID().toString(),f);
    }
    public static void main(String[] args){
        ZoneId zone=ZoneId.of("America/Recife");LocalDate today=LocalDate.of(2027,1,8);String id=UUID.randomUUID().toString(),other=UUID.randomUUID().toString();
        Map<String,String> f=MobilePlanning.goal(null,"Goal","","Estudo",5,"WEEKLY",today.minusDays(10));
        f.put("revisions","2026-12-29,5,WEEKLY;2027-01-06,2,WEEKLY");
        f.put("target","2");MobileData.Entity goal=entity(MobileData.GOAL,id,f);
        MobileData.Entity early=task(id,"Early",today.minusDays(1),false),later=task(id,"Later",today.plusDays(1),false),done=task(id,"Done",today.minusDays(2),true),noDue=task(id,"No date",null,false),unrelated=task(other,"Other",today,false);
        MobileData.Entity before=session(id,50,"2027-01-05T18:00:00Z"),a=session(id,25,"2027-01-07T02:30:00Z"),b=session(id,50,"2027-01-08T15:00:00Z"),c=session(id,50,"2027-01-09T02:00:00Z"),future=session(id,25,"2027-01-09T03:30:00Z"),past=session(id,30,"2026-12-29T15:00:00Z"),otherSession=session(other,50,"2027-01-08T16:00:00Z");
        List<MobileData.Entity> records=Arrays.asList(goal,unrelated,done,noDue,later,early,b,past,future,otherSession,before,a,c,entity(MobileData.TASK,"deleted",null),entity(MobileData.SESSION,"deleted",null));
        MobileGoalDetails d=new MobileGoalDetails(goal,records,MobileHistory.sessions(records),today,zone);
        check(d.tasks.equals(Arrays.asList(early,later,noDue,done))&&d.doneTasks==1);
        check(d.sessions.equals(Arrays.asList(c,b,a,before,past)));
        check(d.totalMinutes==205);check(d.current.count==3&&d.current.minutes==125&&d.current.target==2);
        check(d.current.partial&&d.current.from.equals(LocalDate.of(2027,1,6))&&d.current.until.equals(LocalDate.of(2027,1,11)));
        check(MobileGoalDetails.percent(d.current.count,d.current.target)==150);
        check(d.revisions.size()==2&&d.revisions.get(0).target==2);
        LocalDate historical=LocalDate.of(2027,1,5);check(d.revisionAt(historical).target==5);
        check(d.progress(historical).count==1&&d.progress(historical).target==5&&d.progress(historical).minutes==50);
        check(d.progress(today.minusDays(20))==null&&d.revisionAt(today.minusDays(20))==null);
        check(d.progress(today.plusDays(1))==null);
        check(d.progress(today.minusDays(2)).count==1);check(MobileGoalDetails.percent(0,0)==0);
        Map<String,String> monthly=MobilePlanning.goal(null,"Monthly","","Estudo",10,"MONTHLY",today.minusDays(3));
        MobileData.Entity obj=entity(MobileData.GOAL,other,monthly);
        MobileGoalDetails empty=new MobileGoalDetails(obj,Collections.singletonList(obj),Collections.emptyList(),today,zone);
        check(empty.tasks.isEmpty()&&empty.sessions.isEmpty()&&empty.current.count==0&&empty.current.until.equals(LocalDate.of(2027,2,1)));
        check(empty.current.partial&&empty.revisionAt(today).period.equals("MONTHLY"));
        Map<String,String> daily=MobilePlanning.goal(null,"Daily","","Estudo",1,"DAILY",today);
        MobileGoalDetails day=new MobileGoalDetails(entity(MobileData.GOAL,id,daily),records,MobileHistory.sessions(records),today,zone);
        check(day.current.count==2&&day.current.minutes==100&&day.current.until.equals(today.plusDays(1)));
        check(!day.current.partial&&day.revisionAt(today).period.equals("DAILY"));
        System.out.println("MobileGoalDetails: "+n+" checks OK");
    }
}

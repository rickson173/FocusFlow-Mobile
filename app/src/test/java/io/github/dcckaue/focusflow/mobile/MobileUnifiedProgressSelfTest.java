package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileUnifiedProgressSelfTest {
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    static MobileData.Entity session(LocalDate day,ZoneId zone,String goal,String task,String title,long millis,boolean free){
        Instant end=day.atTime(15,0).atZone(zone).toInstant();Map<String,String> f=new TreeMap<>();
        f.put("goal",goal);f.put("task",task);f.put("goalName","goal");f.put("taskName",title);f.put("minutes",Long.toString(millis/60000));if(free)f.put("freeMillis",Long.toString(millis));
        f.put("start",end.minusMillis(millis).toString());f.put("end",end.toString());MobileData.validate("SESSION",f);return new MobileData.Entity("SESSION",UUID.randomUUID().toString(),1,"e",MobileData.json(f));
    }
    static MobileHistoryBrowser browser(List<MobileData.Entity> rows,MobileHistoryBrowser.Range range,LocalDate today,ZoneId zone,String query,String goal,String category,int page){
        return new MobileHistoryBrowser(rows,range,null,null,null,today,zone,query,goal,category,x->x,x->x,page,10);
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,22);ZoneId zone=ZoneId.of("America/Sao_Paulo");String g1=UUID.randomUUID().toString(),g2=UUID.randomUUID().toString(),t1=UUID.randomUUID().toString();
        Map<String,String> g=MobileData.goal("Estudar",2,today.minusDays(400));g.put("category","Cat A");
        MobileData.Entity goal=new MobileData.Entity("GOAL",g1,1,"g",MobileData.json(g));
        Map<String,String> t=MobileData.task("Java");t.put("goal",g1);t.put("category","Cat A");
        MobileData.Entity task=new MobileData.Entity("TASK",t1,1,"t",MobileData.json(t));
        List<MobileData.Entity> rows=new ArrayList<>(List.of(goal,task));
        for(int i=0;i<15;i++)rows.add(session(today.minusDays(i%2),zone,g1,t1,"Java",i%2==0?34500:3000000,i%2==0));
        rows.add(session(today,zone,g2,"","Outra",60000,true));
        rows.add(session(today.minusDays(400),zone,g1,t1,"Java",60000,true));
        rows.add(session(today.plusDays(1),zone,g1,t1,"Java",60000,true));
        var filtered=browser(rows,MobileHistoryBrowser.Range.LAST_7,today,zone,"java",g1,"Cat A",1);
        var u=new MobileUnifiedProgress(filtered,today);
        check(filtered.pageEntries().size()==5&&filtered.entries.size()==15);
        check(u.browser.total.count==15&&u.browser.total.pomodoros==7&&u.browser.total.freeCount==8);
        check(u.millis(today)==8*34500L&&u.millis(today.minusDays(1))==7*3000000L);
        check(u.browser.total.totalMillis==u.millis(today)+u.millis(today.minusDays(1)));
        check(u.goals.size()==1&&u.goals.get(0).id.equals(g1)&&u.goals.get(0).millis==u.browser.total.totalMillis);
        check(u.averageSessionMillis==u.browser.total.totalMillis/15&&u.averageActiveMillis==u.browser.total.totalMillis/2&&u.pomodoroMillis()==7*3000000L);
        check(u.calendarDays()==7&&u.calendarCells().stream().filter(Objects::nonNull).count()==7);
        check(u.calendarCells().size()%7==0&&u.millis(today.plusDays(1))==0);
        var all=new MobileUnifiedProgress(browser(rows,MobileHistoryBrowser.Range.ALL,today,zone,"",null,null,0),today);
        check(all.browser.total.count==17&&all.goals.size()==2&&all.calendarTruncated&&all.calendarDays()==365);
        check(all.from.equals(today.minusDays(400))&&all.calendarFrom.equals(today.minusDays(364)));
        check(all.calendarCells().stream().filter(Objects::nonNull).count()==365);
        var empty=new MobileUnifiedProgress(browser(rows,MobileHistoryBrowser.Range.ALL,today,zone,"not found",null,null,0),today);
        check(empty.calendarDays()==7&&empty.browser.total.count==0&&empty.averageActiveMillis==0&&empty.goals.isEmpty());
        var invalid=new MobileHistoryBrowser(rows,MobileHistoryBrowser.Range.CUSTOM,null,today,today.minusDays(1),today,zone,"",null,null,x->x,x->x,0,10);
        var inv=new MobileUnifiedProgress(invalid,today);check(!invalid.window.valid&&inv.calendarDays()==7&&inv.browser.total.count==0);
        System.out.println("MobileUnifiedProgress: "+checks+" checks OK");
    }
}

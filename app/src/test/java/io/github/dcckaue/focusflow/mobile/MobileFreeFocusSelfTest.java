package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileFreeFocusSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        Instant start=Instant.parse("2026-12-22T12:00:00Z");ZoneId zone=ZoneOffset.UTC;
        String gid=UUID.randomUUID().toString(),tid=UUID.randomUUID().toString();
        var g=new MobileData.Entity("GOAL",gid,1,"g",MobileData.json(MobileData.goal("Study",2,LocalDate.of(2026,12,22))));
        var tf=MobileData.task("Task");tf.put("goal",gid);var t=new MobileData.Entity("TASK",tid,1,"t",MobileData.json(tf));
        MobileFreeFocus f=MobileFreeFocus.start(start,new MobileFocusPlan(List.of(g,t),gid,tid));
        check(f.running&&f.elapsedAt(start)==0&&f.goal.equals(gid)&&f.task.equals(tid));
        f=f.toggle(start.plusMillis(31500));check(!f.running&&f.elapsedAt(start.plusSeconds(90))==31500);
        f=MobileFreeFocus.from(f.encode());check(!f.running&&f.elapsed==31500);
        f=f.toggle(start.plusSeconds(120));check(f.running&&f.elapsedAt(start.plusSeconds(123))==34500);
        var shortHistory=f.history(start.plusSeconds(123));MobileData.validate("SESSION",shortHistory);
        check(shortHistory.get("minutes").equals("0")&&shortHistory.get("freeMillis").equals("34500"));
        check(MobileFreeFocus.display(34500).equals("00:00:34"));
        var longHistory=f.history(start.plusSeconds(4*3600+120));MobileData.validate("SESSION",longHistory);
        check(Long.parseLong(longHistory.get("minutes"))>180);
        var shortEntry=new MobileData.Entity("SESSION",f.id,1,"s1",MobileData.json(shortHistory));
        var longEntry=new MobileData.Entity("SESSION",UUID.randomUUID().toString(),1,"s2",MobileData.json(longHistory));
        var pom=MobileFocus.start(false,50,start,gid,tid,"Study","Task");var pomEntry=new MobileData.Entity("SESSION",pom.interval,1,"s3",MobileData.json(pom.history()));
        var list=List.of(g,t,shortEntry,longEntry,pomEntry);var date=LocalDate.of(2026,12,22);
        var dashboard=new MobileData.Dashboard(list,date,zone);
        check(dashboard.pomodoros==1&&dashboard.freeCount==2&&dashboard.freeMillis==MobileFreeFocus.millis(shortEntry)+MobileFreeFocus.millis(longEntry));
        var total=MobileHistory.total(MobileHistory.sessions(list),zone);check(total.count==3&&total.pomodoros==1&&total.freeCount==2&&total.freeMillis==dashboard.freeMillis&&total.minutes==dashboard.minutes);
        check(MobileHistory.progress(g,MobileHistory.sessions(list),date,zone).count==1);
        check(new MobileAnalytics(list,MobileHistory.Period.DAY,date,date,zone).total.pomodoros==1);
        var invalid=new TreeMap<>(shortHistory);invalid.put("freeMillis","0");try{MobileData.validate("SESSION",invalid);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        invalid.put("freeMillis","60000");try{MobileData.validate("SESSION",invalid);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        check(MobileFreeFocus.from(null)==null);
        System.out.println("MobileFreeFocus: "+checks+" checks OK");
    }
}

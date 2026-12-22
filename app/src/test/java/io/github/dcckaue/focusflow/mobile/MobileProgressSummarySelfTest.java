package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileProgressSummarySelfTest {
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    private static MobileData.Entity session(LocalDate day,ZoneId zone,String goal,String name,long millis,boolean free){
        Instant end=day.atTime(15,0).atZone(zone).toInstant();
        Map<String,String> f=new TreeMap<>();f.put("goal",goal);f.put("task","");f.put("goalName",name);f.put("taskName","");
        f.put("minutes",Long.toString(millis/60000));if(free)f.put("freeMillis",Long.toString(millis));
        f.put("start",end.minusMillis(millis).toString());f.put("end",end.toString());
        MobileData.validate("SESSION",f);return new MobileData.Entity("SESSION",UUID.randomUUID().toString(),1,"e",MobileData.json(f));
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,22);ZoneId zone=ZoneId.of("America/Sao_Paulo");String goal=UUID.randomUUID().toString();
        var g=new MobileData.Entity("GOAL",goal,1,"g",MobileData.json(MobileData.goal("Nome atual",2,today.minusDays(30))));
        var rows=List.of(g,session(today,zone,goal,"Nome antigo",3000000,false),session(today.minusDays(1),zone,goal,"Nome antigo",34500,true),
            session(today.minusDays(2),zone,"","",60000,true),session(today.minusDays(7),zone,"","",120000,true),
            session(today.plusDays(1),zone,goal,"Futuro",3000000,false));
        var w=new MobileProgressSummary(rows,7,today,zone);
        check(w.from.equals(today.minusDays(6))&&w.until.equals(today.plusDays(1)));
        check(w.total.count==3&&w.total.pomodoros==1&&w.total.freeCount==2);
        check(w.total.totalMillis==3094500&&w.total.freeMillis==94500&&w.pomodoroMillis()==3000000);
        check(w.total.dates.size()==3&&w.streak==3&&w.averageActiveMillis==1031500);
        check(w.goals.size()==2&&w.goals.get(0).name.equals("Nome atual")&&w.goals.get(0).millis==3034500);
        check(w.goals.get(1).id.isEmpty()&&w.goals.get(1).millis==60000);
        check(w.millis(today.minusDays(7))==0&&w.millis(today.plusDays(1))==0);
        var month=new MobileProgressSummary(rows,30,today,zone);check(month.total.count==4&&month.total.totalMillis==3214500&&month.streak==3);
        var year=new MobileProgressSummary(rows,365,today,zone);check(year.total.count==4);
        for(int n:MobileProgressSummary.DAYS){for(int offset=0;offset<14;offset++){
            var x=new MobileProgressSummary(List.of(),n,today.minusDays(offset),zone);var cells=x.calendarCells();
            check(cells.size()%7==0&&cells.stream().filter(Objects::nonNull).count()==n);
            var valid=cells.stream().filter(Objects::nonNull).toList();check(valid.get(0).equals(x.from)&&valid.get(valid.size()-1).equals(x.today));
            check(x.averageActiveMillis==0&&x.streak==0&&x.goals.isEmpty());
        }}
        check(MobileProgressSummary.validDays(99)==7);
        check(MobileProgressSummary.heat(1)==1&&MobileProgressSummary.heat(0)==0&&MobileProgressSummary.heat(200*60000L)==4);
        var yesterday=new MobileProgressSummary(List.of(session(today.minusDays(1),zone,"","",60000,true)),7,today,zone);check(yesterday.streak==1);
        System.out.println("MobileProgressSummary: "+checks+" checks OK");
    }
}

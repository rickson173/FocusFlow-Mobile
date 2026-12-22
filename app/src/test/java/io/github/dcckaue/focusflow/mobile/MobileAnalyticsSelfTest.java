package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileAnalyticsSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity goal(String name,LocalDate date,String period,boolean archived){
        Map<String,String> f=MobilePlanning.goal(null,name,"","Estudo",1,period,date);f.put("archived",Boolean.toString(archived));return MobileDashboardSnapshotSelfTest.entity(MobileData.GOAL,f);
    }
    static MobileData.Entity session(String end,int minutes,String goal){return MobileDashboardSnapshotSelfTest.session(end,minutes,goal);}
    static void range(MobileHistory.Period p,LocalDate a,LocalDate today,String from,String until,String prev,String prevEnd){
        MobileAnalytics.Range r=new MobileAnalytics.Range(p,a,today);
        check(r.from.equals(LocalDate.parse(from))&&r.until.equals(LocalDate.parse(until))&&r.priorFrom.equals(LocalDate.parse(prev))&&r.priorUntil.equals(LocalDate.parse(prevEnd)));
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2027,1,4);ZoneId zone=ZoneId.of("America/Recife");
        range(MobileHistory.Period.WEEK,today,today,"2027-01-04","2027-01-05","2026-12-28","2026-12-29");
        range(MobileHistory.Period.MONTH,today,today,"2027-01-01","2027-01-05","2026-12-01","2026-12-05");
        range(MobileHistory.Period.YEAR,today,today,"2027-01-01","2027-01-05","2026-01-01","2026-01-05");
        range(MobileHistory.Period.LAST_7,today,today,"2026-12-29","2027-01-05","2026-12-22","2026-12-29");
        range(MobileHistory.Period.LAST_30,today,today,"2026-12-06","2027-01-05","2026-11-06","2026-12-06");
        range(MobileHistory.Period.MONTH,LocalDate.of(2026,12,31),today,"2026-12-01","2027-01-01","2026-11-01","2026-12-01");
        range(MobileHistory.Period.MONTH,LocalDate.of(2027,3,31),LocalDate.of(2027,3,30),"2027-03-01","2027-03-31","2027-02-01","2027-03-01");
        check(!new MobileAnalytics.Range(MobileHistory.Period.WEEK,today.plusYears(1),today).canNext(today));
        check(new MobileAnalytics.Range(MobileHistory.Period.MONTH,today.minusMonths(1),today).canNext(today));
        MobileData.Entity daily=goal("Daily",today.minusDays(10),"DAILY",false),weekly=goal("Weekly",today.minusDays(10),"WEEKLY",false),archived=goal("Archived",today.minusDays(10),"DAILY",true);
        List<MobileData.Entity> rows=Arrays.asList(daily,weekly,archived,session("2027-01-05T02:30:00Z",50,daily.id),session("2027-01-03T15:00:00Z",30,daily.id),session("2027-01-02T15:00:00Z",15,""),session("2027-01-02T16:00:00Z",60,archived.id),session("2026-12-02T15:00:00Z",25,""),session("2026-12-30T15:00:00Z",40,weekly.id),session("2027-01-05T04:00:00Z",400,""),MobileDashboardSnapshotSelfTest.entity(MobileData.SESSION,null));
        MobileAnalytics a=new MobileAnalytics(rows,MobileHistory.Period.MONTH,today,today,zone);
        check(a.total.minutes==155&&a.total.count==4&&a.total.dates.size()==3);
        check(a.previous.minutes==25&&a.previous.count==1&&a.sessions.size()==6);
        check(a.groups.size()==3&&a.groups.get(0).id.equals(daily.id)&&a.groups.get(0).minutes==80&&a.groups.get(1).id.equals(archived.id)&&a.groups.get(2).id.isEmpty());
        check(a.chart.size()==4&&a.chart.get(0).minutes==0&&a.chart.get(1).minutes==75&&a.chart.get(3).minutes==50);
        check(a.chart.stream().mapToLong(p->p.minutes).sum()==a.total.minutes);
        check(a.compliance.periods==3&&a.compliance.achieved==1&&a.compliance.percent()==33);
        check(a.previousCompliance.periods==0);
        MobileAnalytics year=new MobileAnalytics(rows,MobileHistory.Period.YEAR,today,today,zone);
        check(year.chart.size()==1&&year.chart.get(0).minutes==155);
        MobileAnalytics closed=new MobileAnalytics(rows,MobileHistory.Period.WEEK,today.minusDays(1),today,zone);
        check(closed.compliance.periods==8&&closed.compliance.achieved==2);
        Map<String,String> changed=new TreeMap<>(weekly.fields);changed.put("revisions","2026-12-25,1,WEEKLY;2026-12-31,2,WEEKLY");
        MobileData.Entity revised=MobileDashboardSnapshotSelfTest.entity(MobileData.GOAL,changed);
        List<MobileData.Entity> revRows=new ArrayList<>(rows);revRows.remove(weekly);revRows.add(revised);
        MobileAnalytics rev=new MobileAnalytics(revRows,MobileHistory.Period.WEEK,today.minusDays(1),today,zone);
        check(rev.compliance.periods==7&&rev.compliance.achieved==1);
        Map<LocalDate,MobileHistory.Total> days=MobileAnalytics.yearDays(a.sessions,2027,zone,today);
        check(days.size()==3&&days.get(today).minutes==50&&!days.containsKey(today.plusDays(1)));
        check(MobileAnalytics.heatLevel(0)==0&&MobileAnalytics.heatLevel(1)==1&&MobileAnalytics.heatLevel(49)==1&&MobileAnalytics.heatLevel(50)==2&&MobileAnalytics.heatLevel(100)==3&&MobileAnalytics.heatLevel(200)==4);
        // Years may start in any weekday and leap years can span 54 columns.
        for(int y=1990;y<=2040;y++){
            List<LocalDate> grid=MobileAnalytics.yearGrid(y);
            LocalDate jan=LocalDate.of(y,1,1),dec=LocalDate.of(y,12,31);
            check(grid.size()%7==0&&grid.size()/7>=52&&grid.size()/7<=54);
            check(grid.indexOf(jan)==jan.getDayOfWeek().getValue()-1);
            check(grid.stream().filter(Objects::nonNull).count()==jan.lengthOfYear());
            check(grid.indexOf(dec)-grid.indexOf(jan)==jan.lengthOfYear()-1);
            for(int i=0;i<grid.size();i++)if(grid.get(i)!=null)check(grid.get(i).getDayOfWeek().getValue()==i%7+1&&grid.get(i).getYear()==y);
        }
        check(MobileAnalytics.yearGrid(2024).contains(LocalDate.of(2024,2,29)));
        // The mobile overview must never crowd more than seven bars; ranges and totals remain exact.
        for(int n=1;n<=31;n++){
            List<MobileAnalytics.Point> input=new ArrayList<>();
            for(int i=0;i<n;i++){MobileAnalytics.Point point=new MobileAnalytics.Point(today.plusDays(i),today.plusDays(i+1));point.minutes=i*3;point.count=i%3;input.add(point);}
            List<MobileAnalytics.Point> compact=MobileAnalytics.compactPoints(input,7);
            check(compact.size()<=7&&compact.get(0).from.equals(input.get(0).from)&&compact.get(compact.size()-1).until.equals(input.get(n-1).until));
            check(compact.stream().mapToLong(p->p.minutes).sum()==input.stream().mapToLong(p->p.minutes).sum());
            check(compact.stream().mapToLong(p->p.count).sum()==input.stream().mapToLong(p->p.count).sum());
            for(int j=1;j<compact.size();j++)check(compact.get(j-1).until.equals(compact.get(j).from));
            for(MobileAnalytics.Point point:compact){long min=0,count=0;for(MobileAnalytics.Point original:input)if(!original.from.isBefore(point.from)&&original.until.compareTo(point.until)<=0){min+=original.minutes;count+=original.count;}check(min==point.minutes&&count==point.count);}
        }
        check(MobileAnalytics.compactPoints(Collections.emptyList(),7).isEmpty());
        MobileAnalytics empty=new MobileAnalytics(Collections.emptyList(),MobileHistory.Period.DAY,today,today,zone);
        check(empty.total.minutes==0&&empty.previous.minutes==0&&empty.chart.size()==1&&empty.groups.isEmpty()&&empty.compliance.periods==0);
        MobileAnalytics.Change gain=new MobileAnalytics.Change(150,100);
        check(gain.delta==50&&gain.percent==50);
        MobileAnalytics.Change loss=new MobileAnalytics.Change(50,100);
        check(loss.delta==-50&&loss.percent==-50);
        MobileAnalytics.Change nothing=new MobileAnalytics.Change(0,0);
        check(nothing.delta==0&&nothing.percent==null);
        MobileAnalytics.Change firstFocus=new MobileAnalytics.Change(50,0);
        check(firstFocus.delta==50&&firstFocus.percent==null);
        MobileAnalytics.Change stopped=new MobileAnalytics.Change(0,50);
        check(stopped.delta==-50&&stopped.percent==-100);
        MobileAnalytics.Change unchanged=new MobileAnalytics.Change(50,50);
        check(unchanged.delta==0&&unchanged.percent==0);
        check(MobileAnalytics.sharePercent(0,0)==0&&MobileAnalytics.sharePercent(50,100)==50);
        check(MobileAnalytics.sharePercent(1,3)==33&&MobileAnalytics.sharePercent(2,3)==67);
        check(MobileAnalytics.sharePercent(a.groups.get(0).minutes,a.total.minutes)==52);
        // Visible preview and detailed groups share the same read-only totals.
        check(a.groups.stream().mapToLong(g->g.minutes).sum()==a.total.minutes);
        check(a.groups.stream().mapToLong(g->g.count).sum()==a.total.count);
        System.out.println("MobileAnalytics: "+n+" checks OK");
    }
}

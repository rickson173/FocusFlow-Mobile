package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
import java.util.function.Function;

public final class MobilePlanningCalendarSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static MobileData.Entity entity(String type,Map<String,String> fields){return new MobileData.Entity(type,UUID.randomUUID().toString(),1,"event",MobileData.json(fields));}
    static MobileData.Entity task(String category,String goal,LocalDate due,boolean done){
        Map<String,String> fields=MobilePlanning.task(null,"Task","",category,goal,due,"NORMAL");fields.put("done",Boolean.toString(done));return entity(MobileData.TASK,fields);
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2027,1,4),prior=today.minusDays(2),next=today.plusDays(1);
        YearMonth month=YearMonth.from(today);String alias="cat-"+UUID.randomUUID(),canonical="cat-"+UUID.randomUUID();
        MobileData.Entity live=entity(MobileData.GOAL,MobilePlanning.goal(null,"Active","","Estudo",5,"WEEKLY",today));
        Map<String,String> archivedFields=MobilePlanning.goal(null,"Archived","","Estudo",5,"WEEKLY",today);archivedFields.put("archived","true");MobileData.Entity archived=entity(MobileData.GOAL,archivedFields);
        MobileData.Entity a=task(alias,live.id,prior,false),b=task(canonical,"",prior,false),c=task("Trabalho","",prior,true),d=task("Estudo","",today,true),e=task("Trabalho",archived.id,next,false),f=task("Estudo",UUID.randomUUID().toString(),null,false),g=task("Leitura","",today.plusMonths(1),false),h=task("Leitura","",today.minusMonths(1),false);
        List<MobileData.Entity> rows=Arrays.asList(a,b,c,d,e,f,g,h,live,archived,entity(MobileData.TASK,null));
        Function<String,String> resolve=id->id.equals(alias)?canonical:id;
        MobilePlanningCalendar calendar=new MobilePlanningCalendar(rows,month,today,resolve);
        check(calendar.pending==3&&calendar.completed==2&&calendar.overdue==2);
        MobilePlanningCalendar.Day day=calendar.day(prior);
        check(day.pending==2&&day.completed==1&&day.overdue==2&&day.total()==3);
        check(day.pendingCategories.equals(Collections.singleton(canonical)));
        check(calendar.day(today).pending==0&&calendar.day(today).completed==1&&calendar.day(today).pendingCategories.isEmpty());
        check(calendar.day(next).pending==1&&calendar.day(next).overdue==0);
        check(calendar.day(today.plusDays(10)).total()==0);
        check(MobilePlanningCalendar.daily(rows,today.plusMonths(1),today,resolve).pending==1);
        check(MobilePlanningCalendar.daily(rows,today.minusMonths(1),today,resolve).overdue==1);
        check(MobilePlanningCalendar.focusEligible(a,rows)&&MobilePlanningCalendar.focusEligible(b,rows));
        check(!MobilePlanningCalendar.focusEligible(c,rows)&&!MobilePlanningCalendar.focusEligible(e,rows)&&!MobilePlanningCalendar.focusEligible(f,rows));
        check(!MobilePlanningCalendar.focusEligible(null,rows)&&!MobilePlanningCalendar.focusEligible(live,rows));
        check(calendar.cells.size()==42&&calendar.cells.get(5).equals(month.atDay(1)));
        check(MobilePlanningCalendar.cells(YearMonth.of(2024,2)).contains(LocalDate.of(2024,2,29)));
        check(MobilePlanningCalendar.cells(YearMonth.of(2026,2)).get(0).equals(LocalDate.of(2026,2,1)));
        for(YearMonth m=YearMonth.of(2000,1);m.isBefore(YearMonth.of(2041,1));m=m.plusMonths(1)){
            List<LocalDate> cells=MobilePlanningCalendar.cells(m);int count=0;
            for(int i=0;i<42;i++){LocalDate date=cells.get(i);if(date==null)continue;count++;check(YearMonth.from(date).equals(m)&&date.getDayOfMonth()==count&&date.getDayOfWeek().getValue()%7==i%7);}
            check(count==m.lengthOfMonth());
        }
        System.out.println("MobilePlanningCalendar: "+n+" checks OK");
    }
}

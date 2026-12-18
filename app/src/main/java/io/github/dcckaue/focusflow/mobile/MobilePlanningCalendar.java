package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;
import java.util.function.Function;

/** Read-only calendar index; completed tasks remain in the daily agenda. */
final class MobilePlanningCalendar {
    static final class Day {
        int pending,completed,overdue;
        final Set<String> pendingCategories=new LinkedHashSet<>();
        int total(){return pending+completed;}
    }
    final YearMonth month;
    final Map<LocalDate,Day> days=new TreeMap<>();
    final List<LocalDate> cells;
    final int pending,completed,overdue;

    MobilePlanningCalendar(List<MobileData.Entity> records,YearMonth month,LocalDate today,Function<String,String> resolve){
        this.month=month;cells=cells(month);int p=0,c=0,o=0;
        for(MobileData.Entity e:records){
            if(e.deleted()||!MobileData.TASK.equals(e.type)||e.field("due").isEmpty())continue;
            LocalDate date=LocalDate.parse(e.field("due"));if(!YearMonth.from(date).equals(month))continue;
            Day day=days.computeIfAbsent(date,d->new Day());
            if(MobilePlanning.done(e)){day.completed++;c++;}
            else{
                day.pending++;p++;day.pendingCategories.add(resolve.apply(e.field("category")));
                if(MobilePlanning.overdue(e,today)){day.overdue++;o++;}
            }
        }
        pending=p;completed=c;overdue=o;
    }
    Day day(LocalDate date){return days.getOrDefault(date,new Day());}
    static List<LocalDate> cells(YearMonth month){
        List<LocalDate> out=new ArrayList<>(42);int offset=MobilePlanning.monthOffset(month);
        for(int i=0;i<42;i++){int d=i-offset+1;out.add(d>=1&&d<=month.lengthOfMonth()?month.atDay(d):null);}
        return Collections.unmodifiableList(out);
    }
    static Day daily(List<MobileData.Entity> records,LocalDate date,LocalDate today,Function<String,String> resolve){
        return new MobilePlanningCalendar(records,YearMonth.from(date),today,resolve).day(date);
    }
    static boolean focusEligible(MobileData.Entity task,List<MobileData.Entity> records){
        if(task==null||task.deleted()||!MobileData.TASK.equals(task.type)||MobilePlanning.done(task))return false;
        String goal=task.field("goal");if(goal.isEmpty())return true;
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type)&&e.id.equals(goal)&&!MobilePlanning.archived(e))return true;
        return false;
    }
}

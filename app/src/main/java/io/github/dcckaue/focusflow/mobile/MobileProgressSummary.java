package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** Read-only focus overview, based on completed local-day sessions and exact active duration. */
final class MobileProgressSummary {
    static final int[] DAYS={7,30,365};
    static int validDays(int value){for(int n:DAYS)if(n==value)return n;return 7;}
    static final class GoalTime {
        final String id;
        String name;
        long millis;
        GoalTime(String id,String name){this.id=id;this.name=name;}
    }
    final int days;
    final LocalDate from,until,today;
    final MobileHistory.Total total=new MobileHistory.Total();
    final Map<LocalDate,Long> daily=new TreeMap<>();
    final List<GoalTime> goals;
    final int streak;
    final long averageActiveMillis;
    MobileProgressSummary(List<MobileData.Entity> records,int selectedDays,LocalDate today,ZoneId zone){
        this.today=today;days=validDays(selectedDays);from=today.minusDays(days-1L);until=today.plusDays(1);
        Map<String,String> names=new HashMap<>();
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type))names.put(e.id,e.field("name"));
        Map<String,GoalTime> groups=new HashMap<>();
        Set<LocalDate> active=new HashSet<>();
        for(MobileData.Entity e:MobileHistory.sessions(records)){
            LocalDate day=MobileHistory.date(e,zone);
            if(day.isAfter(today))continue;
            active.add(day);
            if(day.isBefore(from))continue;
            total.add(e,zone);long ms=MobileFreeFocus.millis(e);
            daily.merge(day,ms,Long::sum);
            String id=e.field("goal"),name=names.getOrDefault(id,e.field("goalName"));
            GoalTime g=groups.computeIfAbsent(id,k->new GoalTime(k,name));
            if(g.name.isEmpty()&&!name.isEmpty())g.name=name;
            g.millis+=ms;
        }
        int consecutive=0;
        LocalDate d=active.contains(today)?today:today.minusDays(1);
        while(active.contains(d)){consecutive++;d=d.minusDays(1);}
        streak=consecutive;
        averageActiveMillis=total.dates.isEmpty()?0:total.totalMillis/total.dates.size();
        List<GoalTime> sorted=new ArrayList<>(groups.values());
        sorted.sort(Comparator.comparingLong((GoalTime g)->g.millis).reversed()
                .thenComparing(g->MobilePlanning.normalize(g.name)).thenComparing(g->g.id));
        goals=Collections.unmodifiableList(sorted);
    }
    long pomodoroMillis(){return total.totalMillis-total.freeMillis;}
    long millis(LocalDate d){return daily.getOrDefault(d,0L);}
    static int heat(long millis){return millis<=0?0:millis<50*60000L?1:millis<100*60000L?2:millis<200*60000L?3:4;}
    /** Complete Monday-aligned weeks, with null for dates outside the overview. */
    List<LocalDate> calendarCells(){
        LocalDate first=from.minusDays(from.getDayOfWeek().getValue()-1);
        List<LocalDate> cells=new ArrayList<>();
        for(LocalDate d=first;d.isBefore(until)||d.getDayOfWeek()!=DayOfWeek.MONDAY;d=d.plusDays(1)){
            cells.add(d.isBefore(from)||!d.isBefore(until)?null:d);
        }
        return cells;
    }
}

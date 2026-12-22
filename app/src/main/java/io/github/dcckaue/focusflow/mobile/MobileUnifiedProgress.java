package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Progress is derived from the complete filtered list, never a second query or just the visible page. */
final class MobileUnifiedProgress {
    static final int MAX_CALENDAR_DAYS=365;
    static final class GoalTime {
        final String id;
        long millis;
        GoalTime(String id){this.id=id;}
    }
    final MobileHistoryBrowser browser;
    final LocalDate from,until,calendarFrom;
    final long periodDays,averageActiveMillis,averageSessionMillis;
    final List<GoalTime> goals;
    final boolean calendarTruncated;
    MobileUnifiedProgress(MobileHistoryBrowser view,LocalDate today){
        browser=view;
        // Invalid restored date filters still render an empty, bounded calendar.
        until=view.window.valid?view.window.until:today.plusDays(1);
        LocalDate first=view.window.valid?view.window.from:null;
        if(first==null){first=until.minusDays(7);for(MobileHistoryBrowser.Entry e:view.entries)if(e.day.isBefore(first))first=e.day;}
        from=first;periodDays=ChronoUnit.DAYS.between(from,until);
        calendarFrom=periodDays>MAX_CALENDAR_DAYS?until.minusDays(MAX_CALENDAR_DAYS):from;
        calendarTruncated=calendarFrom.isAfter(from);
        averageActiveMillis=view.total.dates.isEmpty()?0:view.total.totalMillis/view.total.dates.size();
        averageSessionMillis=view.total.count==0?0:view.total.totalMillis/view.total.count;
        Map<String,GoalTime> grouped=new HashMap<>();
        for(MobileHistoryBrowser.Entry e:view.entries){String id=e.session.field("goal");grouped.computeIfAbsent(id,GoalTime::new).millis+=MobileFreeFocus.millis(e.session);}
        List<GoalTime> sorted=new ArrayList<>(grouped.values());
        sorted.sort(Comparator.comparingLong((GoalTime g)->g.millis).reversed().thenComparing(g->g.id));goals=Collections.unmodifiableList(sorted);
    }
    long millis(LocalDate day){MobileHistory.Total value=browser.daily.get(day);return value==null?0:value.totalMillis;}
    long pomodoroMillis(){return browser.total.totalMillis-browser.total.freeMillis;}
    long calendarDays(){return ChronoUnit.DAYS.between(calendarFrom,until);}
    List<LocalDate> calendarCells(){
        LocalDate first=calendarFrom.minusDays(calendarFrom.getDayOfWeek().getValue()-1);
        List<LocalDate> cells=new ArrayList<>();
        for(LocalDate d=first;d.isBefore(until)||d.getDayOfWeek()!=DayOfWeek.MONDAY;d=d.plusDays(1))cells.add(d.isBefore(calendarFrom)||!d.isBefore(until)?null:d);
        return cells;
    }
}

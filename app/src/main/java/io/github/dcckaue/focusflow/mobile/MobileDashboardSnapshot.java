package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** Read-only overview, derived from the same completed events and filters as Planning/History. */
final class MobileDashboardSnapshot {
    final MobileData.Dashboard stats;
    final List<MobileData.Entity> pending,activeGoals,sessions,dueTodayTasks,overdueTasks;
    final int dueToday,overdue;
    final long weekMinutes,weekSessions;
    final int weekActiveDays;

    MobileDashboardSnapshot(List<MobileData.Entity> records,MobileData.Dashboard stats,ZoneId zone){
        this.stats=stats;
        pending=Collections.unmodifiableList(MobilePlanning.tasks(records,"",1,"","",null,stats.today));
        List<MobileData.Entity> due=new ArrayList<>(),late=new ArrayList<>();
        for(MobileData.Entity e:pending){
            if(stats.today.toString().equals(e.field("due")))due.add(e);
            else if(MobilePlanning.overdue(e,stats.today))late.add(e);
        }
        dueTodayTasks=Collections.unmodifiableList(due);
        overdueTasks=Collections.unmodifiableList(late);
        dueToday=dueTodayTasks.size();overdue=overdueTasks.size();
        List<MobileData.Entity> goals=MobilePlanning.focusGoals(records);
        goals.sort(Comparator.<MobileData.Entity,String>comparing(e->MobilePlanning.normalize(e.field("name"))).thenComparing(e->e.id));
        activeGoals=Collections.unmodifiableList(goals);
        List<MobileData.Entity> completed=MobileHistory.sessions(records);
        completed.removeIf(e->MobileHistory.date(e,zone).isAfter(stats.today));
        sessions=Collections.unmodifiableList(completed);
        long min=0,count=0;int days=0;
        for(int i=0;i<7;i++){min+=stats.dailyMillis[i];count+=stats.dailySessions[i];if(stats.dailySessions[i]>0)days++;}
        weekMinutes=min/60000;weekSessions=count;weekActiveDays=days;
    }
    static <T> List<T> preview(List<T> list,int max){return list.subList(0,Math.min(Math.max(max,0),list.size()));}
}

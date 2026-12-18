package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** Read-only view of synced goal/session/task heads. No new events or payload fields. */
final class MobileGoalDetails {
    static final class Revision {
        final LocalDate from;final int target;final String period;
        Revision(LocalDate from,int target,String period){this.from=from;this.target=target;this.period=period;}
    }
    final MobileData.Entity goal;
    final List<MobileData.Entity> tasks,sessions;
    final List<Revision> revisions;
    final long doneTasks,totalMinutes;
    final LocalDate today;
    final ZoneId zone;
    final MobileHistory.GoalProgress current;

    MobileGoalDetails(MobileData.Entity goal,List<MobileData.Entity> records,List<MobileData.Entity> allSessions,LocalDate today,ZoneId zone){
        this.goal=goal;this.today=today;this.zone=zone;
        List<MobileData.Entity> linked=new ArrayList<>();long done=0;
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.TASK.equals(e.type)&&goal.id.equals(e.field("goal"))){linked.add(e);if(MobilePlanning.done(e))done++;}
        linked.sort(Comparator.comparing(MobilePlanning::done).thenComparing(e->e.field("due").isEmpty()?"9999-99-99":e.field("due")).thenComparing(e->MobilePlanning.normalize(e.field("title"))).thenComparing(e->e.id));
        tasks=Collections.unmodifiableList(linked);doneTasks=done;
        List<MobileData.Entity> history=new ArrayList<>();long minutes=0;
        for(MobileData.Entity e:allSessions)if(!e.deleted()&&MobileData.SESSION.equals(e.type)&&goal.id.equals(e.field("goal"))&&!MobileHistory.date(e,zone).isAfter(today)){
            history.add(e);minutes+=Long.parseLong(e.field("minutes"));
        }
        history.sort(Comparator.comparing((MobileData.Entity e)->Instant.parse(e.field("end"))).reversed().thenComparing(e->e.id));
        sessions=Collections.unmodifiableList(history);totalMinutes=minutes;
        List<Revision> parsed=new ArrayList<>();
        for(String raw:goal.field("revisions").split(";")){String[] a=raw.split(",");parsed.add(new Revision(LocalDate.parse(a[0]),Integer.parseInt(a[1]),a[2]));}
        parsed.sort(Comparator.comparing((Revision r)->r.from).reversed());revisions=Collections.unmodifiableList(parsed);
        current=progress(today);
    }
    Revision revisionAt(LocalDate date){for(Revision r:revisions)if(!r.from.isAfter(date))return r;return null;}
    MobileHistory.GoalProgress progress(LocalDate date){
        if(date.isAfter(today))return null;
        // Keep the mobile rule: count only sessions since the effective revision and through the selected date.
        return MobileHistory.progress(goal,sessions,date,zone);
    }
    static long percent(long count,long target){return target<=0?0:Math.round(100.0*count/target);}
}

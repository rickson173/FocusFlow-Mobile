package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** Lightweight goal list projection; does not load full details for every visible card. */
final class MobileGoalList {
    final List<MobileData.Entity> active,archived;
    private final Map<String,List<MobileData.Entity>> sessionsByGoal=new HashMap<>();
    private final LocalDate today;
    private final ZoneId zone;
    MobileGoalList(List<MobileData.Entity> filtered,List<MobileData.Entity> sessions,LocalDate today,ZoneId zone){
        this.today=today;this.zone=zone;
        List<MobileData.Entity> a=new ArrayList<>(),b=new ArrayList<>();
        for(MobileData.Entity goal:filtered){
            if(goal.deleted()||!MobileData.GOAL.equals(goal.type))continue;
            (MobilePlanning.archived(goal)?b:a).add(goal);
        }
        active=Collections.unmodifiableList(a);archived=Collections.unmodifiableList(b);
        for(MobileData.Entity e:sessions){
            if(e.deleted()||!MobileData.SESSION.equals(e.type)||e.field("goal").isEmpty()||MobileHistory.date(e,zone).isAfter(today))continue;
            sessionsByGoal.computeIfAbsent(e.field("goal"),k->new ArrayList<>()).add(e);
        }
    }
    MobileHistory.GoalProgress progress(MobileData.Entity e){
        return MobileHistory.progress(e,sessionsByGoal.getOrDefault(e.id,Collections.emptyList()),today,zone);
    }
    List<MobileData.Entity> visible(boolean showArchived){return showArchived?archived:active;}
}

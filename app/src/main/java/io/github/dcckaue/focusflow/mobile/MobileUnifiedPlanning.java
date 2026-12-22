package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** A single planning projection: every matching task appears in exactly one group. */
final class MobileUnifiedPlanning {
    static final class GoalGroup {
        final MobileData.Entity goal;
        final List<MobileData.Entity> tasks;
        final int overdue;
        GoalGroup(MobileData.Entity goal,List<MobileData.Entity> tasks,LocalDate today){
            this.goal=goal;this.tasks=Collections.unmodifiableList(new ArrayList<>(tasks));
            overdue=MobilePlanning.statusCounts(tasks,today)[3];
        }
    }
    final List<MobileData.Entity> standalone,unavailable,matching;
    final List<GoalGroup> goals;
    final int activeGoals,archivedGoals,overdue;
    MobileUnifiedPlanning(List<MobileData.Entity> rows,String query,int status,String category,String priority,LocalDate date,
                          boolean includeArchived,LocalDate today,Function<String,String> label,Function<String,String> resolve){
        matching=Collections.unmodifiableList(MobilePlanning.tasks(rows,query,status,category,priority,date,today,label,resolve));
        Map<String,List<MobileData.Entity>> linked=new HashMap<>();
        List<MobileData.Entity> loose=new ArrayList<>(),missing=new ArrayList<>();
        List<MobileData.Entity> allGoals=MobileGoalDraft.filter(rows,"","",label,resolve);
        Set<String> ids=new HashSet<>(),direct=new HashSet<>();
        for(MobileData.Entity goal:allGoals)ids.add(goal.id);
        for(MobileData.Entity goal:MobileGoalDraft.filter(rows,query,category,label,resolve))direct.add(goal.id);
        for(MobileData.Entity task:matching){
            String id=task.field("goal");
            if(id.isEmpty())loose.add(task);
            else if(!ids.contains(id))missing.add(task);
            else linked.computeIfAbsent(id,k->new ArrayList<>()).add(task);
        }
        List<GoalGroup> groups=new ArrayList<>();int active=0,archived=0;
        boolean taskOnly=date!=null||!priority.isEmpty()||status==2||status==3;
        for(MobileData.Entity goal:allGoals){
            List<MobileData.Entity> tasks=linked.getOrDefault(goal.id,Collections.emptyList());
            boolean hidden=MobilePlanning.archived(goal);
            // A linked matching task always keeps its parent visible, even if the goal is archived.
            if(tasks.isEmpty()&&(taskOnly||!direct.contains(goal.id)||hidden&&!includeArchived))continue;
            groups.add(new GoalGroup(goal,tasks,today));if(hidden)archived++;else active++;
        }
        // Active goals first; surface overdue work before alphabetical ordering.
        groups.sort(Comparator.<GoalGroup,Boolean>comparing(g->MobilePlanning.archived(g.goal))
            .thenComparing(g->g.overdue==0));
        goals=Collections.unmodifiableList(groups);standalone=Collections.unmodifiableList(loose);
        unavailable=Collections.unmodifiableList(missing);activeGoals=active;archivedGoals=archived;
        overdue=MobilePlanning.statusCounts(matching,today)[3];
    }
}

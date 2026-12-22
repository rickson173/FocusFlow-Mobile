package io.github.dcckaue.focusflow.mobile;

import java.time.Instant;
import java.util.*;

/** Local-only preparation and read-only timer display. Wire format stays in MobileFocus. */
final class MobileFocusPlan {
    final List<MobileData.Entity> goals,tasks;
    final MobileData.Entity goal,task;
    final boolean goalValid,taskValid;
    MobileFocusPlan(List<MobileData.Entity> records,String goalId,String taskId){
        goals=MobilePlanning.focusGoals(records);
        goals.sort(Comparator.comparing((MobileData.Entity e)->MobilePlanning.normalize(e.field("name"))).thenComparing(e->e.id));
        goal=find(goals,goalId);goalValid=goalId.isEmpty()||goal!=null;
        tasks=goalValid?MobilePlanning.focusTasks(records,goalId):new ArrayList<>();
        tasks.sort(Comparator.comparing((MobileData.Entity e)->e.field("due").isEmpty()?"9999-99-99":e.field("due"))
            .thenComparing(e->MobilePlanning.normalize(e.field("title"))).thenComparing(e->e.id));
        task=find(tasks,taskId);taskValid=taskId.isEmpty()||task!=null;
    }
    /** Every eligible task can be chosen directly, including tasks linked to another active goal. */
    static List<MobileData.Entity> selectableTasks(List<MobileData.Entity> records){
        Set<String> activeGoals=new HashSet<>();
        for(MobileData.Entity goal:MobilePlanning.focusGoals(records))activeGoals.add(goal.id);
        List<MobileData.Entity> result=new ArrayList<>();
        for(MobileData.Entity task:records)if(!task.deleted()&&MobileData.TASK.equals(task.type)&&!MobilePlanning.done(task)
            &&(task.field("goal").isEmpty()||activeGoals.contains(task.field("goal"))))result.add(task);
        result.sort(Comparator.comparing((MobileData.Entity e)->e.field("due").isEmpty()?"9999-99-99":e.field("due"))
            .thenComparing(e->MobilePlanning.normalize(e.field("title"))).thenComparing(e->e.id));
        return result;
    }
    /** Resolve a direct Play action by the clicked task ID, never a previous selection. */
    static MobileFocusPlan forTask(List<MobileData.Entity> records,String taskId){
        for(MobileData.Entity task:records){
            if(!MobileData.TASK.equals(task.type)||!task.id.equals(taskId))continue;
            if(!MobilePlanningCalendar.focusEligible(task,records))break;
            MobileFocusPlan plan=new MobileFocusPlan(records,task.field("goal"),task.id);
            if(plan.valid()&&plan.task!=null)return plan;
            break;
        }
        throw new IllegalStateException("Task unavailable for focus");
    }
    static MobileData.Entity find(List<MobileData.Entity> list,String id){for(MobileData.Entity e:list)if(e.id.equals(id))return e;return null;}
    boolean valid(){return goalValid&&taskValid;}
    static boolean validMinutes(boolean rest,int minutes){return minutes>=1&&minutes<=(rest?60:180);}
    static int effectiveMinutes(boolean rest,int override,int configured){return validMinutes(rest,override)?override:Math.max(1,Math.min(rest?60:180,configured));}
    static MobileFocus start(boolean rest,int minutes,Instant now,MobileFocusPlan plan){
        if(!rest&&!plan.valid())throw new IllegalStateException("Selection changed");
        return MobileFocus.start(rest,minutes,now,rest||plan.goal==null?"":plan.goal.id,rest||plan.task==null?"":plan.task.id,rest||plan.goal==null?"":plan.goal.field("name"),rest||plan.task==null?"":plan.task.field("title"));
    }
    enum State { READY,RUNNING,PAUSED,WAITING }
    static final class Display {
        final boolean rest;final long remaining,total;final State state;
        Display(MobileFocus active,boolean rest,int minutes,Instant now){
            this.rest=active==null?rest:active.rest();total=(active==null?minutes:active.minutes)*60000L;
            remaining=active==null?total:active.remainingAt(now);
            state=active==null?State.READY:remaining==0?State.WAITING:active.running()?State.RUNNING:State.PAUSED;
        }
        long elapsed(){return Math.max(0,total-remaining);}
        int percent(){return (int)Math.max(0,Math.min(100,100L*elapsed()/Math.max(1,total)));}
        boolean controlsEnabled(){return state==State.RUNNING||state==State.PAUSED;}
    }
}

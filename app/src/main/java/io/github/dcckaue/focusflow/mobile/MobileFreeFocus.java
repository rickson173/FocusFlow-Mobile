package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** A locally owned, persistent stopwatch. Only completed records enter the sync journal. */
final class MobileFreeFocus {
    static final String KEY="free_focus_v1";
    final String id,goal,task,goalName,taskName;
    final Instant started,observed;
    final long elapsed;
    final boolean running;
    private MobileFreeFocus(String id,String goal,String task,String goalName,String taskName,Instant started,Instant observed,long elapsed,boolean running){
        UUID.fromString(id);if(!goal.isEmpty())UUID.fromString(goal);if(!task.isEmpty())UUID.fromString(task);
        if(elapsed<0||elapsed>Integer.MAX_VALUE*60000L)throw new IllegalArgumentException("Invalid elapsed time");
        this.id=id;this.goal=goal;this.task=task;this.goalName=goalName;this.taskName=taskName;this.started=started;this.observed=observed;this.elapsed=elapsed;this.running=running;
    }
    static MobileFreeFocus start(Instant now,MobileFocusPlan plan){
        if(!plan.valid())throw new IllegalStateException("Selection changed");
        return new MobileFreeFocus(UUID.randomUUID().toString(),plan.goal==null?"":plan.goal.id,plan.task==null?"":plan.task.id,plan.goal==null?"":plan.goal.field("name"),plan.task==null?"":plan.task.field("title"),now,now,0,true);
    }
    static MobileFreeFocus from(String raw){
        if(raw==null||raw.isEmpty())return null;
        Map<String,String> m=MobileData.decode(raw);
        return new MobileFreeFocus(m.get("id"),m.get("goal"),m.get("task"),m.get("goalName"),m.get("taskName"),Instant.parse(m.get("start")),Instant.parse(m.get("observed")),Long.parseLong(m.get("elapsed")),Boolean.parseBoolean(m.get("running")));
    }
    String encode(){Map<String,String> m=links();m.put("id",id);m.put("start",started.toString());m.put("observed",observed.toString());m.put("elapsed",Long.toString(elapsed));m.put("running",Boolean.toString(running));return MobileData.json(m);}
    long elapsedAt(Instant now){return running?Math.min(Integer.MAX_VALUE*60000L,elapsed+Math.max(0,Duration.between(observed,now).toMillis())):elapsed;}
    MobileFreeFocus toggle(Instant now){return new MobileFreeFocus(id,goal,task,goalName,taskName,started,now,elapsedAt(now),!running);}
    private Map<String,String> links(){Map<String,String> m=new TreeMap<>();m.put("goal",goal);m.put("task",task);m.put("goalName",goalName);m.put("taskName",taskName);return m;}
    Map<String,String> history(Instant now){long ms=elapsedAt(now);if(ms<=0)throw new IllegalStateException("No elapsed time");Map<String,String> m=links();m.put("minutes",Long.toString(ms/60000));m.put("freeMillis",Long.toString(ms));m.put("start",started.toString());m.put("end",(now.isBefore(started)?started:now).toString());return m;}
    static boolean isFree(MobileData.Entity e){return e.fields.containsKey("freeMillis");}
    static long millis(MobileData.Entity e){return isFree(e)?Long.parseLong(e.field("freeMillis")):Long.parseLong(e.field("minutes"))*60000L;}
    static String display(long ms){long sec=Math.max(0,ms)/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",sec/3600,(sec/60)%60,sec%60);}
}

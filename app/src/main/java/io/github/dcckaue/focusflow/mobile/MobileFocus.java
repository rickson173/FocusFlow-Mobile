package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** UTC anchors and wire fields match Desktop FocusSnapshot. */
final class MobileFocus {
    static final String TYPE="FOCUS", ID="active";
    final String interval,phase,state,goal,task,goalName,taskName;
    final Instant started,observed;
    final int minutes;
    final long remaining;
    private MobileFocus(String interval,String phase,String state,Instant started,Instant observed,int minutes,long remaining,String goal,String task,String goalName,String taskName){
        UUID.fromString(interval);if(!"FOCUS".equals(phase)&&!"REST".equals(phase))throw new IllegalArgumentException("Fase inválida");
        if(!"RUNNING".equals(state)&&!"PAUSED".equals(state))throw new IllegalArgumentException("Estado inválido");
        if(minutes<1||minutes>("REST".equals(phase)?60:180)||remaining<0||remaining>minutes*60000L||("PAUSED".equals(state)&&remaining==0))throw new IllegalArgumentException("Duração inválida");
        if(!goal.isEmpty())UUID.fromString(goal);if(!task.isEmpty())UUID.fromString(task);
        this.interval=interval;this.phase=phase;this.state=state;this.started=started;this.observed=observed;this.minutes=minutes;this.remaining=remaining;this.goal=goal;this.task=task;this.goalName=goalName;this.taskName=taskName;
    }
    static MobileFocus start(boolean rest,int minutes,Instant now,String goal,String task,String goalName,String taskName){return new MobileFocus(UUID.randomUUID().toString(),rest?"REST":"FOCUS","RUNNING",now,now,minutes,minutes*60000L,rest?"":goal,rest?"":task,rest?"":goalName,rest?"":taskName);}
    static MobileFocus from(Map<String,String> m){boolean rest="REST".equals(m.get("phase"));Set<String> keys=new HashSet<>(Arrays.asList("intervalId","phase","state","startedAt","observedAt","durationMinutes","remainingMillis"));if(!rest)keys.addAll(Arrays.asList("goalId","taskId","goalName","taskName"));if(!keys.equals(m.keySet())||m.containsValue(null))throw new IllegalArgumentException("Campos de foco inválidos");return new MobileFocus(m.get("intervalId"),m.get("phase"),m.get("state"),Instant.parse(m.get("startedAt")),Instant.parse(m.get("observedAt")),Integer.parseInt(m.get("durationMinutes")),Long.parseLong(m.get("remainingMillis")),rest?"":m.get("goalId"),rest?"":m.get("taskId"),rest?"":m.get("goalName"),rest?"":m.get("taskName"));}
    Map<String,String> fields(){Map<String,String> m=new TreeMap<>();m.put("intervalId",interval);m.put("phase",phase);m.put("state",state);m.put("startedAt",started.toString());m.put("observedAt",observed.toString());m.put("durationMinutes",Integer.toString(minutes));m.put("remainingMillis",Long.toString(remaining));if(!rest()){m.put("goalId",goal);m.put("taskId",task);m.put("goalName",goalName);m.put("taskName",taskName);}return m;}
    boolean rest(){return "REST".equals(phase);}boolean running(){return "RUNNING".equals(state);}
    long remainingAt(Instant now){return remainingAt(now,0);}
    long remainingAt(Instant now,long sourceMinusReceiverMillis){if(!running())return remaining;Instant corrected=now.plusMillis(sourceMinusReceiverMillis);if(!corrected.isAfter(observed))return remaining;Duration elapsed=Duration.between(observed,corrected);return elapsed.compareTo(Duration.ofMillis(remaining))>=0?0:remaining-elapsed.toMillis();}
    MobileFocus toggle(Instant now){long left=remainingAt(now);if(left==0)throw new IllegalStateException("Sessão terminada");return new MobileFocus(interval,phase,running()?"PAUSED":"RUNNING",started,now,minutes,left,goal,task,goalName,taskName);}
    Instant deadline(){if(!running())throw new IllegalStateException("Pausado");return observed.plusMillis(remaining);}
    Map<String,String> history(){if(rest()||!running())throw new IllegalStateException("Sem histórico de foco");Map<String,String> m=new TreeMap<>();m.put("goal",goal);m.put("task",task);m.put("goalName",goalName);m.put("taskName",taskName);m.put("minutes",Integer.toString(minutes));m.put("start",started.toString());m.put("end",(deadline().isBefore(started)?started:deadline()).toString());return m;}
    static String display(long millis){long sec=(Math.max(0,millis)+999)/1000;return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);}
    static String action(MobileFocus before,MobileFocus after){if(before==null&&after!=null&&after.running()&&after.remaining==after.minutes*60000L)return "START";if(before==null||after==null)throw new IllegalArgumentException("Transição inválida");if(!before.interval.equals(after.interval)||before.rest()!=after.rest()||before.minutes!=after.minutes||!before.started.equals(after.started)||!before.goal.equals(after.goal)||!before.task.equals(after.task)||!before.goalName.equals(after.goalName)||!before.taskName.equals(after.taskName))throw new IllegalArgumentException("Intervalo alterado");if(before.running()&&!after.running()&&after.remaining<=before.remaining)return "PAUSE";if(!before.running()&&after.running()&&after.remaining==before.remaining)return "RESUME";throw new IllegalArgumentException("Transição inválida");}
}

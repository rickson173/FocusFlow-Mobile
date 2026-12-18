package io.github.dcckaue.focusflow.mobile;

import java.time.Instant;
import java.util.*;

/** Completion requires proof of a finished, linked focus interval and explicit confirmation. */
final class MobileTaskCompletion {
    static final class Offer {
        final String sessionId,taskId,title;
        Offer(String sessionId,String taskId,String title){this.sessionId=sessionId;this.taskId=taskId;this.title=title;}
        boolean matches(String session,String task){return sessionId.equals(session)&&taskId.equals(task);}
    }
    static Offer verify(MobileFocus focus,Instant finishedAt,MobileData.Entity session,MobileData.Entity task){
        if(focus==null||focus.rest()||!focus.running()||focus.task.isEmpty()||focus.remainingAt(finishedAt)!=0)return null;
        if(session==null||session.deleted()||!MobileData.SESSION.equals(session.type)||!focus.interval.equals(session.id))return null;
        // Desktop records the actual end instant; Mobile records the exact deadline.
        // The FINISH journal proof is required in either case, with identical linked
        // identifiers, start, duration and names.
        Map<String,String> expected=new TreeMap<>(focus.history()),actual=new TreeMap<>(session.fields);
        expected.remove("end");actual.remove("end");
        if(!expected.equals(actual)||Instant.parse(session.field("end")).isBefore(focus.started))return null;
        if(task==null||task.deleted()||!MobileData.TASK.equals(task.type)||!focus.task.equals(task.id)||MobilePlanning.done(task))return null;
        return new Offer(session.id,task.id,task.field("title"));
    }
    static Map<String,String> confirmedFields(Offer offer,MobileData.Entity task){
        if(offer==null||task==null||task.deleted()||!MobileData.TASK.equals(task.type)||!offer.taskId.equals(task.id)||MobilePlanning.done(task))throw new IllegalStateException("Tarefa indisponível");
        Map<String,String> fields=new TreeMap<>(task.fields);fields.put("done","true");
        MobileData.validate(MobileData.TASK,fields);return fields;
    }
    private MobileTaskCompletion(){}
}

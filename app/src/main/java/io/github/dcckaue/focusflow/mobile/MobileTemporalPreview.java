package io.github.dcckaue.focusflow.mobile;
import java.time.Instant;
import java.util.Objects;
final class MobileTemporalPreview {
    private MobileTemporalPreview(){}
    static boolean valid(MobileSyncWire.Event e){
        if(e==null||!"FOCUS".equals(e.type)||!"active".equals(e.entity)||!"LOCAL".equals(e.origin))return false;
        try{MobileFocus a=e.before==null?null:MobileFocus.from(MobileData.decode(e.before));MobileFocus b=e.after==null?null:MobileFocus.from(MobileData.decode(e.after));
            if(b==null)return a!=null&&("CANCEL".equals(e.action)||"INTERRUPT".equals(e.action)||("FINISH".equals(e.action)&&a.running()));
            return b.observed.equals(Instant.parse(e.at))&&e.action.equals(MobileFocus.action(a,b));
        }catch(RuntimeException ex){return false;}
    }
    static boolean direct(MobileSyncWire.Event a,MobileSyncWire.Event b){return valid(a)&&valid(b)&&!a.id.equals(b.id)&&a.base==b.base&&Objects.equals(a.parent,b.parent)&&Objects.equals(a.before,b.before);}
    static boolean safeFork(MobileSyncWire.Event a,MobileSyncWire.Event b){return direct(a,b)&&!"FINISH".equals(a.action)&&!"FINISH".equals(b.action);}
    static boolean needsHistory(MobileSyncWire.Event e){return valid(e)&&"FINISH".equals(e.action)&&!MobileFocus.from(MobileData.decode(e.before)).rest();}
    static boolean linked(MobileSyncWire.Event finish,MobileSyncWire.Event session){
        if(!needsHistory(finish)||session==null||!"SESSION".equals(session.type)||!"CREATE".equals(session.action)||!"LOCAL".equals(session.origin)||session.base!=0||session.before!=null||session.after==null||!finish.device.equals(session.device)||!finish.at.equals(session.at)||session.seq!=finish.seq-1||!Objects.equals(finish.batch,session.batch))return false;
        try{MobileFocus f=MobileFocus.from(MobileData.decode(finish.before));if(!f.interval.equals(session.entity))return false;java.util.Map<String,String> m=MobileData.decode(session.after);MobileData.validate("SESSION",m);return Objects.equals(m.get("goal"),f.goal)&&Objects.equals(m.get("task"),f.task)&&Objects.equals(m.get("goalName"),f.goalName)&&Objects.equals(m.get("taskName"),f.taskName)&&Integer.parseInt(m.get("minutes"))==f.minutes&&Instant.parse(m.get("start")).equals(f.started);}catch(RuntimeException ex){return false;}
    }
    static String classify(MobileSyncWire.Event head,MobileSyncWire.Event incoming){
        if(!"LOCAL".equals(incoming.origin))return "PROTECTED";
        if(!valid(incoming))return "INVALID";
        if(valid(head)&&!head.id.equals(incoming.id)&&head.base==incoming.base&&Objects.equals(head.parent,incoming.parent)&&Objects.equals(head.before,incoming.before))return "CONFLICT";
        return "PROTECTED";
    }
}

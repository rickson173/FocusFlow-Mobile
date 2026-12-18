package io.github.dcckaue.focusflow.mobile;

import java.time.Instant;

/** Shared notification display decisions, independent of Android widgets. */
final class MobileTimerUi {
    static final String PAUSE="pause",RESUME="resume";
    static String label(MobileFocus f,long left,boolean en){
        if(f==null)return en?"Loading":"Carregando";
        if(left<=0)return en?"Waiting":"Aguardando";
        if(!f.running())return en?"Paused":"Pausado";
        return f.rest()?en?"Break":"Descanso":en?"Focusing":"Em foco";
    }
    static String action(MobileFocus f,long left){return f==null||left<=0?null:f.running()?PAUSE:RESUME;}
    static boolean accepts(MobileFocus f,long currentVersion,String currentEvent,String interval,long version,String event,String action,Instant now){
        return f!=null&&currentVersion==version&&currentEvent!=null&&currentEvent.equals(event)&&f.interval.equals(interval)&&action!=null&&action.equals(action(f,f.remainingAt(now)));
    }
    static int progress(MobileFocus f,long left){
        if(f==null)return 0;long total=f.minutes*60000L;return (int)(1000L*(total-Math.max(0,Math.min(total,left)))/total);
    }
    private MobileTimerUi(){}
}

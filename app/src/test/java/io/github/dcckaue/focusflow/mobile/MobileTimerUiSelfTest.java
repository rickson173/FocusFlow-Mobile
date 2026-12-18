package io.github.dcckaue.focusflow.mobile;
import java.time.Instant;
public final class MobileTimerUiSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    public static void main(String[] args){
        Instant t=Instant.parse("2026-12-18T13:00:00Z");
        MobileFocus f=MobileFocus.start(false,25,t,"","","","");
        MobileFocus paused=f.toggle(t.plusSeconds(600));
        MobileFocus rest=MobileFocus.start(true,5,t,"","","","");
        check(MobileTimerUi.label(null,0,true).equals("Loading"));
        check(MobileTimerUi.label(f,1000,false).equals("Em foco"));
        check(MobileTimerUi.label(f,1000,true).equals("Focusing"));
        check(MobileTimerUi.label(paused,1000,true).equals("Paused"));
        check(MobileTimerUi.label(rest,1000,false).equals("Descanso"));
        check(MobileTimerUi.label(f,0,true).equals("Waiting"));
        check(MobileTimerUi.action(f,1000).equals("pause"));
        check(MobileTimerUi.action(paused,1000).equals("resume"));
        check(MobileTimerUi.action(f,0)==null&&MobileTimerUi.action(null,10)==null);
        check(MobileTimerUi.accepts(f,3,"e3",f.interval,3,"e3","pause",t.plusSeconds(10)));
        check(!MobileTimerUi.accepts(paused,4,"e4",f.interval,3,"e3","pause",t.plusSeconds(600)));
        check(!MobileTimerUi.accepts(f,3,"e3",f.interval,3,"old","pause",t));
        check(!MobileTimerUi.accepts(f,3,"e3","wrong",3,"e3","pause",t));
        check(!MobileTimerUi.accepts(f,3,"e3",f.interval,3,"e3","resume",t));
        check(!MobileTimerUi.accepts(f,3,"e3",f.interval,3,"e3","pause",t.plusSeconds(1500)));
        check(MobileTimerUi.accepts(paused,4,"e4",f.interval,4,"e4","resume",t.plusSeconds(10000)));
        check(!MobileTimerUi.accepts(null,5,"e5",f.interval,5,"e5","resume",t));
        check(!MobileTimerUi.accepts(f,3,"e3",f.interval,3,"e3",null,t));
        check(MobileTimerUi.progress(f,1500000)==0&&MobileTimerUi.progress(f,750000)==500&&MobileTimerUi.progress(f,0)==1000);
        check(MobileTimerUi.progress(f,-10)==1000&&MobileTimerUi.progress(f,999999999)==0&&MobileTimerUi.progress(null,0)==0);
        System.out.println("MobileTimerUi: "+n+" checks OK");
    }
}

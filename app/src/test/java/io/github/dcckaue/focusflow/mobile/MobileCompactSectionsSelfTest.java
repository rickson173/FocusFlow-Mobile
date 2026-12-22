package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
public final class MobileCompactSectionsSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        MobileCompactSections s=new MobileCompactSections();
        check(!s.isOpen("plan:loose")&&!s.isOpen("progress:sessions"));
        check(s.toggle("plan:loose")&&s.isOpen("plan:loose"));
        check(s.toggle("progress:sessions")&&s.isOpen("plan:loose"));
        check(!s.toggle("plan:loose")&&s.isOpen("progress:sessions"));
        s.expand("plan:goal");s.expand("plan:goal");check(s.snapshot().size()==2);
        MobileCompactSections restored=new MobileCompactSections();restored.restore(s.snapshot());
        check(restored.isOpen("plan:goal")&&restored.isOpen("progress:sessions")&&!restored.isOpen("plan:loose"));
        restored.toggle("plan:goal");check(s.isOpen("plan:goal"));
        restored.restore(Arrays.asList(null,"","plan:loose","plan:loose"));check(restored.snapshot().equals(Collections.singletonList("plan:loose")));
        restored.clear();check(restored.snapshot().isEmpty());
        LocalDate day=LocalDate.of(2026,12,22);
        MobileData.Entity late=MobileDashboardSnapshotSelfTest.task("Late",day.minusDays(1),"NORMAL",false),
            due=MobileDashboardSnapshotSelfTest.task("Today",day,"NORMAL",false),
            done=MobileDashboardSnapshotSelfTest.task("Done",day,"NORMAL",true),
            loose=MobileDashboardSnapshotSelfTest.task("Unscheduled",null,"NORMAL",false),
            goal=MobileDashboardSnapshotSelfTest.goal("Goal",day,false);
        List<MobileData.Entity> rows=Arrays.asList(late,due,done,loose,goal);
        MobileUnifiedPlanning p=new MobileUnifiedPlanning(rows,"",0,"","",null,false,day,Function.identity(),Function.identity());
        MobileCompactSections.Counts c=new MobileCompactSections.Counts(p,day);check(c.today==1&&c.overdue==1&&c.goals==1);
        p=new MobileUnifiedPlanning(rows,"Done",2,"","",null,false,day,Function.identity(),Function.identity());
        c=new MobileCompactSections.Counts(p,day);check(c.today==0&&c.overdue==0&&c.goals==0);
        System.out.println("MobileCompactSections: "+checks+" checks OK");
    }
}

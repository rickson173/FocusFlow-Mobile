package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobileGoalListSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2027,1,8);ZoneId zone=ZoneId.of("America/Recife");
        MobileData.Entity a=MobileDashboardSnapshotSelfTest.goal("Alpha",today.minusDays(7),false);
        MobileData.Entity b=MobileDashboardSnapshotSelfTest.goal("Beta",today.minusDays(7),true);
        MobileData.Entity c=MobileDashboardSnapshotSelfTest.goal("Gamma",today,false);
        MobileData.Entity deleted=MobileDashboardSnapshotSelfTest.entity(MobileData.GOAL,null);
        MobileData.Entity first=MobileDashboardSnapshotSelfTest.session("2027-01-08T15:00:00Z",30,a.id);
        MobileData.Entity second=MobileDashboardSnapshotSelfTest.session("2027-01-09T02:30:00Z",45,a.id);
        MobileData.Entity future=MobileDashboardSnapshotSelfTest.session("2027-01-09T04:00:00Z",50,a.id);
        MobileData.Entity other=MobileDashboardSnapshotSelfTest.session("2027-01-08T16:00:00Z",50,b.id);
        MobileData.Entity unlinked=MobileDashboardSnapshotSelfTest.session("2027-01-08T17:00:00Z",40,"");
        List<MobileData.Entity> records=Arrays.asList(a,b,c,deleted,first,second,future,other,unlinked);
        List<MobileData.Entity> goals=MobileGoalDraft.filter(records,"","",x->x,x->x);
        MobileGoalList list=new MobileGoalList(goals,MobileHistory.sessions(records),today,zone);
        check(list.visible(false).equals(Arrays.asList(a,c))&&list.visible(true).equals(Arrays.asList(b)));
        check(list.progress(a).count==2&&list.progress(a).minutes==75);
        check(list.progress(b).count==1&&list.progress(c).count==0);
        for(MobileData.Entity goal:goals){
            MobileHistory.GoalProgress p=list.progress(goal),d=new MobileGoalDetails(goal,records,MobileHistory.sessions(records),today,zone).current;
            check(p.count==d.count&&p.target==d.target&&p.minutes==d.minutes&&p.from.equals(d.from)&&p.until.equals(d.until));
        }
        check(new MobileGoalList(Collections.emptyList(),Collections.emptyList(),today,zone).visible(false).isEmpty());
        MobileGoalList filtered=new MobileGoalList(MobileGoalDraft.filter(records,"Beta","",x->x,x->x),MobileHistory.sessions(records),today,zone);
        check(filtered.active.isEmpty()&&filtered.archived.equals(Arrays.asList(b)));
        MobileGoalDraft quick=new MobileGoalDraft(null);quick.name="Quick goal";quick.amount="7";quick.period="DAILY";
        check(quick.fields(today).get("target").equals("7")&&quick.fields(today).get("period").equals("DAILY"));
        MobileTaskDraft task=new MobileTaskDraft(null,null);task.title="Linked task";task.goal=a.id;task.category=a.field("category");
        check(task.fields().get("goal").equals(a.id)&&task.fields().get("category").equals(a.field("category")));
        System.out.println("MobileGoalList: "+checks+" checks OK");
    }
}

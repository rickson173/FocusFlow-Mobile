package io.github.dcckaue.focusflow.mobile;
import java.time.LocalDate;
import java.util.*;
public final class MobileTaskGroupsSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2027,1,4);
        MobileData.Entity overdue=MobileDashboardSnapshotSelfTest.task("Late",today.minusDays(1),"NORMAL",false);
        MobileData.Entity todayHigh=MobileDashboardSnapshotSelfTest.task("Urgent",today,"ALTA",false);
        MobileData.Entity todayNormal=MobileDashboardSnapshotSelfTest.task("Review",today,"NORMAL",false);
        MobileData.Entity later=MobileDashboardSnapshotSelfTest.task("Tomorrow",today.plusDays(1),"BAIXA",false);
        MobileData.Entity undated=MobileDashboardSnapshotSelfTest.task("No date",null,"NORMAL",false);
        MobileData.Entity completed=MobileDashboardSnapshotSelfTest.task("Done yesterday",today.minusDays(1),"ALTA",true);
        MobileData.Entity completedNoDate=MobileDashboardSnapshotSelfTest.task("Done",null,"NORMAL",true);
        MobileData.Entity deleted=MobileDashboardSnapshotSelfTest.entity(MobileData.TASK,null);
        List<MobileData.Entity> rows=Arrays.asList(todayNormal,completed,undated,todayHigh,later,overdue,deleted,completedNoDate);
        List<MobileData.Entity> sorted=MobilePlanning.tasks(rows,"",0,"","",null,today);
        Map<MobileTaskGroups.Group,List<MobileData.Entity>> sections=MobileTaskGroups.partition(sorted,today);
        check(new ArrayList<>(sections.keySet()).equals(Arrays.asList(MobileTaskGroups.Group.values())));
        check(sections.get(MobileTaskGroups.Group.OVERDUE).equals(Arrays.asList(overdue)));
        check(sections.get(MobileTaskGroups.Group.TODAY).equals(Arrays.asList(todayHigh,todayNormal)));
        check(sections.get(MobileTaskGroups.Group.UPCOMING).equals(Arrays.asList(later)));
        check(sections.get(MobileTaskGroups.Group.UNDATED).equals(Arrays.asList(undated)));
        check(sections.get(MobileTaskGroups.Group.COMPLETED).equals(Arrays.asList(completed,completedNoDate)));
        check(sections.values().stream().mapToInt(List::size).sum()==7);
        check(!MobileTaskGroups.partition(MobilePlanning.tasks(rows,"",1,"","",null,today),today).containsKey(MobileTaskGroups.Group.COMPLETED));
        check(MobileTaskGroups.partition(MobilePlanning.tasks(rows,"",0,"","",today,today),today).size()==1);
        check(MobileTaskGroups.partition(MobilePlanning.tasks(rows,"Urgent",0,"","",null,today),today).get(MobileTaskGroups.Group.TODAY).equals(Arrays.asList(todayHigh)));
        check(MobileTaskGroups.group(todayHigh,today.plusDays(1))==MobileTaskGroups.Group.OVERDUE);
        check(MobileTaskGroups.group(later,today.plusDays(1))==MobileTaskGroups.Group.TODAY);
        check(MobileTaskGroups.partition(Collections.emptyList(),today).isEmpty());
        check(MobileTaskGroups.partition(Arrays.asList(deleted),today).isEmpty());
        MobileTaskDraft quick=new MobileTaskDraft(null,today);quick.title="Quick task";
        check(quick.validTitle()&&quick.fields().get("due").equals(today.toString())&&quick.fields().get("done").equals("false"));
        quick.due=null;check(quick.fields().get("due").isEmpty());
        System.out.println("MobileTaskGroups: "+checks+" checks OK");
    }
}

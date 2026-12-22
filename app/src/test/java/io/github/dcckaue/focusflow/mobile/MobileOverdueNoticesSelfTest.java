package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;

public final class MobileOverdueNoticesSelfTest {
    private static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,22);
        MobileData.Entity a=MobileDashboardSnapshotSelfTest.task("A",today.minusDays(2),"NORMAL",false);
        MobileData.Entity b=MobileDashboardSnapshotSelfTest.task("B",today.minusDays(1),"NORMAL",false);
        MobileData.Entity c=MobileDashboardSnapshotSelfTest.task("C",today,"NORMAL",false);
        List<MobileData.Entity> rows=Arrays.asList(a,b,c);
        MobileData.Dashboard stats=new MobileData.Dashboard(rows,today,ZoneId.of("America/Recife"));
        MobileDashboardSnapshot home=new MobileDashboardSnapshot(rows,stats,ZoneId.of("America/Recife"));
        check(home.overdue==2);
        Set<String> empty=Collections.emptySet(),one=MobileOverdueNotices.dismiss(empty,Collections.singletonList(a));
        check(empty.isEmpty()&&one.size()==1);
        check(MobileOverdueNotices.visible(home.overdueTasks,one).equals(Collections.singletonList(b)));
        Set<String> all=MobileOverdueNotices.dismiss(one,home.overdueTasks);
        check(MobileOverdueNotices.visible(home.overdueTasks,all).isEmpty());
        check(home.overdue==2&&MobilePlanning.overdue(a,today)&&MobilePlanning.overdue(b,today));
        Map<String,String> fields=new TreeMap<>(a.fields);fields.put("due",today.minusDays(3).toString());
        MobileData.Entity changed=new MobileData.Entity(a.type,a.id,2,"new",MobileData.json(fields));
        check(!MobileOverdueNotices.key(changed).equals(MobileOverdueNotices.key(a)));
        check(MobileOverdueNotices.visible(Arrays.asList(changed,b),all).equals(Collections.singletonList(changed)));
        check(MobileOverdueNotices.retain(all,Collections.singletonList(b)).size()==1);
        check(MobileOverdueNotices.retain(all,Collections.emptyList()).isEmpty());
        check(MobileOverdueNotices.visible(home.overdueTasks,empty).size()==2);
        System.out.println("MobileOverdueNotices: "+n+" checks OK");
    }
}

package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
import java.util.function.Function;
public final class MobileHistoryBrowserSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static final LocalDate TODAY=LocalDate.of(2027,1,4);
    static final ZoneId ZONE=ZoneId.of("America/Recife");
    static final Function<String,String> RESOLVE=id->id==null||id.isEmpty()?MobileCategories.NONE:id.equals("Antiga")?"Tecnologia":id;
    static final Function<String,String> LABEL=id->id.equals("Tecnologia")?"Programação":id;
    static MobileData.Entity entity(String type,Map<String,String> f){return MobileDashboardSnapshotSelfTest.entity(type,f);}
    static MobileData.Entity task(String name,String cat,String goal){return entity(MobileData.TASK,MobilePlanning.task(null,name,"",cat,goal,TODAY,"NORMAL"));}
    static MobileData.Entity goal(String name,String cat){return entity(MobileData.GOAL,MobilePlanning.goal(null,name,"",cat,3,"WEEKLY",TODAY.minusYears(2)));}
    static MobileData.Entity session(String time,int min,String task,String taskName,String goal,String goalName){
        Map<String,String> f=new TreeMap<>();f.put("task",task);f.put("taskName",taskName);f.put("goal",goal);f.put("goalName",goalName);f.put("end",time);f.put("start",Instant.parse(time).minusSeconds(min*60L).toString());f.put("minutes",Integer.toString(min));return entity(MobileData.SESSION,f);
    }
    static MobileHistoryBrowser v(List<MobileData.Entity> rows,MobileHistoryBrowser.Range r,LocalDate anchor,LocalDate from,LocalDate to,String q,String goal,String cat,int page,int size){
        return new MobileHistoryBrowser(rows,r,anchor,from,to,TODAY,ZONE,q,goal,cat,RESOLVE,LABEL,page,size);
    }
    static MobileHistoryBrowser all(List<MobileData.Entity> rows,String q,String goal,String cat,int page,int size){return v(rows,MobileHistoryBrowser.Range.ALL,null,null,null,q,goal,cat,page,size);}
    public static void main(String[] args){
        MobileData.Entity g=goal("Estudo de Java","Estudo"),g2=goal("Projeto","Trabalho"),t=task("Código","Antiga",g.id),t2=task("Leitura",MobileCategories.NONE,g.id);
        MobileData.Entity a=session("2027-01-05T02:59:59Z",50,t.id,"Código",g.id,"Java"),b=session("2027-01-04T15:00:00Z",25,t2.id,"Leitura",g.id,"Java"),c=session("2027-01-03T15:00:00Z",39,UUID.randomUUID().toString(),"Projeto",g2.id,"Histórico"),d=session("2026-12-31T15:00:00Z",20,"","","",""),f=session("2027-01-05T03:00:00Z",90,"","","","");
        List<MobileData.Entity> rows=new ArrayList<>(Arrays.asList(c,d,t,g,f,a,b,t2,g2,entity(MobileData.SESSION,null)));
        MobileHistoryBrowser view=all(rows,"",null,null,0,20);
        check(view.entries.size()==4&&view.total.minutes==134&&view.average()==34&&view.total.dates.size()==3);
        check(view.entries.get(0).session.id.equals(a.id)&&view.entries.get(0).day.equals(TODAY));
        check(view.entries.get(0).category.equals("Tecnologia")&&view.entries.get(1).category.equals("Estudo")&&view.entries.get(2).category.equals("Trabalho")&&view.entries.get(3).category.equals(MobileCategories.NONE));
        check(view.daily.get(TODAY).count==2&&view.daily.get(TODAY).minutes==75);
        check(all(rows,"programacao",null,null,0,20).entries.size()==1);
        check(all(rows,"codigo",g.id,"Antiga",0,20).entries.size()==1);
        check(all(rows,"histórico",null,null,0,20).entries.size()==1);
        check(all(rows,"",g.id,null,0,20).entries.size()==2);
        check(all(rows,"","",MobileCategories.NONE,0,20).entries.size()==1);
        check(all(rows,"",g.id,MobileCategories.NONE,0,20).entries.isEmpty());
        check(v(rows,MobileHistoryBrowser.Range.DAY,null,null,null,"",null,null,0,20).entries.size()==2);
        check(v(rows,MobileHistoryBrowser.Range.YESTERDAY,null,null,null,"",null,null,0,20).entries.size()==1);
        check(v(rows,MobileHistoryBrowser.Range.MONTH,null,null,null,"",null,null,0,20).entries.size()==3);
        check(v(rows,MobileHistoryBrowser.Range.YEAR,TODAY.minusYears(1),null,null,"",null,null,0,20).entries.size()==1);
        check(v(rows,MobileHistoryBrowser.Range.WEEK,null,null,null,"",null,null,0,20).entries.size()==2);
        check(v(rows,MobileHistoryBrowser.Range.LAST_7,null,null,null,"",null,null,0,20).entries.size()==4);
        check(v(rows,MobileHistoryBrowser.Range.LAST_30,null,null,null,"",null,null,0,20).entries.size()==4);
        check(v(rows,MobileHistoryBrowser.Range.CUSTOM,null,TODAY.minusDays(4),TODAY.minusDays(1),"",null,null,0,20).entries.size()==2);
        check(v(rows,MobileHistoryBrowser.Range.CUSTOM,null,TODAY,TODAY,"",null,null,0,20).entries.size()==2);
        MobileData.Dashboard dashboard=new MobileData.Dashboard(rows,TODAY,ZONE);
        MobileHistoryBrowser weekModal=v(rows,MobileHistoryBrowser.Range.CUSTOM,null,TODAY.minusDays(6),TODAY,"",null,null,0,20);
        check(weekModal.total.minutes==Arrays.stream(dashboard.dailyMinutes).sum()&&weekModal.total.count==Arrays.stream(dashboard.dailyCount).sum());
        for(int i=0;i<7;i++){
            LocalDate day=TODAY.minusDays(6-i);
            MobileHistoryBrowser modal=v(rows,MobileHistoryBrowser.Range.CUSTOM,null,day,day,"",null,null,0,20);
            check(modal.total.minutes==dashboard.dailyMinutes[i]&&modal.total.count==dashboard.dailyCount[i]);
        }
        check(!v(rows,MobileHistoryBrowser.Range.CUSTOM,null,TODAY,TODAY.minusDays(1),"",null,null,0,20).window.valid);
        check(!v(rows,MobileHistoryBrowser.Range.CUSTOM,null,TODAY,TODAY.plusDays(1),"",null,null,0,20).window.valid);
        check(!v(rows,MobileHistoryBrowser.Range.CUSTOM,null,null,TODAY,"",null,null,0,20).window.valid);
        check(!v(rows,MobileHistoryBrowser.Range.DAY,TODAY.plusDays(10),null,null,"",null,null,0,20).window.canNext(TODAY));
        check(v(rows,MobileHistoryBrowser.Range.DAY,TODAY.minusDays(1),null,null,"",null,null,0,20).window.canNext(TODAY));
        check(MobileHistoryBrowser.Range.of(MobileHistory.Period.LAST_7)==MobileHistoryBrowser.Range.LAST_7);
        rows.remove(g2);check(all(rows,"",g2.id,null,0,20).entries.get(0).category.equals(MobileCategories.NONE));
        for(int i=0;i<25;i++)rows.add(session("2027-01-04T16:00:00Z",10,"","","",""));
        MobileHistoryBrowser p=all(rows,"",null,null,1,10);
        check(p.entries.size()==29&&p.pages==3&&p.first==10&&p.last==20&&p.pageEntries().size()==10);
        check(p.daily.get(TODAY).count==27&&p.daily.get(TODAY).minutes==325);
        p=all(rows,"",null,null,100,10);check(p.page==2&&p.first==20&&p.last==29);
        p=all(rows,"",null,null,-5,0);check(p.page==0&&p.size==20&&p.pages==2);
        p=all(rows,"nothing",null,null,2,100);check(p.page==0&&p.pages==1&&p.pageEntries().isEmpty()&&p.average()==0);
        check(all(rows,"",null,null,0,50).pageEntries().size()==29);
        // Reassemble paginated timeline groups. Day totals must reflect all filtered sessions,
        // not only the entries visible on the current page.
        p=all(rows,"",null,null,0,10);
        List<MobileHistoryBrowser.Entry> rebuilt=new ArrayList<>();
        for(int page=0;page<p.pages;page++){
            List<MobileHistoryBrowser.DayGroup> groups=p.pageDays(page);
            int visible=0;LocalDate previous=null;
            for(MobileHistoryBrowser.DayGroup group:groups){
                check(previous==null||previous.isAfter(group.day));previous=group.day;
                check(group.total==p.daily.get(group.day));
                check(group.partial()==(group.visible.size()<group.total.count));
                check(group.visible.stream().allMatch(e->e.day.equals(group.day)));
                visible+=group.visible.size();rebuilt.addAll(group.visible);
            }
            check(visible==Math.min(p.size,p.entries.size()-page*p.size));
        }
        check(rebuilt.equals(p.entries));
        check(p.pageDays(0).size()==1&&p.pageDays(0).get(0).partial());
        check(p.pageDays(2).size()==3&&p.pageDays(2).get(0).visible.size()==7&&p.pageDays(2).get(0).total.count==27);
        check(p.pageDays(-10).get(0).visible.equals(p.pageDays(0).get(0).visible));
        check(p.pageDays(100).get(0).visible.equals(p.pageDays(2).get(0).visible));
        check(all(rows,"nothing",null,null,2,100).pageDays(0).isEmpty());
        MobileHistoryBrowser filtered=all(rows,"codigo",g.id,"Antiga",0,20);
        check(filtered.pageDays(0).size()==1&&!filtered.pageDays(0).get(0).partial()&&filtered.pageDays(0).get(0).total.minutes==50);
        try{p.pageDays(0).clear();throw new AssertionError("Mutable groups");}catch(UnsupportedOperationException expected){n++;}
        try{p.pageDays(0).get(0).visible.clear();throw new AssertionError("Mutable entries");}catch(UnsupportedOperationException expected){n++;}
        System.out.println("MobileHistoryBrowser: "+n+" checks OK");
    }
}

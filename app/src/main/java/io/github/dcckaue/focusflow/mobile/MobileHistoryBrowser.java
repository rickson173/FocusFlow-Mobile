package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;
import java.util.function.Function;

/** Read-only history browser. Date bounds are inclusive in the UI; filtering uses an exclusive end. */
final class MobileHistoryBrowser {
    enum Range {
        ALL(null), DAY(MobileHistory.Period.DAY), YESTERDAY(null), WEEK(MobileHistory.Period.WEEK),
        MONTH(MobileHistory.Period.MONTH), YEAR(MobileHistory.Period.YEAR),
        LAST_7(MobileHistory.Period.LAST_7), LAST_30(MobileHistory.Period.LAST_30), CUSTOM(null);
        final MobileHistory.Period period;
        Range(MobileHistory.Period p){period=p;}
        static Range of(MobileHistory.Period p){return valueOf(p.name());}
    }
    static final int[] SIZES={10,20,50,100};
    static int validSize(int size){for(int n:SIZES)if(n==size)return size;return 20;}
    static final class Window {
        final LocalDate from,until,anchor;
        final boolean valid;
        Window(Range range,LocalDate requested,LocalDate customFrom,LocalDate customTo,LocalDate today){
            anchor=requested==null||requested.isAfter(today)?today:requested;
            if(range==Range.ALL){from=null;until=today.plusDays(1);valid=true;}
            else if(range==Range.CUSTOM){from=customFrom;valid=customFrom!=null&&customTo!=null&&!customFrom.isAfter(customTo)&&!customTo.isAfter(today);until=valid?customTo.plusDays(1):null;}
            else if(range==Range.YESTERDAY){from=today.minusDays(1);until=today;valid=true;}
            else{from=range.period.start(anchor);LocalDate end=range.period.end(anchor);until=end.isAfter(today.plusDays(1))?today.plusDays(1):end;valid=true;}
        }
        boolean contains(LocalDate d){return valid&&(from==null||!d.isBefore(from))&&d.isBefore(until);}
        boolean canNext(LocalDate today){return valid&&until.isBefore(today.plusDays(1));}
    }
    static final class Entry {
        final MobileData.Entity session;
        final LocalDate day;
        final String category;
        Entry(MobileData.Entity session,LocalDate day,String category){this.session=session;this.day=day;this.category=category;}
    }
    /** A visible group in one page, with totals for the complete filtered day. */
    static final class DayGroup {
        final LocalDate day;
        final MobileHistory.Total total;
        final List<Entry> visible;
        DayGroup(LocalDate day,MobileHistory.Total total,List<Entry> visible){
            this.day=day;this.total=total;this.visible=Collections.unmodifiableList(new ArrayList<>(visible));
        }
        boolean partial(){return visible.size()<total.count;}
    }
    final Window window;
    final List<Entry> entries;
    final List<MobileData.Entity> all;
    final Map<LocalDate,MobileHistory.Total> daily=new LinkedHashMap<>();
    final MobileHistory.Total total=new MobileHistory.Total();
    final int page,size,pages,first,last;
    MobileHistoryBrowser(List<MobileData.Entity> rows,Range range,LocalDate anchor,LocalDate customFrom,LocalDate customTo,
                         LocalDate today,ZoneId zone,String query,String goal,String category,
                         Function<String,String> resolve,Function<String,String> label,int requestedPage,int pageSize){
        window=new Window(range,anchor,customFrom,customTo,today);
        Map<String,MobileData.Entity> tasks=new HashMap<>(),goals=new HashMap<>();
        for(MobileData.Entity e:rows)if(!e.deleted()){
            if(MobileData.TASK.equals(e.type))tasks.put(e.id,e);
            else if(MobileData.GOAL.equals(e.type))goals.put(e.id,e);
        }
        all=MobileHistory.sessions(rows);
        String q=MobilePlanning.normalize(query),wanted=category==null?null:resolve.apply(category);
        List<Entry> out=new ArrayList<>();
        for(MobileData.Entity e:all){
            LocalDate day=MobileHistory.date(e,zone);
            if(!window.contains(day)||goal!=null&&!goal.equals(e.field("goal")))continue;
            String cat=category(e,tasks,goals,resolve);
            if(wanted!=null&&!wanted.equals(cat))continue;
            if(!MobilePlanning.normalize(e.field("taskName")+" "+e.field("goalName")+" "+label.apply(cat)).contains(q))continue;
            out.add(new Entry(e,day,cat));total.add(e,zone);daily.computeIfAbsent(day,k->new MobileHistory.Total()).add(e,zone);
        }
        entries=Collections.unmodifiableList(out);size=validSize(pageSize);pages=MobileHistory.pages(entries.size(),size);
        page=Math.max(0,Math.min(requestedPage,pages-1));first=page*size;last=(int)Math.min(entries.size(),(long)first+size);
    }
    static String category(MobileData.Entity session,Map<String,MobileData.Entity> tasks,Map<String,MobileData.Entity> goals,Function<String,String> resolve){
        MobileData.Entity task=tasks.get(session.field("task")),goal=goals.get(session.field("goal"));
        String cat=resolve.apply(task==null?MobileCategories.NONE:task.field("category"));
        if(cat==null||cat.isEmpty()||MobileCategories.NONE.equals(cat))cat=resolve.apply(goal==null?MobileCategories.NONE:goal.field("category"));
        return cat==null||cat.isEmpty()?MobileCategories.NONE:cat;
    }
    long average(){return total.count==0?0:Math.round((double)total.minutes/total.count);}
    List<DayGroup> pageDays(int requestedPage){
        int index=Math.max(0,Math.min(requestedPage,pages-1));
        int start=index*size,end=(int)Math.min(entries.size(),(long)start+size);
        Map<LocalDate,List<Entry>> groups=new LinkedHashMap<>();
        for(Entry entry:entries.subList(start,end))groups.computeIfAbsent(entry.day,k->new ArrayList<>()).add(entry);
        List<DayGroup> result=new ArrayList<>();
        for(Map.Entry<LocalDate,List<Entry>> group:groups.entrySet())result.add(new DayGroup(group.getKey(),daily.get(group.getKey()),group.getValue()));
        return Collections.unmodifiableList(result);
    }
    List<Entry> pageEntries(){return entries.subList(first,last);}
}

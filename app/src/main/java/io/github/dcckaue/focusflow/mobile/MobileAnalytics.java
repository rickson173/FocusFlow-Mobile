package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Read-only comparable period statistics using locally dated completed sessions. */
final class MobileAnalytics {
    static final class Range {
        final MobileHistory.Period period;
        final LocalDate anchor,from,until,nominalUntil,priorFrom,priorUntil;
        Range(MobileHistory.Period period,LocalDate anchor,LocalDate today){
            this.period=period;this.anchor=anchor.isAfter(today)?today:anchor;
            from=period.start(this.anchor);nominalUntil=period.end(this.anchor);
            until=nominalUntil.isAfter(today.plusDays(1))?today.plusDays(1):nominalUntil;
            LocalDate earlier=period.move(this.anchor,-1);priorFrom=period.start(earlier);
            long elapsed=ChronoUnit.DAYS.between(from,until);
            LocalDate candidate=priorFrom.plusDays(elapsed);
            priorUntil=!nominalUntil.isAfter(today.plusDays(1))||candidate.isAfter(from)?from:candidate;
        }
        boolean canNext(LocalDate today){return nominalUntil.isBefore(today.plusDays(1));}
    }
    /** Absolute variation and optional percentage; zero previous focus has no percentage baseline. */
    static final class Change {
        final long current,previous,delta;
        final Long percent;
        Change(long current,long previous){
            this.current=current;this.previous=previous;delta=current-previous;
            percent=previous==0?null:(delta<0?-1L:1L)*Math.round(100d*Math.abs(delta)/previous);
        }
    }
    /** A group's fraction of the selected period's focus time, not of its session count. */
    static long sharePercent(long minutes,long total){return total<=0?0:Math.round(100d*minutes/total);}
    static final class Group {
        final String id,name,category;long minutes,count,millis;
        Group(String id,String name,String category){this.id=id;this.name=name;this.category=category;}
    }
    static final class Compliance {
        long achieved,periods;
        long percent(){return periods==0?0:Math.round(100.0*achieved/periods);}
    }
    static final class Point {
        final LocalDate from,until;long minutes,count,millis;
        Point(LocalDate from,LocalDate until){this.from=from;this.until=until;}
    }
    final Range range;
    final List<MobileData.Entity> sessions,selected,prior;
    final MobileHistory.Total total,previous;
    final List<Group> groups;
    final List<Point> chart;
    final Compliance compliance,previousCompliance;

    MobileAnalytics(List<MobileData.Entity> records,MobileHistory.Period period,LocalDate anchor,LocalDate today,ZoneId zone){
        range=new Range(period,anchor,today);
        List<MobileData.Entity> all=MobileHistory.sessions(records);
        all.removeIf(e->MobileHistory.date(e,zone).isAfter(today));
        sessions=Collections.unmodifiableList(all);
        selected=MobileHistory.filter(sessions,range.from,range.until,zone,"",null);
        prior=MobileHistory.filter(sessions,range.priorFrom,range.priorUntil,zone,"",null);
        total=MobileHistory.total(selected,zone);previous=MobileHistory.total(prior,zone);
        groups=groups(selected,records);chart=points(selected,range,zone);
        // Today is still in progress; only closed, stable goal periods are scored.
        compliance=compliance(records,sessions,range.from,min(range.until,today),zone);
        previousCompliance=compliance(records,sessions,range.priorFrom,min(range.priorUntil,today),zone);
    }
    static LocalDate min(LocalDate a,LocalDate b){return a.isBefore(b)?a:b;}
    static List<Group> groups(List<MobileData.Entity> selected,List<MobileData.Entity> records){
        Map<String,MobileData.Entity> goals=new HashMap<>();
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type))goals.put(e.id,e);
        Map<String,Group> map=new LinkedHashMap<>();
        for(MobileData.Entity e:selected){
            String id=e.field("goal");MobileData.Entity goal=goals.get(id);
            Group g=map.computeIfAbsent(id,key->new Group(key,goal==null?e.field("goalName"):goal.field("name"),goal==null?MobileCategories.NONE:goal.field("category")));
            if(!MobileFreeFocus.isFree(e))g.count++;g.millis+=MobileFreeFocus.millis(e);g.minutes=g.millis/60000;
        }
        List<Group> out=new ArrayList<>(map.values());out.sort(Comparator.comparingLong((Group g)->g.minutes).reversed().thenComparing(g->MobilePlanning.normalize(g.name)).thenComparing(g->g.id));return out;
    }
    static List<Point> points(List<MobileData.Entity> selected,Range range,ZoneId zone){
        List<Point> out=new ArrayList<>();Map<LocalDate,Point> byDate=new HashMap<>();
        boolean monthly=range.period==MobileHistory.Period.YEAR;
        for(LocalDate day=range.from;day.isBefore(range.until);){
            LocalDate end=min(monthly?day.plusMonths(1):day.plusDays(1),range.until);Point point=new Point(day,end);out.add(point);
            for(LocalDate d=day;d.isBefore(end);d=d.plusDays(1))byDate.put(d,point);day=end;
        }
        for(MobileData.Entity e:selected){Point p=byDate.get(MobileHistory.date(e,zone));if(p!=null){if(!MobileFreeFocus.isFree(e))p.count++;p.millis+=MobileFreeFocus.millis(e);p.minutes=p.millis/60000;}}
        return out;
    }
    /** Aggregate adjacent chart points to a readable maximum without losing totals or dates. */
    static List<Point> compactPoints(List<Point> points,int limit){
        if(limit<1)throw new IllegalArgumentException("limit");
        if(points.size()<=limit)return new ArrayList<>(points);
        int step=(points.size()+limit-1)/limit;
        List<Point> out=new ArrayList<>();
        for(int i=0;i<points.size();i+=step){
            int end=Math.min(i+step,points.size());
            Point combined=new Point(points.get(i).from,points.get(end-1).until);
            for(int j=i;j<end;j++){combined.millis+=points.get(j).millis==0?points.get(j).minutes*60000:points.get(j).millis;combined.minutes=combined.millis/60000;combined.count+=points.get(j).count;}
            out.add(combined);
        }
        return out;
    }
    /** Like desktop: only complete periods with unchanged revisions for currently active goals. */
    static Compliance compliance(List<MobileData.Entity> records,List<MobileData.Entity> sessions,LocalDate from,LocalDate until,ZoneId zone){
        Compliance result=new Compliance();if(!from.isBefore(until))return result;
        Map<String,Map<LocalDate,Integer>> counts=new HashMap<>();
        for(MobileData.Entity e:sessions){if(MobileFreeFocus.isFree(e))continue;LocalDate d=MobileHistory.date(e,zone);if(d.isBefore(from)||!d.isBefore(until)||e.field("goal").isEmpty())continue;
            counts.computeIfAbsent(e.field("goal"),id->new HashMap<>()).merge(d,1,Integer::sum);}
        for(MobileData.Entity goal:MobilePlanning.focusGoals(records)){
            TreeMap<LocalDate,MobileGoalDetails.Revision> revisions=new TreeMap<>();
            for(String raw:goal.field("revisions").split(";")){String[] a=raw.split(",");LocalDate d=LocalDate.parse(a[0]);revisions.put(d,new MobileGoalDetails.Revision(d,Integer.parseInt(a[1]),a[2]));}
            Map<LocalDate,Integer> goalCounts=counts.getOrDefault(goal.id,Collections.emptyMap());
            for(LocalDate d=from;d.isBefore(until);d=d.plusDays(1)){
                Map.Entry<LocalDate,MobileGoalDetails.Revision> entry=revisions.floorEntry(d);if(entry==null)continue;
                MobileGoalDetails.Revision r=entry.getValue();
                MobileHistory.Period period="DAILY".equals(r.period)?MobileHistory.Period.DAY:"MONTHLY".equals(r.period)?MobileHistory.Period.MONTH:MobileHistory.Period.WEEK;
                if(!period.start(d).equals(d))continue;LocalDate end=period.end(d);
                if(end.isAfter(until))continue;
                LocalDate nextRevision=revisions.higherKey(d);if(nextRevision!=null&&nextRevision.isBefore(end))continue;
                result.periods++;long count=0;
                for(LocalDate day=d;day.isBefore(end);day=day.plusDays(1))count+=goalCounts.getOrDefault(day,0);
                if(count>=r.target)result.achieved++;
            }
        }
        return result;
    }
    static Map<LocalDate,MobileHistory.Total> yearDays(List<MobileData.Entity> sessions,int year,ZoneId zone,LocalDate today){
        Map<LocalDate,MobileHistory.Total> days=new TreeMap<>();
        for(MobileData.Entity e:sessions){LocalDate day=MobileHistory.date(e,zone);if(day.getYear()==year&&!day.isAfter(today))days.computeIfAbsent(day,k->new MobileHistory.Total()).add(e,zone);}
        return days;
    }
    /** Week-major annual grid; null padding keeps Mondays at row zero. */
    static List<LocalDate> yearGrid(int year){
        LocalDate first=LocalDate.of(year,1,1),end=first.plusYears(1);
        List<LocalDate> cells=new ArrayList<>();
        for(int i=1;i<first.getDayOfWeek().getValue();i++)cells.add(null);
        for(LocalDate day=first;day.isBefore(end);day=day.plusDays(1))cells.add(day);
        while(cells.size()%7!=0)cells.add(null);
        return cells;
    }
    static int heatLevel(long minutes){return minutes<=0?0:minutes<50?1:minutes<100?2:minutes<200?3:4;}
}

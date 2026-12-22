package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.time.temporal.*;
import java.util.*;

/** Read-only statistics over completed SESSION heads, in the user's local time zone. */
final class MobileHistory {
    enum Period {
        DAY("Dia"), WEEK("Semana"), MONTH("Mês"), YEAR("Ano"), LAST_7("Últimos 7 dias"), LAST_30("Últimos 30 dias");
        final String label; Period(String label){this.label=label;}
        LocalDate start(LocalDate anchor){switch(this){case WEEK:return anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));case MONTH:return anchor.withDayOfMonth(1);case YEAR:return anchor.withDayOfYear(1);case LAST_7:return anchor.minusDays(6);case LAST_30:return anchor.minusDays(29);default:return anchor;}}
        LocalDate end(LocalDate anchor){LocalDate d=start(anchor);switch(this){case WEEK:case LAST_7:return d.plusWeeks(1);case MONTH:return d.plusMonths(1);case YEAR:return d.plusYears(1);case LAST_30:return d.plusDays(30);default:return d.plusDays(1);}}
        LocalDate move(LocalDate anchor,int n){switch(this){case WEEK:case LAST_7:return anchor.plusWeeks(n);case MONTH:return anchor.plusMonths(n);case YEAR:return anchor.plusYears(n);case LAST_30:return anchor.plusDays(30L*n);default:return anchor.plusDays(n);}}
    }
    static final class Total {long minutes,count,pomodoros,freeCount,freeMillis,totalMillis;final Set<LocalDate> dates=new HashSet<>();void add(MobileData.Entity e,ZoneId zone){long ms=MobileFreeFocus.millis(e);totalMillis+=ms;minutes=totalMillis/60000;count++;if(MobileFreeFocus.isFree(e)){freeCount++;freeMillis+=ms;}else pomodoros++;dates.add(date(e,zone));}}
    static final class Bucket {final LocalDate from,until;final Total total=new Total();Bucket(LocalDate f,LocalDate u){from=f;until=u;}}
    static final class GoalProgress {final LocalDate from,until;final int target;final long count,minutes;final boolean partial;GoalProgress(LocalDate f,LocalDate u,int t,long c,long m,boolean p){from=f;until=u;target=t;count=c;minutes=m;partial=p;}}
    static LocalDate date(MobileData.Entity e,ZoneId zone){return Instant.parse(e.field("end")).atZone(zone).toLocalDate();}
    static List<MobileData.Entity> sessions(List<MobileData.Entity> rows){List<MobileData.Entity> out=new ArrayList<>();for(MobileData.Entity e:rows)if(!e.deleted()&&MobileData.SESSION.equals(e.type))out.add(e);out.sort(Comparator.comparing((MobileData.Entity e)->Instant.parse(e.field("end"))).reversed().thenComparing(e->e.id));return out;}
    static List<MobileData.Entity> filter(List<MobileData.Entity> sessions,LocalDate from,LocalDate until,ZoneId zone,String query,String goal){List<MobileData.Entity> out=new ArrayList<>();String q=MobilePlanning.normalize(query);for(MobileData.Entity e:sessions){LocalDate d=date(e,zone);if(d.isBefore(from)||!d.isBefore(until))continue;if(goal!=null&&!goal.equals(e.field("goal")))continue;if(!MobilePlanning.normalize(e.field("taskName")+" "+e.field("goalName")).contains(q))continue;out.add(e);}return out;}
    static Total total(List<MobileData.Entity> sessions,ZoneId zone){Total t=new Total();for(MobileData.Entity e:sessions)t.add(e,zone);return t;}
    static Map<LocalDate,Total> daily(List<MobileData.Entity> sessions,YearMonth month,ZoneId zone){Map<LocalDate,Total> out=new TreeMap<>();for(MobileData.Entity e:sessions){LocalDate d=date(e,zone);if(YearMonth.from(d).equals(month))out.computeIfAbsent(d,k->new Total()).add(e,zone);}return out;}
    static int level(long minutes){return minutes<=0?0:minutes<25?1:minutes<50?2:minutes<100?3:4;}
    static List<Bucket> buckets(List<MobileData.Entity> sessions,LocalDate from,LocalDate until,ZoneId zone){long days=ChronoUnit.DAYS.between(from,until);if(days<1||days>366)throw new IllegalArgumentException("Período inválido");int size=(int)((days+6)/7);List<Bucket> out=new ArrayList<>();for(LocalDate d=from;d.isBefore(until);d=d.plusDays(size)){LocalDate u=d.plusDays(size);out.add(new Bucket(d,u.isAfter(until)?until:u));}for(MobileData.Entity e:sessions){LocalDate d=date(e,zone);long delta=ChronoUnit.DAYS.between(from,d);if(delta>=0&&delta<days)out.get((int)(delta/size)).total.add(e,zone);}return out;}
    static GoalProgress progress(MobileData.Entity goal,List<MobileData.Entity> sessions,LocalDate today,ZoneId zone){LocalDate revision=null;int target=0;String period="";for(String raw:goal.field("revisions").split(";")){String[] a=raw.split(",");LocalDate d=LocalDate.parse(a[0]);if(!d.isAfter(today)&&(revision==null||d.isAfter(revision))){revision=d;target=Integer.parseInt(a[1]);period=a[2];}}if(revision==null)return null;Period p="DAILY".equals(period)?Period.DAY:"MONTHLY".equals(period)?Period.MONTH:Period.WEEK;LocalDate start=p.start(today),until=p.end(today);boolean partial=revision.isAfter(start);LocalDate from=partial?revision:start;Total t=total(filter(sessions,from,today.plusDays(1),zone,"",goal.id),zone);return new GoalProgress(from,until,target,t.pomodoros,t.minutes,partial);}
    static int pages(int count,int size){if(size<1||count<0)throw new IllegalArgumentException();return Math.max(1,(int)((count+(long)size-1)/size));}
    private MobileHistory(){}
}

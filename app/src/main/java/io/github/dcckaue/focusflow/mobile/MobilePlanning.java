package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.text.Normalizer;
import java.util.*;

/** Planning helpers, portable to desktop; retains Desktop 082 payload keys. */
final class MobilePlanning {
    private MobilePlanning(){}
    static final String[] STATUSES={"Todas","Pendentes","Concluídas","Atrasadas"};
    static final String[] PRIORITIES={"BAIXA","NORMAL","ALTA"};
    static final String[] PERIODS={"DAILY","WEEKLY","MONTHLY"};
    static String periodLabel(String p){return "DAILY".equals(p)?"Diária":"MONTHLY".equals(p)?"Mensal":"Semanal";}
    static String priorityLabel(String p){return "ALTA".equals(p)?"Alta":"BAIXA".equals(p)?"Baixa":"Normal";}
    static boolean done(MobileData.Entity e){return "true".equals(e.field("done"));}
    static boolean archived(MobileData.Entity e){return "true".equals(e.field("archived"));}
    static boolean overdue(MobileData.Entity e,LocalDate today){return !done(e)&&!e.field("due").isEmpty()&&LocalDate.parse(e.field("due")).isBefore(today);}
    static boolean matchesStatus(MobileData.Entity e,int status,LocalDate today){
        if(status==1)return !done(e);
        if(status==2)return done(e);
        if(status==3)return overdue(e,today);
        return status==0;
    }
    /** Counts within the current non-status filters; overdue is a subset of pending. */
    static int[] statusCounts(List<MobileData.Entity> matching,LocalDate today){
        int[] counts=new int[4];
        for(MobileData.Entity e:matching){
            if(e.deleted()||!MobileData.TASK.equals(e.type))continue;
            counts[0]++;
            if(done(e))counts[2]++;else{counts[1]++;if(overdue(e,today))counts[3]++;}
        }
        return counts;
    }
    static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).trim();}
    static String category(String s){String v=s.trim();if(v.length()>80)throw new IllegalArgumentException("Categoria de até 80 caracteres");return v.isEmpty()?"Sem categoria":v;}
    static String goalName(List<MobileData.Entity> rows,String id){if(id.isEmpty())return "Sem objetivo";for(MobileData.Entity e:rows)if(MobileData.GOAL.equals(e.type)&&e.id.equals(id)&&!e.deleted())return e.field("name");return "Objetivo indisponível";}
    static List<String> categories(List<MobileData.Entity> rows){Set<String> out=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);out.addAll(MobileCategories.defaultIds());for(MobileData.Entity e:rows)if(!e.deleted()&&(MobileData.TASK.equals(e.type)||MobileData.GOAL.equals(e.type))&&!e.field("category").isEmpty())out.add(e.field("category"));return new ArrayList<>(out);}
    static Map<String,String> task(MobileData.Entity old,String title,String description,String category,String goal,LocalDate due,String priority){
        if((title.trim().length()>120&&(old==null||!title.trim().equals(old.field("title"))))||(description.length()>2000&&(old==null||!description.equals(old.field("description")))))throw new IllegalArgumentException("Título até 120 e descrição até 2000 caracteres");
        Map<String,String> m=MobileData.task(title);m.put("description",old!=null&&description.equals(old.field("description"))?description:description.trim());m.put("category",old!=null&&category.equals(old.field("category"))?category:category(category));m.put("goal",goal);m.put("due",due==null?"":due.toString());m.put("priority",priority);if(old!=null)m.put("done",old.field("done"));MobileData.validate(MobileData.TASK,m);return m;
    }
    static Map<String,String> goal(MobileData.Entity old,String name,String description,String category,int target,String period,LocalDate date){
        if((name.trim().length()>120&&(old==null||!name.trim().equals(old.field("name"))))||(description.length()>2000&&(old==null||!description.equals(old.field("description")))))throw new IllegalArgumentException("Nome até 120 e descrição até 2000 caracteres");
        Map<String,String> m=MobileData.goal(name,target,date);m.put("description",old!=null&&description.equals(old.field("description"))?description:description.trim());m.put("category",old!=null&&category.equals(old.field("category"))?category:category(category));m.put("period",period);
        TreeMap<LocalDate,String> revs=new TreeMap<>();if(old!=null){m.put("archived",old.field("archived"));for(String r:old.field("revisions").split(";"))revs.put(LocalDate.parse(r.split(",")[0]),r);}
        if(old==null||!old.field("target").equals(Integer.toString(target))||!old.field("period").equals(period))revs.put(date,date+","+target+","+period);
        m.put("revisions",String.join(";",revs.values()));MobileData.validate(MobileData.GOAL,m);return m;
    }
    static List<MobileData.Entity> tasks(List<MobileData.Entity> rows,String query,int status,String category,String priority,LocalDate selected,LocalDate today){
        return tasks(rows,query,status,category,priority,selected,today,java.util.function.Function.identity());
    }
    static List<MobileData.Entity> tasks(List<MobileData.Entity> rows,String query,int status,String category,String priority,LocalDate selected,LocalDate today,java.util.function.Function<String,String> categoryLabel){
        return tasks(rows,query,status,category,priority,selected,today,categoryLabel,java.util.function.Function.identity());
    }
    static List<MobileData.Entity> tasks(List<MobileData.Entity> rows,String query,int status,String category,String priority,LocalDate selected,LocalDate today,java.util.function.Function<String,String> categoryLabel,java.util.function.Function<String,String> resolveCategory){
        List<MobileData.Entity> out=new ArrayList<>();String q=normalize(query);
        for(MobileData.Entity e:rows){if(e.deleted()||!MobileData.TASK.equals(e.type))continue;
            if(!matchesStatus(e,status,today))continue;
            if(!category.isEmpty()&&!resolveCategory.apply(category).equalsIgnoreCase(resolveCategory.apply(e.field("category"))))continue;if(!priority.isEmpty()&&!priority.equals(e.field("priority")))continue;
            if(selected!=null&&!selected.toString().equals(e.field("due")))continue;
            if(!normalize(e.field("title")+" "+e.field("description")+" "+e.field("category")+" "+categoryLabel.apply(e.field("category"))+" "+goalName(rows,e.field("goal"))).contains(q))continue;out.add(e);
        }
        out.sort(Comparator.comparing(MobilePlanning::done).thenComparing(e->e.field("due").isEmpty()?"9999-99-99":e.field("due")).thenComparingInt(e->"ALTA".equals(e.field("priority"))?0:"NORMAL".equals(e.field("priority"))?1:2).thenComparing(e->normalize(e.field("title"))).thenComparing(e->e.id));return out;
    }
    /** Match Desktop: only active goals and unfinished tasks for the selected goal. */
    static List<MobileData.Entity> focusGoals(List<MobileData.Entity> rows){
        List<MobileData.Entity> out=new ArrayList<>();for(MobileData.Entity e:rows)if(!e.deleted()&&MobileData.GOAL.equals(e.type)&&!archived(e))out.add(e);return out;
    }
    static List<MobileData.Entity> focusTasks(List<MobileData.Entity> rows,String goal){
        List<MobileData.Entity> out=new ArrayList<>();for(MobileData.Entity e:rows)if(!e.deleted()&&MobileData.TASK.equals(e.type)&&!done(e)&&Objects.equals(goal,e.field("goal")))out.add(e);return out;
    }
    static MobileData.Entity focusSelection(List<MobileData.Entity> choices,String id){
        if(id.isEmpty())return null;for(MobileData.Entity e:choices)if(e.id.equals(id))return e;throw new IllegalStateException("Seleção alterada. Escolha novamente.");
    }
    static int monthOffset(YearMonth m){return m.atDay(1).getDayOfWeek().getValue()%7;}
    static Map<LocalDate,Integer> dueCounts(List<MobileData.Entity> rows,YearMonth month){Map<LocalDate,Integer> out=new HashMap<>();for(MobileData.Entity e:rows)if(!e.deleted()&&MobileData.TASK.equals(e.type)&&!e.field("due").isEmpty()){LocalDate d=LocalDate.parse(e.field("due"));if(YearMonth.from(d).equals(month))out.merge(d,1,Integer::sum);}return out;}
    static boolean linked(List<MobileData.Entity> rows,String goal){for(MobileData.Entity e:rows)if(!e.deleted()&&MobileData.TASK.equals(e.type)&&goal.equals(e.field("goal")))return true;return false;}
}

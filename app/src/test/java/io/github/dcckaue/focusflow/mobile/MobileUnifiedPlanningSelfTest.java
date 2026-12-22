package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

public final class MobileUnifiedPlanningSelfTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    static MobileData.Entity goal(String name,boolean archived,LocalDate today){
        return MobileDashboardSnapshotSelfTest.goal(name,today,archived);
    }
    static MobileData.Entity task(String title,String goal,String category,LocalDate due,String priority,boolean done){
        Map<String,String> f=MobilePlanning.task(null,title,"",category,goal,due,priority);f.put("done",Boolean.toString(done));
        return MobileDashboardSnapshotSelfTest.entity(MobileData.TASK,f);
    }
    static MobileUnifiedPlanning view(List<MobileData.Entity> rows,String query,int status,String category,String priority,LocalDate date,boolean archived,LocalDate today){
        return new MobileUnifiedPlanning(rows,query,status,category,priority,date,archived,today,Function.identity(),Function.identity());
    }
    static void exactlyOnce(MobileUnifiedPlanning v){
        List<MobileData.Entity> grouped=new ArrayList<>(v.standalone);grouped.addAll(v.unavailable);
        for(MobileUnifiedPlanning.GoalGroup g:v.goals)grouped.addAll(g.tasks);
        check(grouped.size()==v.matching.size()&&new HashSet<>(grouped).size()==grouped.size()&&new HashSet<>(grouped).equals(new HashSet<>(v.matching)));
    }
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,22);
        MobileData.Entity a=goal("Álgebra",false,today),b=goal("Projeto",false,today),c=goal("Arquivo",true,today),d=goal("Outro arquivo",true,today);
        MobileData.Entity late=task("Revisar",b.id,"Trabalho",today.minusDays(1),"ALTA",false),linked=task("Ler",a.id,"Estudo",today,"NORMAL",false),
            free=task("Mercado","","Pessoal",null,"NORMAL",false),done=task("Exercício",b.id,"Trabalho",today,"ALTA",true),
            archived=task("Arquivado",c.id,"Estudo",null,"NORMAL",false),lost=task("Órfã",UUID.randomUUID().toString(),"Estudo",today,"NORMAL",false);
        MobileData.Entity deleted=MobileDashboardSnapshotSelfTest.entity(MobileData.TASK,null);
        List<MobileData.Entity> rows=Arrays.asList(a,b,c,d,late,linked,free,done,archived,lost,deleted);
        MobileUnifiedPlanning v=view(rows,"",1,"","",null,false,today);
        check(v.matching.size()==5&&v.standalone.equals(Collections.singletonList(free))&&v.unavailable.equals(Collections.singletonList(lost)));
        check(v.goals.size()==3&&v.activeGoals==2&&v.archivedGoals==1&&v.overdue==1);
        check(v.goals.get(0).goal==b&&v.goals.get(0).tasks.equals(Collections.singletonList(late))&&v.goals.get(0).overdue==1);
        check(v.goals.get(2).goal==c);exactlyOnce(v);
        v=view(rows,"",0,"","",null,true,today);check(v.matching.size()==6&&v.goals.size()==4&&v.goals.get(3).tasks.isEmpty());exactlyOnce(v);
        v=view(rows,"algebra",1,"","",null,false,today);check(v.goals.size()==1&&v.goals.get(0).goal==a&&v.matching.equals(Collections.singletonList(linked)));exactlyOnce(v);
        v=view(rows,"Revisar",1,"","",null,false,today);check(v.goals.size()==1&&v.goals.get(0).goal==b);exactlyOnce(v);
        v=view(rows,"",2,"","",null,false,today);check(v.goals.size()==1&&v.matching.equals(Collections.singletonList(done)));exactlyOnce(v);
        v=view(rows,"",3,"","",null,false,today);check(v.goals.size()==1&&v.matching.equals(Collections.singletonList(late)));exactlyOnce(v);
        v=view(rows,"",1,"Trabalho","ALTA",null,false,today);check(v.goals.size()==1&&v.goals.get(0).goal==b);exactlyOnce(v);
        v=view(rows,"",1,"","",today,false,today);check(v.goals.size()==1&&v.matching.size()==2&&v.unavailable.size()==1);exactlyOnce(v);
        v=view(rows,"Não existe",1,"","",null,false,today);check(v.goals.isEmpty()&&v.matching.isEmpty());
        v=view(Arrays.asList(a,d),"",1,"","",null,false,today);check(v.goals.size()==1&&v.goals.get(0).tasks.isEmpty());
        System.out.println("MobileUnifiedPlanning: "+checks+" checks OK");
    }
}

package io.github.dcckaue.focusflow.mobile;
import java.time.*;
import java.util.*;
public final class MobilePlanningSelfTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Check "+checks);}
    static MobileData.Entity e(String type,Map<String,String> f){return new MobileData.Entity(type,UUID.randomUUID().toString(),1,UUID.randomUUID().toString(),MobileData.json(f));}
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,13);MobileData.Entity g=e(MobileData.GOAL,MobilePlanning.goal(null,"Inglês","Vocabulário","Estudo",5,"WEEKLY",today.minusDays(2)));
        MobileData.Entity a=e(MobileData.TASK,MobilePlanning.task(null,"Revisão","Verbo","Estudo",g.id,today.minusDays(1),"ALTA"));
        MobileData.Entity b=e(MobileData.TASK,MobilePlanning.task(null,"Organizar","","Trabalho","",today,"NORMAL"));
        Map<String,String> done=MobilePlanning.task(null,"Ler","","Leitura","",today,"BAIXA");done.put("done","true");MobileData.Entity c=e(MobileData.TASK,done);
        List<MobileData.Entity> rows=Arrays.asList(g,b,c,a);
        check(MobilePlanning.tasks(rows,"",0,"","",null,today).equals(Arrays.asList(a,b,c)));
        check(MobilePlanning.tasks(rows,"revisao",0,"","",null,today).equals(Collections.singletonList(a)));
        check(MobilePlanning.tasks(rows,"ingles",0,"","",null,today).equals(Collections.singletonList(a)));
        check(MobilePlanning.tasks(rows,"",1,"","",null,today).size()==2);
        check(MobilePlanning.tasks(rows,"",2,"","",null,today).equals(Collections.singletonList(c)));
        check(MobilePlanning.tasks(rows,"",3,"","",null,today).equals(Collections.singletonList(a)));
        check(MobilePlanning.tasks(rows,"",0,"Estudo","ALTA",null,today).equals(Collections.singletonList(a)));
        check(MobilePlanning.tasks(rows,"",0,"","",today,today).size()==2);
        check(MobilePlanning.tasks(rows,"",0,"","ALTA",today,today).isEmpty());
        check(Arrays.equals(MobilePlanning.statusCounts(rows,today),new int[]{3,2,1,1}));
        check(Arrays.equals(MobilePlanning.statusCounts(MobilePlanning.tasks(rows,"",0,"","",today,today),today),new int[]{2,1,1,0}));
        check(Arrays.equals(MobilePlanning.statusCounts(MobilePlanning.tasks(rows,"revisao",0,"Estudo","ALTA",null,today),today),new int[]{1,1,0,1}));
        check(Arrays.equals(MobilePlanning.statusCounts(Collections.emptyList(),today),new int[]{0,0,0,0}));
        check(MobilePlanning.matchesStatus(a,1,today)&&MobilePlanning.matchesStatus(a,3,today));
        check(!MobilePlanning.matchesStatus(c,3,today)&&!MobilePlanning.matchesStatus(b,3,today));
        check(MobilePlanning.dueCounts(rows,YearMonth.from(today)).get(today)==2);
        check(MobilePlanning.dueCounts(rows,YearMonth.from(today).plusMonths(1)).isEmpty());
        check(MobilePlanning.linked(rows,g.id));check(!MobilePlanning.linked(rows,UUID.randomUUID().toString()));
        check(MobilePlanning.monthOffset(YearMonth.of(2026,12))==2);check(MobilePlanning.monthOffset(YearMonth.of(2026,2))==0);
        check(MobilePlanning.task(c,"Ler livro","","Leitura","",null,"BAIXA").get("done").equals("true"));
        Map<String,String> change=MobilePlanning.goal(g,"Inglês","","Estudo",10,"MONTHLY",today);
        check(change.get("revisions").equals("2026-12-11,5,WEEKLY;2026-12-13,10,MONTHLY"));
        MobileData.Entity revised=e(MobileData.GOAL,change);check(MobilePlanning.goal(revised,"Outro","","Estudo",10,"MONTHLY",today.plusDays(1)).get("revisions").equals(change.get("revisions")));
        check(MobilePlanning.goal(revised,"Outro","","Estudo",2,"DAILY",today).get("revisions").equals("2026-12-11,5,WEEKLY;2026-12-13,2,DAILY"));
        check(MobilePlanning.categories(rows).containsAll(Arrays.asList("Estudo","Tecnologia","Sem categoria")));
        check(MobilePlanning.goalName(rows,g.id).equals("Inglês"));check(MobilePlanning.goalName(rows,UUID.randomUUID().toString()).equals("Objetivo indisponível"));
        check(MobileData.decode(MobileData.json(change)).equals(change));
        System.out.println("MobilePlanning: "+checks+" checks OK");
    }
}

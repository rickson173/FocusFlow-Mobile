package io.github.dcckaue.focusflow.mobile;
import java.io.*;
import java.util.*;
public final class MobileCategoriesSelfTest {
    public static void main(String[] args)throws Exception{
        Map<String,MobileCategories.Art> art=MobileCategories.readArt(new FileInputStream(args[0]));
        if(art.size()!=200||MobileCategories.defaultIds().size()!=11)throw new AssertionError("counts");
        if(!"graduation_cap".equals(MobileCategories.get("Estudo").icon)||!"#60a5fa".equals(MobileCategories.get("Trabalho").color))throw new AssertionError("metadata");
        String id="cat-"+UUID.randomUUID();
        if(!id.equals(MobileCategories.get(id).id)||MobileCategories.isDefault(id))throw new AssertionError("unknown ID");
        java.time.LocalDate today=java.time.LocalDate.of(2026,12,18);
        Map<String,String> task=MobilePlanning.task(null,"Test","",id,"",today,"NORMAL");
        if(!id.equals(task.get("category")))throw new AssertionError("unknown ID not preserved in task");
        MobileData.Entity entity=new MobileData.Entity(MobileData.TASK,UUID.randomUUID().toString(),1,UUID.randomUUID().toString(),MobileData.json(task));
        if(!MobilePlanning.categories(Collections.singletonList(entity)).contains(id))throw new AssertionError("unknown ID missing from picker");
        Map<String,String> goal=MobilePlanning.goal(null,"Goal","",id,5,"WEEKLY",today);
        if(!id.equals(goal.get("category")))throw new AssertionError("unknown ID not preserved in goal");
        if(!"tag".equals(MobileCategories.get(id).icon)||!MobileCategories.isDefault("Sem categoria"))throw new AssertionError("fallback");
        if(MobileCategories.search(art,"formatura").stream().noneMatch(a->a.id.equals("graduation_cap"))||MobileCategories.search(art,"graduation cap").stream().noneMatch(a->a.id.equals("graduation_cap")))throw new AssertionError("search");
        if(MobileCategories.search(art,"").size()!=200||!MobileCategories.search(art,"zzzzzzzzzzz").isEmpty())throw new AssertionError("search bounds");
        if(!"Graduation cap".equals(art.get("graduation_cap").label(true)))throw new AssertionError("label");
        try{MobileCategories.readArt(new ByteArrayInputStream("invalid".getBytes(java.nio.charset.StandardCharsets.UTF_8)));throw new AssertionError("bad art accepted");}catch(IOException expected){}
        System.out.println("MobileCategories: all checks passed");
    }
}

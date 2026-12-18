package io.github.dcckaue.focusflow.mobile;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** Unsaved goal form; revisions remain managed by MobilePlanning. */
final class MobileGoalDraft {
    final MobileData.Entity old;
    String name,description,category,amount,period;
    private final List<String> initial;
    MobileGoalDraft(MobileData.Entity old){
        this.old=old;
        name=old==null?"":old.field("name");description=old==null?"":old.field("description");category=old==null?MobileCategories.NONE:old.field("category");
        amount=old==null?"15":old.field("target");period=old==null?"WEEKLY":old.field("period");initial=snapshot();
    }
    private List<String> snapshot(){return Arrays.asList(name,description,category,amount,period);}
    boolean changed(){return !initial.equals(snapshot());}
    boolean validName(){return !name.trim().isEmpty()&&(name.trim().length()<=120||old!=null&&name.trim().equals(old.field("name")));}
    boolean validDescription(){return description.length()<=2000||old!=null&&description.equals(old.field("description"));}
    boolean validTarget(){try{int value=Integer.parseInt(amount);return value>=1&&value<=200;}catch(NumberFormatException ex){return false;}}
    int target(){if(!validTarget())throw new IllegalArgumentException("Invalid goal target");return Integer.parseInt(amount);}
    int step(int delta){long n;try{n=Long.parseLong(amount);}catch(NumberFormatException ex){n=1;}return (int)Math.max(1,Math.min(200,n+delta));}
    void applyTemplate(MobileTemplates.Template t,boolean english,Function<String,String> resolve){
        if(t.target<1||t.target>200||!Arrays.asList(MobilePlanning.PERIODS).contains(t.period))throw new IllegalArgumentException("Not a goal template");
        name=t.title(english);description=t.description(english);category=resolve.apply(t.category);amount=Integer.toString(t.target);period=t.period;
    }
    Map<String,String> fields(LocalDate now){
        if(!validName()||!validDescription()||!validTarget())throw new IllegalArgumentException("Invalid goal fields");
        return MobilePlanning.goal(old,name,description,category,target(),period,now);
    }
    static List<MobileData.Entity> filter(List<MobileData.Entity> rows,String query,String category,Function<String,String> label,Function<String,String> resolve){
        String q=MobilePlanning.normalize(query);List<MobileData.Entity> out=new ArrayList<>();
        for(MobileData.Entity e:rows){
            if(e.deleted()||!MobileData.GOAL.equals(e.type))continue;
            if(!category.isEmpty()&&!resolve.apply(category).equalsIgnoreCase(resolve.apply(e.field("category"))))continue;
            if(!MobilePlanning.normalize(e.field("name")+" "+e.field("description")+" "+e.field("category")+" "+label.apply(e.field("category"))).contains(q))continue;
            out.add(e);
        }
        out.sort(Comparator.<MobileData.Entity,String>comparing(e->MobilePlanning.normalize(e.field("name"))).thenComparing(e->e.id));
        return out;
    }
}

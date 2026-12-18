package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;

/** Unsaved editor state; storage continues to use the existing task event payload. */
final class MobileTaskDraft {
    final MobileData.Entity old;
    String title, description, category, goal, priority;
    LocalDate due;
    private final List<Object> initial;

    MobileTaskDraft(MobileData.Entity old, LocalDate suggestedDue) {
        this.old=old;
        title=old==null?"":old.field("title");
        description=old==null?"":old.field("description");
        category=old==null?MobileCategories.NONE:old.field("category");
        goal=old==null?"":old.field("goal");
        priority=old==null?"NORMAL":old.field("priority");
        due=old==null?suggestedDue:old.field("due").isEmpty()?null:LocalDate.parse(old.field("due"));
        initial=snapshot();
    }
    private List<Object> snapshot(){return Arrays.asList(title,description,category,goal,priority,due);}
    void applyTemplate(MobileTemplates.Template t,boolean english,java.util.function.Function<String,String> resolve){
        title=t.title(english);description=t.description(english);category=resolve.apply(t.category);priority=t.priority;
    }
    boolean changed(){return !initial.equals(snapshot());}
    boolean validTitle(){
        String trimmed=title.trim();
        return !trimmed.isEmpty()&&(trimmed.length()<=120||old!=null&&trimmed.equals(old.field("title")));
    }
    boolean validDescription(){return description.length()<=2000||old!=null&&description.equals(old.field("description"));}
    Map<String,String> fields(){
        if(!validTitle()||!validDescription())throw new IllegalArgumentException("Invalid task fields");
        return MobilePlanning.task(old,title,description,category,goal,due,priority);
    }
    static List<MobileData.Entity> goalOptions(List<MobileData.Entity> records,String current){
        List<MobileData.Entity> out=new ArrayList<>();
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type)&&(!MobilePlanning.archived(e)||e.id.equals(current)))out.add(e);
        out.sort(Comparator.comparing(e->MobilePlanning.normalize(e.field("name"))));
        return out;
    }
}

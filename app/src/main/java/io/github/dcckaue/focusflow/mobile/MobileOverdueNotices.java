package io.github.dcckaue.focusflow.mobile;

import java.util.*;

/** Local notification preferences only. Never alters a task record or its overdue status. */
final class MobileOverdueNotices {
    static String key(MobileData.Entity task){return task.id+"|"+task.field("due");}
    static Set<String> retain(Set<String> dismissed,List<MobileData.Entity> overdue){
        Set<String> keys=new HashSet<>();
        for(MobileData.Entity task:overdue)if(dismissed.contains(key(task)))keys.add(key(task));
        return keys;
    }
    static List<MobileData.Entity> visible(List<MobileData.Entity> overdue,Set<String> dismissed){
        List<MobileData.Entity> out=new ArrayList<>();
        for(MobileData.Entity task:overdue)if(!dismissed.contains(key(task)))out.add(task);
        return out;
    }
    static Set<String> dismiss(Set<String> dismissed,List<MobileData.Entity> tasks){
        Set<String> next=new HashSet<>(dismissed);for(MobileData.Entity task:tasks)next.add(key(task));return next;
    }
    private MobileOverdueNotices(){}
}

package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;

/** Mobile list sections. Input order inside each section is the Planning sort order. */
final class MobileTaskGroups {
    enum Group { OVERDUE,TODAY,UPCOMING,UNDATED,COMPLETED }
    static Group group(MobileData.Entity task,LocalDate today){
        if(MobilePlanning.done(task))return Group.COMPLETED;
        String due=task.field("due");if(due.isEmpty())return Group.UNDATED;
        LocalDate date=LocalDate.parse(due);
        return date.isBefore(today)?Group.OVERDUE:date.equals(today)?Group.TODAY:Group.UPCOMING;
    }
    static Map<Group,List<MobileData.Entity>> partition(List<MobileData.Entity> sorted,LocalDate today){
        Map<Group,List<MobileData.Entity>> result=new EnumMap<>(Group.class);
        for(MobileData.Entity task:sorted){
            if(task.deleted()||!MobileData.TASK.equals(task.type))continue;
            result.computeIfAbsent(group(task,today),k->new ArrayList<>()).add(task);
        }
        return result;
    }
    private MobileTaskGroups(){}
}

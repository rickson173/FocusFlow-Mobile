package io.github.dcckaue.focusflow.mobile;

import java.time.LocalDate;
import java.util.*;

/** UI-only expansion state and compact counters. No changes to task/session records. */
final class MobileCompactSections {
    private final Set<String> open=new LinkedHashSet<>();
    boolean isOpen(String key){return open.contains(key);}
    boolean toggle(String key){if(open.remove(key))return false;open.add(key);return true;}
    void expand(String key){open.add(key);}
    void clear(){open.clear();}
    List<String> snapshot(){return new ArrayList<>(open);}
    void restore(Collection<String> keys){open.clear();if(keys!=null)for(String key:keys)if(key!=null&&!key.isEmpty())open.add(key);}
    static final class Counts {
        final int today,overdue,goals;
        Counts(MobileUnifiedPlanning planning,LocalDate date){
            int due=0;for(MobileData.Entity task:planning.matching)if(!MobilePlanning.done(task)&&date.toString().equals(task.field("due")))due++;
            today=due;overdue=planning.overdue;goals=planning.goals.size();
        }
    }
}

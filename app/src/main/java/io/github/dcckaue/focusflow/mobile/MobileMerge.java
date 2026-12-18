package io.github.dcckaue.focusflow.mobile;
import java.util.*;
/** Rebase visible mobile records on the authoritative desktop snapshot. */
final class MobileMerge {
    static final int NORMAL=0, MERGE=1, REPLACE=2, EMPTY=3;
    static boolean record(String type){return "GOAL".equals(type)||"TASK".equals(type)||"SESSION".equals(type);}
    static List<MobileData.Entity> additions(List<MobileData.Entity> local,List<MobileSyncWire.Event> remote){
        Map<String,MobileSyncWire.Event> heads=new HashMap<>();
        for(var e:remote)if(record(e.type))heads.put(e.type+":"+e.entity,e);
        List<MobileData.Entity> changes=new ArrayList<>();
        for(var e:local){if(e.deleted()||!record(e.type))continue;var r=heads.get(e.type+":"+e.id);
            if(r!=null&&Objects.equals(r.after,e.payload))continue;
            // Never rewrite an already existing completed session; both originals remain intact.
            if(r!=null&&e.type.equals("SESSION"))throw new IllegalStateException("Histórico com o mesmo identificador e versões diferentes. Mesclagem cancelada; dados preservados.");
            changes.add(e);
        }
        changes.sort(Comparator.comparingInt((MobileData.Entity e)->e.type.equals("GOAL")?0:e.type.equals("TASK")?1:2).thenComparing(e->e.id));
        return changes;
    }
}

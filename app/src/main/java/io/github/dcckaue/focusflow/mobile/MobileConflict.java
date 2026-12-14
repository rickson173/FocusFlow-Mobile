package io.github.dcckaue.focusflow.mobile;

import java.time.Instant;
import java.util.*;

/** Conservative, wire-compatible two-parent resolution of direct TASK/GOAL forks. */
final class MobileConflict {
    private MobileConflict() {}
    static boolean supported(String type){return MobileData.TASK.equals(type)||MobileData.GOAL.equals(type);}
    static boolean sameEntity(MobileSyncWire.Event a,MobileSyncWire.Event b){return a!=null&&b!=null&&a.type.equals(b.type)&&a.entity.equals(b.entity);}
    static boolean valid(MobileSyncWire.Event e){
        if(e!=null&&MobileFocus.TYPE.equals(e.type))return MobileTemporalPreview.valid(e);
        if(e==null||!e.ordinary()||!Arrays.asList("CREATE","UPDATE","DELETE","COMPLETE","REOPEN","ARCHIVE","UNARCHIVE").contains(e.action))return false;
        try{UUID.fromString(e.entity);MobileData.validate(e.type,e.before==null?null:MobileData.decode(e.before));MobileData.validate(e.type,e.after==null?null:MobileData.decode(e.after));return !Objects.equals(e.before,e.after)&&(e.base!=0||e.before==null);}catch(RuntimeException ex){return false;}
    }
    static boolean fork(MobileSyncWire.Event a,MobileSyncWire.Event b){return sameEntity(a,b)&&(!MobileFocus.TYPE.equals(a.type)||MobileTemporalPreview.safeFork(a,b))&&!a.id.equals(b.id)&&valid(a)&&valid(b)&&a.base==b.base&&Objects.equals(a.parent,b.parent)&&Objects.equals(a.before,b.before);}
    static MobileSyncWire.Event resolve(MobileSyncWire.Event local,MobileSyncWire.Event remote,boolean keepRemote,String device,long seq,Instant now){
        if(!fork(local,remote))throw new IllegalStateException("A divergência precisa de conciliação avançada.");
        return new MobileSyncWire.Event(UUID.randomUUID().toString(),device,seq,now.toString(),local.type,local.entity,"RESOLVE",local.version,local.version+1,local.id,local.after,keepRemote?remote.after:local.after,"RESOLUTION",remote.id);
    }
    static boolean validMerge(MobileSyncWire.Event merge,MobileSyncWire.Event primary,MobileSyncWire.Event secondary){
        return merge!=null&&"RESOLUTION".equals(merge.origin)&&"RESOLVE".equals(merge.action)&&fork(primary,secondary)&&sameEntity(merge,primary)&&Objects.equals(merge.parent,primary.id)&&Objects.equals(merge.batch,secondary.id)&&merge.base==primary.version&&Objects.equals(merge.before,primary.after)&&(Objects.equals(merge.after,primary.after)||Objects.equals(merge.after,secondary.after));
    }
    static String describe(String type,String payload){
        if(payload==null)return "Registro excluído ou inexistente";
        try{Map<String,String> m=MobileData.decode(payload);if(MobileFocus.TYPE.equals(type)){MobileFocus f=MobileFocus.from(m);return (f.rest()?"Descanso":"Foco")+" · "+f.minutes+" min\n"+(f.running()?"Em andamento":"Pausado")+"\n"+f.taskName+"\nIntervalo: "+f.interval;}if(MobileData.TASK.equals(type))return m.get("title")+"\nPrioridade: "+m.get("priority")+" · "+("true".equals(m.get("done"))?"Concluída":"Pendente")+"\nPrazo: "+(m.get("due").isEmpty()?"Sem prazo":m.get("due"))+"\nCategoria: "+m.get("category")+"\nDescrição: "+m.get("description")+"\nObjetivo ID: "+m.get("goal");if(MobileData.GOAL.equals(type))return m.get("name")+"\nMeta: "+m.get("target")+" · "+m.get("period")+"\nCategoria: "+m.get("category")+"\n"+("true".equals(m.get("archived"))?"Arquivado":"Ativo")+"\nDescrição: "+m.get("description")+"\nRevisões: "+m.get("revisions");}catch(RuntimeException ignored){}
        return payload;
    }
}

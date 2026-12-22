package io.github.dcckaue.focusflow.mobile;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.Instant;
import java.util.*;

/** Private Android SQLite database: entity head and outgoing event commit atomically. */
final class MobileDatabase extends SQLiteOpenHelper {
    static final String NAME="focusflow-mobile.db";
    static final String[] SCHEMA={
        "CREATE TABLE meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)",
        "CREATE TABLE sync_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, origin_sequence INTEGER NOT NULL CHECK(origin_sequence>0), event_id TEXT UNIQUE NOT NULL, device_id TEXT NOT NULL, occurred_at TEXT NOT NULL, entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, action TEXT NOT NULL, base_version INTEGER NOT NULL CHECK(base_version>=0), version INTEGER NOT NULL CHECK(version=base_version+1), parent_event_id TEXT, before_json TEXT, after_json TEXT, origin TEXT NOT NULL, batch_id TEXT, UNIQUE(device_id,origin_sequence), CHECK((base_version=0 AND parent_event_id IS NULL) OR (base_version>0 AND parent_event_id IS NOT NULL)))",
        "CREATE TABLE sync_heads (entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, version INTEGER NOT NULL CHECK(version>0), event_id TEXT NOT NULL REFERENCES sync_events(event_id), payload TEXT, PRIMARY KEY(entity_type,entity_id))",
        "CREATE INDEX sync_events_entity ON sync_events(entity_type,entity_id)",
        "CREATE INDEX sync_events_batch ON sync_events(batch_id)"
    };
    MobileDatabase(Context context){super(context.getApplicationContext(),NAME,null,2);}
    @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onCreate(SQLiteDatabase db){for(String sql:SCHEMA)db.execSQL(sql);syncSchema(db);}
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to){if(from==1&&to==2)syncSchema(db);else throw new IllegalStateException("Migração não suportada: "+from+" → "+to);}
    String identity(String suggested){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{String id=null;try(Cursor c=db.rawQuery("SELECT value FROM meta WHERE key='device_id'",null)){if(c.moveToFirst())id=c.getString(0);}if(id==null){id=UUID.fromString(suggested).toString();ContentValues v=new ContentValues();v.put("key","device_id");v.put("value",id);db.insertOrThrow("meta",null,v);}else UUID.fromString(id);db.setTransactionSuccessful();return id;}finally{db.endTransaction();}}
    List<MobileData.Entity> snapshot(){List<MobileData.Entity> out=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT entity_type,entity_id,version,event_id,payload FROM sync_heads WHERE payload IS NOT NULL ORDER BY entity_type,entity_id",null)){while(c.moveToNext())out.add(read(c));}return Collections.unmodifiableList(out);}
    List<MobileData.Entity> dumpRecords(){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{List<MobileData.Entity> records=snapshot();db.setTransactionSuccessful();return records;}finally{db.endTransaction();}}
    long eventCount(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM sync_events",null)){c.moveToFirst();return c.getLong(0);}}
    private MobileData.Entity head(SQLiteDatabase db,String type,String id){try(Cursor c=db.rawQuery("SELECT entity_type,entity_id,version,event_id,payload FROM sync_heads WHERE entity_type=? AND entity_id=?",new String[]{type,id})){return c.moveToFirst()?read(c):null;}}
    private static MobileData.Entity read(Cursor c){return new MobileData.Entity(c.getString(0),c.getString(1),c.getLong(2),c.getString(3),c.getString(4));}
    MobileData.Entity create(String type,Map<String,String> fields){return write(type,UUID.randomUUID().toString(),0,fields);}
    MobileData.Entity write(String type,String id,long expectedVersion,Map<String,String> fields){
        UUID.fromString(id);if(MobileFocus.TYPE.equals(type))throw new IllegalArgumentException("Use o cronômetro");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{MobileData.Entity result=writeInside(db,type,id,expectedVersion,fields,Instant.now(),null,null);db.setTransactionSuccessful();return result;}finally{db.endTransaction();}
    }
    MobileFreeFocus freeFocus(){return MobileFreeFocus.from(meta(getReadableDatabase(),MobileFreeFocus.KEY));}
    void freeStart(MobileFreeFocus f){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            if(pendingReset(db)!=null||freeFocus()!=null||hasCountdown(db))throw new IllegalStateException("Timer already active");
            meta(db,MobileFreeFocus.KEY,f.encode());db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private boolean hasCountdown(SQLiteDatabase db){MobileData.Entity h=head(db,MobileFocus.TYPE,MobileFocus.ID);return h!=null&&!h.deleted();}
    void freeToggle(String id,Instant now){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        MobileFreeFocus f=freeFocus();if(f==null||!f.id.equals(id)||(!f.running&&hasCountdown(db)))throw new IllegalStateException("Timer changed");
        meta(db,MobileFreeFocus.KEY,f.toggle(now).encode());db.setTransactionSuccessful();
    }finally{db.endTransaction();}}
    MobileFreeFocus freePauseForCountdown(Instant now){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        MobileFreeFocus f=freeFocus();if(f!=null&&f.running&&hasCountdown(db)){f=f.toggle(now);meta(db,MobileFreeFocus.KEY,f.encode());}
        db.setTransactionSuccessful();return f;
    }finally{db.endTransaction();}}
    void freeEnd(String id,Instant now,boolean save){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        MobileFreeFocus f=freeFocus();if(f==null||!f.id.equals(id))throw new IllegalStateException("Timer changed");
        if(save)writeInside(db,MobileData.SESSION,f.id,0,f.history(now),now,null,null);
        db.delete("meta","key=?",new String[]{MobileFreeFocus.KEY});db.setTransactionSuccessful();
    }finally{db.endTransaction();}}
    boolean focusFinished(){SQLiteDatabase db=getReadableDatabase();MobileData.Entity h=head(db,MobileFocus.TYPE,MobileFocus.ID);if(h==null)return false;MobileSyncWire.Event event=find(db,"sync_events",h.eventId);return event!=null&&"FINISH".equals(event.action);}
    MobileData.Entity focusHead(){return head(getReadableDatabase(),MobileFocus.TYPE,MobileFocus.ID);}
    MobileData.Entity focusChange(long version,MobileFocus next,Instant now){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            MobileData.Entity old=head(db,MobileFocus.TYPE,MobileFocus.ID);checkVersion(old,version);
            MobileFocus before=old==null||old.deleted()?null:MobileFocus.from(old.fields);if(before==null&&freeFocus()!=null)throw new IllegalStateException("Finish free session first");
            String action=MobileFocus.action(before,next);if(!next.observed.equals(now))throw new IllegalArgumentException("Horário divergente");
            MobileData.Entity result=writeInside(db,MobileFocus.TYPE,MobileFocus.ID,version,next.fields(),now,action,null);db.setTransactionSuccessful();return result;
        }finally{db.endTransaction();}
    }
    boolean mayFinishFocus(long version){SQLiteDatabase db=getReadableDatabase();MobileData.Entity h=head(db,MobileFocus.TYPE,MobileFocus.ID);if(h==null||h.deleted()||h.version!=version)return false;return mayFinishInside(db,MobileFocus.from(h.fields));}
    private boolean mayFinishInside(SQLiteDatabase db,MobileFocus f){
        if(pendingReset(db)!=null)return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM sync_received WHERE entity_type='FOCUS' AND state NOT IN ('APPLIED','RESET_DISCARDED') LIMIT 1",null)){if(c.moveToFirst())return false;}
        String owner=null;try(Cursor c=db.rawQuery("SELECT device_id,after_json FROM sync_events WHERE entity_type='FOCUS' AND action='START'",null)){while(c.moveToNext()){MobileFocus start=MobileFocus.from(MobileData.decode(c.getString(1)));if(f.interval.equals(start.interval)){String candidate=c.getString(0);if(owner!=null&&!owner.equals(candidate))return false;owner=candidate;}}}
        return owner!=null&&owner.equals(meta(db,"device_id"));
    }
    void focusEnd(long version,boolean finish,Instant now){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            MobileData.Entity old=head(db,MobileFocus.TYPE,MobileFocus.ID);checkVersion(old,version);if(old==null||old.deleted())throw new IllegalStateException("Sem sessão");
            MobileFocus f=MobileFocus.from(old.fields);if(finish&&!mayFinishInside(db,f))throw new IllegalStateException("Aguardando conclusão ou resolução no dispositivo de origem.");if(finish&&(!f.running()||f.remainingAt(now)!=0))throw new IllegalStateException("Sessão ainda não concluída");
            String batch=finish&&!f.rest()?UUID.randomUUID().toString():null;
            if(batch!=null)writeInside(db,MobileData.SESSION,f.interval,0,f.history(),now,null,batch);
            writeInside(db,MobileFocus.TYPE,MobileFocus.ID,version,null,now,finish?"FINISH":"CANCEL",batch);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    /**
     * Read the newest successful non-rest focus finish, including when the app was in
     * the background or the finish was received from the Desktop. The session head
     * must match the full interval history; a cancellation or a rest never qualifies.
     */
    private MobileTaskCompletion.Offer focusTaskOfferInside(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT before_json,occurred_at FROM sync_events WHERE entity_type='FOCUS' AND action='FINISH' AND before_json IS NOT NULL ORDER BY sequence DESC",null)){
            while(c.moveToNext()){
                MobileFocus f=MobileFocus.from(MobileData.decode(c.getString(0)));
                if(f.rest())continue;
                if(f.task.isEmpty())return null;
                return MobileTaskCompletion.verify(f,Instant.parse(c.getString(1)),head(db,MobileData.SESSION,f.interval),head(db,MobileData.TASK,f.task));
            }
        }
        return null;
    }
    MobileTaskCompletion.Offer focusTaskOffer(){return focusTaskOfferInside(getReadableDatabase());}
    /** Revalidate proof and current head atomically; only a regular TASK update is synced. */
    boolean completeFocusTask(String sessionId,String taskId){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            MobileTaskCompletion.Offer offer=focusTaskOfferInside(db);
            if(offer==null||!offer.matches(sessionId,taskId)){db.setTransactionSuccessful();return false;}
            MobileData.Entity task=head(db,MobileData.TASK,taskId);
            writeInside(db,MobileData.TASK,taskId,task.version,MobileTaskCompletion.confirmedFields(offer,task),Instant.now(),null,null);
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    private static void checkVersion(MobileData.Entity old,long expected){if((old==null?0:old.version)!=expected)throw new IllegalStateException("Registro alterado. Atualize e tente novamente.");}
    private MobileData.Entity writeInside(SQLiteDatabase db,String type,String id,long expectedVersion,Map<String,String> fields,Instant now,String action,String batch){
        if(pendingReset(db)!=null)throw new IllegalStateException("Atualize a cópia do computador antes de alterar os dados.");
        MobileData.validate(type,fields);String next=MobileData.json(fields);if(next!=null&&next.length()>1000000)throw new IllegalArgumentException("Registro muito grande");
        String device;try(Cursor c=db.rawQuery("SELECT value FROM meta WHERE key='device_id'",null)){if(!c.moveToFirst())throw new IllegalStateException("Identidade não inicializada");device=c.getString(0);}
        MobileData.Entity old=head(db,type,id);checkVersion(old,expectedVersion);
        if(old==null&&next==null)throw new IllegalArgumentException("Registro inexistente");
        if(old!=null&&Objects.equals(old.payload,next))return old;
        long seq;try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(origin_sequence),0)+1 FROM sync_events WHERE device_id=?",new String[]{device})){c.moveToFirst();seq=c.getLong(0);}
        MobileData.Event e=new MobileData.Event(device,seq,type,id,old,next,now,action);ContentValues v=new ContentValues();v.put("origin_sequence",e.sequence);v.put("event_id",e.id);v.put("device_id",e.device);v.put("occurred_at",e.at);v.put("entity_type",e.type);v.put("entity_id",e.entity);v.put("action",e.action);v.put("base_version",e.base);v.put("version",e.version);v.put("parent_event_id",e.parent);v.put("before_json",e.before);v.put("after_json",e.after);v.put("origin","LOCAL");v.put("batch_id",batch);db.insertOrThrow("sync_events",null,v);
        ContentValues h=new ContentValues();h.put("entity_type",type);h.put("entity_id",id);h.put("version",e.version);h.put("event_id",e.id);h.put("payload",next);
        if(old==null)db.insertOrThrow("sync_heads",null,h);else if(db.update("sync_heads",h,"entity_type=? AND entity_id=? AND version=?",new String[]{type,id,Long.toString(expectedVersion)})!=1)throw new IllegalStateException("Versão alterada");
        return new MobileData.Entity(type,id,e.version,e.id,next);
    }

    static void syncSchema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE sync_received (arrival INTEGER PRIMARY KEY AUTOINCREMENT, origin_sequence INTEGER NOT NULL, event_id TEXT UNIQUE NOT NULL, device_id TEXT NOT NULL, occurred_at TEXT NOT NULL, entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, action TEXT NOT NULL, base_version INTEGER NOT NULL, version INTEGER NOT NULL, parent_event_id TEXT, before_json TEXT, after_json TEXT, origin TEXT NOT NULL, batch_id TEXT, state TEXT NOT NULL, UNIQUE(device_id,origin_sequence))");
        db.execSQL("CREATE INDEX sync_received_entity ON sync_received(entity_type,entity_id,state)");
    }
    private static String meta(SQLiteDatabase db,String key){try(Cursor c=db.rawQuery("SELECT value FROM meta WHERE key=?",new String[]{key})){return c.moveToFirst()?c.getString(0):null;}}
    private static void meta(SQLiteDatabase db,String key,String value){ContentValues v=new ContentValues();v.put("key",key);v.put("value",value);db.insertWithOnConflict("meta",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
    private static long maxLocal(SQLiteDatabase db,String owner){try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(origin_sequence),0) FROM sync_events WHERE device_id=?",new String[]{owner})){c.moveToFirst();return c.getLong(0);}}
    private static String resetPayload(String id){return MobileData.json(Collections.singletonMap("reset",id));}
    private static boolean resetMarker(MobileSyncWire.Event e){return e!=null&&e.type.equals("MAINTENANCE")&&(e.action.equals("RESET_SYNC")||e.action.equals("RESTORE_SYNC"))&&e.origin.equals("MAINTENANCE")&&e.base==0&&e.parent==null&&e.before==null&&e.entity.equals(e.batch)&&resetPayload(e.entity).equals(e.after);}
    private static MobileSyncWire.Event pendingReset(SQLiteDatabase db){String pc=meta(db,"sync_pc");if(pc==null)return null;
        try(Cursor c=db.rawQuery("SELECT "+WIRE+" FROM sync_received WHERE device_id=? AND entity_type='MAINTENANCE' AND origin='MAINTENANCE' AND action IN ('RESET_SYNC','RESTORE_SYNC') ORDER BY origin_sequence DESC LIMIT 1",new String[]{pc})){if(!c.moveToFirst())return null;MobileSyncWire.Event e=wire(c);return resetMarker(e)&&!e.id.equals(meta(db,"accepted_reset"))?e:null;}}
    MobileSyncWire.Event pendingReset(){return pendingReset(getReadableDatabase());}
    boolean boundToPc(){return meta(getReadableDatabase(),"sync_pc")!=null;}
    private static void maintenance(SQLiteDatabase db,String owner,String action,String target){String id=UUID.randomUUID().toString();MobileSyncWire.Event e=new MobileSyncWire.Event(UUID.randomUUID().toString(),owner,maxLocal(db,owner)+1,Instant.now().toString(),"MAINTENANCE",id,action,0,1,null,null,resetPayload(target),"MAINTENANCE",id);db.insertOrThrow("sync_events",null,values(e));}
    private static void clearHeads(SQLiteDatabase db){db.execSQL("DELETE FROM sync_heads WHERE entity_type IN ('TASK','GOAL','SESSION','FOCUS')");meta(db,"apply_scan","0");}
    void requestReset(String owner){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade divergente");if(pendingReset(db)!=null)throw new IllegalStateException("Já existe uma limpeza do PC aguardando confirmação.");maintenance(db,owner,"RESET_REQUEST",UUID.randomUUID().toString());db.setTransactionSuccessful();}finally{db.endTransaction();}}
    // Local factory data reset, independent of the PC. Rotate the origin identity so
    // sequence numbers can restart without colliding with an old peer's journal.
    static final String[] LOCAL_RESET_SQL={"DELETE FROM sync_heads","DELETE FROM sync_received","DELETE FROM sync_events","DELETE FROM meta"};
    String clearLocal(String owner){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade local divergente");
        String next=UUID.randomUUID().toString();
        for(String sql:LOCAL_RESET_SQL)db.execSQL(sql);
        meta(db,"device_id",next);db.setTransactionSuccessful();return next;
    }finally{db.endTransaction();}}
    /** Restore a portable dump as independent local data, with fresh event identities. */
    String restoreDump(String owner,List<MobileData.Entity> rows){
        List<MobileData.Entity> ordered=MobileDump.restorable(rows);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade local divergente");
            String next=UUID.randomUUID().toString();
            for(String sql:LOCAL_RESET_SQL)db.execSQL(sql);
            meta(db,"device_id",next);long seq=0;
            for(var row:ordered){
                var event=new MobileData.Event(next,++seq,row.type,row.id,null,row.payload,Instant.now());
                var wire=new MobileSyncWire.Event(event.id,next,event.sequence,event.at,row.type,row.id,event.action,event.base,event.version,event.parent,event.before,event.after,row.type.equals("SESSION")?"BASELINE":"LOCAL",null);
                archive(db,wire);setHead(db,wire);
            }
            db.setTransactionSuccessful();return next;
        }finally{db.endTransaction();}
    }
    void acceptReset(String owner,String expected){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade divergente");MobileSyncWire.Event e=pendingReset(db);if(e==null||!e.id.equals(expected)||!e.action.equals("RESET_SYNC"))throw new IllegalStateException("A atualização mudou. Baixe a cópia completa.");
        clearHeads(db);db.execSQL("UPDATE sync_received SET state='RESET_DISCARDED' WHERE arrival <= (SELECT arrival FROM sync_received WHERE event_id=?) AND state!='APPLIED'",new Object[]{e.id});
        meta(db,"accepted_reset",e.id);meta(db,"push_cursor",Long.toString(maxLocal(db,owner)));maintenance(db,owner,"RESET_ACK",e.entity);db.setTransactionSuccessful();
    }finally{db.endTransaction();}}
    private static long number(SQLiteDatabase db,String key){String v=meta(db,key);return v==null?0:Long.parseLong(v);}
    // An existing journal must never be silently uploaded to a different computer.
    void bindSync(String pc){UUID.fromString(pc);SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(needsPairChoice(db,pc))throw new IllegalStateException("Escolha como sincronizar antes de trocar dados.");String bound=meta(db,"sync_pc");if(bound!=null&&!bound.equals(pc))throw new IllegalStateException("Este banco está vinculado a outro PC. A troca exige migração explícita.");if(bound==null)meta(db,"sync_pc",pc);db.setTransactionSuccessful();}finally{db.endTransaction();}}
    void requirePairChoice(){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{meta(db,"pair_choice","1");db.execSQL("DELETE FROM meta WHERE key='pair_ready_v028'");db.setTransactionSuccessful();}finally{db.endTransaction();}}
    boolean needsPairChoice(String pc){return needsPairChoice(getReadableDatabase(),pc);}
    private static boolean needsPairChoice(SQLiteDatabase db,String pc){return meta(db,"pair_choice")!=null||!pc.equals(meta(db,"sync_pc"))||!pc.equals(meta(db,"pair_ready_v028"));}
    boolean hasLocalRecords(){SQLiteDatabase db=getReadableDatabase();return needsLocalChoice(db,meta(db,"device_id"));}
    private static boolean needsLocalChoice(SQLiteDatabase db,String owner){return hasLocalRecords(db)||(owner!=null&&maxLocal(db,owner)>number(db,"push_cursor"));}
    private static boolean hasLocalRecords(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT 1 FROM sync_heads WHERE payload IS NOT NULL AND entity_type IN ('TASK','GOAL','SESSION','FOCUS') LIMIT 1",null)){return c.moveToFirst();}}
    boolean initialSnapshot(){SQLiteDatabase db=getReadableDatabase();return number(db,"pull_cursor")==0&&meta(db,"snapshot_done")==null&&eventCount()==0;}
    void checkSnapshot(String owner,String pc){checkSnapshot(owner,pc,null);}
    void checkSnapshot(String owner,String pc,String confirmedMarker){checkSnapshot(owner,pc,confirmedMarker,MobileMerge.NORMAL);}
    void checkSnapshot(String owner,String pc,String confirmedMarker,int mode){checkSnapshot(getReadableDatabase(),owner,pc,confirmedMarker,mode);}
    boolean replacementNeedsConsent(String owner){SQLiteDatabase db=getReadableDatabase();MobileData.Entity f=head(db,"FOCUS","active");return maxLocal(db,owner)>number(db,"push_cursor")||(f!=null&&!f.deleted())||realConflictCount()>0;}
    private void checkSnapshot(SQLiteDatabase db,String owner,String pc,String confirmedMarker,int mode){
        if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade local divergente");
        if(mode==MobileMerge.NORMAL&&needsPairChoice(db,pc))throw new IllegalStateException("Escolha Mesclar ou Sobrescrever antes de sincronizar.");
        if(mode==MobileMerge.EMPTY&&needsLocalChoice(db,owner))throw new IllegalStateException("Foram encontrados dados locais. Escolha como sincronizar.");
        String bound=meta(db,"sync_pc");if(mode==MobileMerge.NORMAL&&bound!=null&&!bound.equals(pc))throw new IllegalStateException("Banco vinculado a outro PC");
        MobileSyncWire.Event pending=pendingReset(db);
        boolean confirmed=confirmedMarker!=null&&pending!=null&&confirmedMarker.equals(pending.id);
        if(confirmedMarker!=null&&!confirmed)throw new IllegalStateException("A versão do computador mudou. Confirme novamente.");
        if(mode==MobileMerge.NORMAL&&!confirmed&&pending!=null&&realConflictCount()>0)throw new IllegalStateException("Revise os conflitos antes de substituir a cópia.");
        if(mode==MobileMerge.NORMAL&&!confirmed&&maxLocal(db,owner)>number(db,"push_cursor"))throw new IllegalStateException("Existem alterações locais não enviadas. Sincronize-as antes da cópia completa.");
        MobileData.Entity f=head(db,"FOCUS","active");if((!confirmed||mode==MobileMerge.MERGE)&&f!=null&&!f.deleted())throw new IllegalStateException("Encerre o foco antes da cópia completa.");
    }
    int incorporateSnapshot(String owner,String pc,MobileSnapshot file){return incorporateSnapshot(owner,pc,file,null);}
    int incorporateSnapshot(String owner,String pc,MobileSnapshot file,String confirmedMarker){return incorporateSnapshot(owner,pc,file,confirmedMarker,MobileMerge.NORMAL);}
    int incorporateSnapshot(String owner,String pc,MobileSnapshot file,String confirmedMarker,int mode){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        checkSnapshot(db,owner,pc,confirmedMarker,mode);
        boolean switching=!pc.equals(meta(db,"sync_pc"));boolean explicit=mode!=MobileMerge.NORMAL;
        List<MobileData.Entity> additions=mode==MobileMerge.MERGE?MobileMerge.additions(snapshot(),file.rows):Collections.emptyList();
        MobileSyncWire.Event expected=switching&&explicit?null:pendingReset(db);MobileSyncWire.Event replacement=null;
        for(MobileSyncWire.Event e:file.rows)if(resetMarker(e)){if(replacement!=null)throw new IllegalStateException("Mais de uma versão completa");replacement=e;}
        if(expected!=null&&(replacement==null||(!expected.id.equals(replacement.id)&&(confirmedMarker!=null||replacement.seq<=expected.seq))))throw new IllegalStateException("A versão do computador mudou. Atualize novamente.");
        if(confirmedMarker!=null||explicit)meta(db,"push_cursor",Long.toString(maxLocal(db,owner)));if(!(switching&&explicit)&&file.cursor<number(db,"pull_cursor"))throw new IllegalStateException("Cópia anterior aos dados recebidos");
        // Keep both journals as recovery data. Only active heads are replaced.
        clearHeads(db);if(switching&&explicit){db.execSQL("DELETE FROM sync_received");db.execSQL("DELETE FROM meta WHERE key='accepted_reset'");}db.execSQL("UPDATE sync_received SET state='RESET_DISCARDED' WHERE state!='APPLIED' OR entity_type='SETTING'");
        MobileSyncWire.Event reset=null;int count=0;
        for(MobileSyncWire.Event e:file.rows){
            MobileSyncWire.Event old=findAny(db,e.id);if(old!=null&&!old.same(e))throw new IllegalStateException("Identidade de registro divergente");
            if(owner.equals(e.device)&&find(db,"sync_events",e.id)==null)throw new IllegalStateException("Evento local desconhecido");
            archive(db,e);
            if(e.type.equals("SETTING")||e.type.equals("MAINTENANCE")){
                if(find(db,"sync_received",e.id)==null){ContentValues v=values(e);v.put("state","APPLIED");db.insertOrThrow("sync_received",null,v);}else state(db,e.id,"APPLIED");
                if(e.type.equals("MAINTENANCE"))reset=e;
            }else{setHead(db,e);if(e.after!=null)count++;}
        }
        if(reset!=null&&(explicit||!reset.id.equals(meta(db,"accepted_reset")))){meta(db,"accepted_reset",reset.id);maintenance(db,owner,"RESET_ACK",reset.entity);}
        meta(db,"sync_pc",pc);meta(db,"pull_cursor",Long.toString(file.cursor));meta(db,"snapshot_done","1");
        for(var e:additions){
            MobileData.Entity old=head(db,e.type,e.id);if(!safePayload(db,e.type,e.id,e.payload))throw new IllegalStateException("Objetivo da tarefa não encontrado. Dados preservados.");
            MobileData.validate(e.type,e.fields);
            var event=new MobileData.Event(owner,maxLocal(db,owner)+1,e.type,e.id,old,e.payload,Instant.now());
            // Completed history imports use the existing Desktop BASELINE protocol, never fake a focus completion.
            var wire=new MobileSyncWire.Event(event.id,owner,event.sequence,event.at,e.type,e.id,event.action,event.base,event.version,event.parent,event.before,event.after,e.type.equals("SESSION")?"BASELINE":"LOCAL",null);
            archive(db,wire);setHead(db,wire);count++;
        }
        meta(db,"pair_ready_v028",pc);db.execSQL("DELETE FROM meta WHERE key='pair_choice'");
        db.setTransactionSuccessful();return count;
    }finally{db.endTransaction();}}
    static final class VerifyState {final long cursor;final boolean clear;final byte[] digest;VerifyState(long c,boolean b,byte[] d){cursor=c;clear=b;digest=d;}}
    VerifyState verifyState(String owner){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        long cursor=number(db,"pull_cursor");boolean clear=maxLocal(db,owner)==number(db,"push_cursor")&&pendingReset(db)==null;
        try(Cursor c=db.rawQuery("SELECT 1 FROM sync_received WHERE entity_type IN "+SyncDigest.TYPES+" AND state NOT IN ('APPLIED','RESET_DISCARDED') LIMIT 1",null)){if(c.moveToFirst())clear=false;}
        SyncDigest digest=new SyncDigest();try(Cursor c=db.rawQuery("SELECT entity_type,entity_id,version,event_id,payload FROM sync_heads WHERE entity_type IN "+SyncDigest.TYPES+" ORDER BY entity_type,entity_id",null)){while(c.moveToNext())digest.head(c.getString(0),c.getString(1),c.getLong(2),c.getString(3),c.getString(4));}
        VerifyState result=new VerifyState(cursor,clear,digest.finish());db.setTransactionSuccessful();return result;
    }finally{db.endTransaction();}}
    boolean hasPendingWrites(String owner){SQLiteDatabase db=getReadableDatabase();return maxLocal(db,owner)>number(db,"push_cursor")||pendingReset(db)!=null;}
    long pullCursor(){return number(getReadableDatabase(),"pull_cursor");}
    long pushCursor(){return number(getReadableDatabase(),"push_cursor");}
    private static MobileSyncWire.Event wire(Cursor c){return new MobileSyncWire.Event(c.getString(0),c.getString(1),c.getLong(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getLong(7),c.getLong(8),c.getString(9),c.getString(10),c.getString(11),c.getString(12),c.getString(13));}
    private static final String WIRE="event_id,device_id,origin_sequence,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id";
    private static ContentValues values(MobileSyncWire.Event e){ContentValues v=new ContentValues();v.put("event_id",e.id);v.put("device_id",e.device);v.put("origin_sequence",e.seq);v.put("occurred_at",e.at);v.put("entity_type",e.type);v.put("entity_id",e.entity);v.put("action",e.action);v.put("base_version",e.base);v.put("version",e.version);v.put("parent_event_id",e.parent);v.put("before_json",e.before);v.put("after_json",e.after);v.put("origin",e.origin);v.put("batch_id",e.batch);return v;}
    private static MobileSyncWire.Event find(SQLiteDatabase db,String table,String id){try(Cursor c=db.rawQuery("SELECT "+WIRE+" FROM "+table+" WHERE event_id=?",new String[]{id})){return c.moveToFirst()?wire(c):null;}}
    List<MobileSyncWire.Event> outgoing(String owner,long cursor){List<MobileSyncWire.Event> list=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT "+WIRE+" FROM sync_events WHERE device_id=? AND origin_sequence>? ORDER BY origin_sequence LIMIT ?",new String[]{owner,Long.toString(cursor),Integer.toString(MobileSyncWire.LIMIT)})){long bytes=0;while(c.moveToNext()){MobileSyncWire.Event e=wire(c);long size=256L+4L*(e.type.length()+e.entity.length()+e.action.length()+e.origin.length()+(e.before==null?0:e.before.length())+(e.after==null?0:e.after.length()));if(!list.isEmpty()&&bytes+size>6L*1024*1024)break;list.add(e);bytes+=size;}}return list;}
    void acknowledge(long expected,long next){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(number(db,"push_cursor")!=expected||next<=expected)throw new IllegalStateException("Cursor de envio divergente");meta(db,"push_cursor",Long.toString(next));db.setTransactionSuccessful();}finally{db.endTransaction();}}
    void receive(String owner,long expected,MobileSyncWire.Page page){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        if(number(db,"pull_cursor")!=expected)throw new IllegalStateException("Cursor de leitura divergente");
        for(MobileSyncWire.Event e:page.events){MobileSyncWire.Event old=find(db,"sync_events",e.id);if(old==null)old=find(db,"sync_received",e.id);if(old!=null){if(!old.same(e))throw new IllegalStateException("Identidade de evento reutilizada");continue;}if(owner.equals(e.device))throw new IllegalStateException("Evento local desconhecido");
            try(Cursor c=db.rawQuery("SELECT event_id FROM sync_events WHERE device_id=? AND origin_sequence=?",new String[]{e.device,Long.toString(e.seq)})){if(c.moveToFirst())throw new IllegalStateException("Sequência reutilizada");}
            ContentValues v=values(e);v.put("state","WAITING");db.insertOrThrow("sync_received",null,v);
        }
        meta(db,"pull_cursor",Long.toString(page.cursor));db.setTransactionSuccessful();
    }finally{db.endTransaction();}}
    static final class Conflict {
        final MobileSyncWire.Event remote,local; final String state; final boolean resolvable;
        Conflict(MobileSyncWire.Event r,MobileSyncWire.Event l,String s,boolean can){remote=r;local=l;state=s;resolvable=can;}
    }
    private static MobileSyncWire.Event findAny(SQLiteDatabase db,String id){if(id==null)return null;MobileSyncWire.Event e=find(db,"sync_events",id);return e==null?find(db,"sync_received",id):e;}
    private MobileSyncWire.Event current(SQLiteDatabase db,MobileSyncWire.Event e){MobileData.Entity h=head(db,e.type,e.entity);return h==null?null:find(db,"sync_events",h.eventId);}
    private static String receivedState(SQLiteDatabase db,String id){try(Cursor c=db.rawQuery("SELECT state FROM sync_received WHERE event_id=?",new String[]{id})){return c.moveToFirst()?c.getString(0):null;}}
    private static void state(SQLiteDatabase db,String id,String state){ContentValues v=new ContentValues();v.put("state",state);db.update("sync_received",v,"event_id=?",new String[]{id});}
    private boolean safePayload(SQLiteDatabase db,String type,String id,String payload){
        if(MobileData.GOAL.equals(type)&&payload==null){try(Cursor c=db.rawQuery("SELECT payload FROM sync_heads WHERE entity_type='TASK' AND payload IS NOT NULL",null)){while(c.moveToNext())if(id.equals(MobileData.decode(c.getString(0)).get("goal")))return false;}}
        if(MobileData.TASK.equals(type)&&payload!=null){String goal=MobileData.decode(payload).get("goal");if(goal!=null&&!goal.isEmpty()){MobileData.Entity g=head(db,MobileData.GOAL,goal);if(g==null||g.deleted())return false;}}
        return true;
    }
    private static boolean competing(SQLiteDatabase db,MobileSyncWire.Event remote){try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM sync_received WHERE entity_type=? AND entity_id=? AND event_id!=? AND state NOT IN ('APPLIED','RESET_DISCARDED')",new String[]{remote.type,remote.entity,remote.id})){c.moveToFirst();return c.getLong(0)>0;}}
    private boolean canResolve(SQLiteDatabase db,MobileSyncWire.Event remote,MobileSyncWire.Event local){return MobileConflict.fork(local,remote)&&!competing(db,remote)&&safePayload(db,remote.type,remote.entity,local.after)&&safePayload(db,remote.type,remote.entity,remote.after);}
    long realConflictCount(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM sync_received WHERE state='CONFLICT' AND entity_type!='NOTIFICATION' AND NOT (entity_type='MAINTENANCE' AND action IN ('RESET_SYNC','RESTORE_SYNC','RESET_ACK','RESET_REQUEST'))",null)){return c.moveToFirst()?c.getLong(0):0;}}
    List<Conflict> conflicts(int offset){SQLiteDatabase db=getReadableDatabase();List<Conflict> out=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT "+WIRE+",state FROM sync_received WHERE state='CONFLICT' AND entity_type!='NOTIFICATION' AND NOT (entity_type='MAINTENANCE' AND action IN ('RESET_SYNC','RESET_ACK','RESET_REQUEST')) ORDER BY CASE state WHEN 'CONFLICT' THEN 0 WHEN 'PROTECTED' THEN 1 ELSE 2 END,arrival LIMIT 20 OFFSET ?",new String[]{Integer.toString(Math.max(0,offset))})){while(c.moveToNext()){MobileSyncWire.Event e=wire(c),local=current(db,e);String st=c.getString(14);out.add(new Conflict(e,local,st,"CONFLICT".equals(st)&&canResolve(db,e,local)));}}return out;}
    private static void archive(SQLiteDatabase db,MobileSyncWire.Event e){MobileSyncWire.Event old=find(db,"sync_events",e.id);if(old==null)db.insertOrThrow("sync_events",null,values(e));else if(!old.same(e))throw new IllegalStateException("Identidade divergente");state(db,e.id,"APPLIED");}
    private static void setHead(SQLiteDatabase db,MobileSyncWire.Event e){ContentValues v=new ContentValues();v.put("entity_type",e.type);v.put("entity_id",e.entity);v.put("version",e.version);v.put("event_id",e.id);v.put("payload",e.after);db.insertWithOnConflict("sync_heads",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
    void resolve(String owner,String remoteId,String expectedHead,boolean keepRemote){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
        if(!owner.equals(meta(db,"device_id")))throw new IllegalStateException("Identidade divergente");
        if(pendingReset(db)!=null)throw new IllegalStateException("Confirme a limpeza pendente antes de resolver conflitos.");
        MobileSyncWire.Event remote=find(db,"sync_received",remoteId);if(remote==null||!"CONFLICT".equals(receivedState(db,remoteId)))throw new IllegalStateException("Conflito não está mais pendente.");
        MobileSyncWire.Event local=current(db,remote);if(local==null||!local.id.equals(expectedHead)||!canResolve(db,remote,local))throw new IllegalStateException("O conflito mudou ou precisa de conciliação avançada. Atualize a lista.");
        long seq;try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(origin_sequence),0)+1 FROM sync_events WHERE device_id=?",new String[]{owner})){c.moveToFirst();seq=c.getLong(0);}
        MobileSyncWire.Event merge=MobileConflict.resolve(local,remote,keepRemote,owner,seq,Instant.now());archive(db,remote);archive(db,merge);setHead(db,merge);db.setTransactionSuccessful();
    }finally{db.endTransaction();}}
    private int applyMerges(SQLiteDatabase db){int count=0;List<MobileSyncWire.Event> merges=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT "+WIRE+" FROM sync_received WHERE origin='RESOLUTION' AND state NOT IN ('APPLIED','RESET_DISCARDED') AND entity_type IN ('TASK','GOAL','FOCUS') ORDER BY arrival LIMIT 200",null)){while(c.moveToNext())merges.add(wire(c));}
        for(MobileSyncWire.Event e:merges){MobileSyncWire.Event a=findAny(db,e.parent),b=findAny(db,e.batch),h=current(db,e);if(a==null||b==null||h==null||!MobileConflict.validMerge(e,a,b)||(!h.id.equals(a.id)&&!h.id.equals(b.id))||!safePayload(db,e.type,e.entity,e.after))continue;
            // If two different resolutions compete, do not choose one silently.
            try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM sync_received WHERE origin='RESOLUTION' AND state NOT IN ('APPLIED','RESET_DISCARDED') AND entity_type=? AND entity_id=?",new String[]{e.type,e.entity})){c.moveToFirst();if(c.getLong(0)>1)continue;}
            archive(db,a);archive(db,b);archive(db,e);setHead(db,e);count++;
        }return count;
    }
    // Legacy sessions created independently before temporal journaling: import only when no
    // recorded START for that interval exists. Keep paired or ambiguous history protected.
    private boolean independentHistory(SQLiteDatabase db,MobileSyncWire.Event e){
        if(!e.standaloneHistory())return false;
        // Never revive an entry that was subsequently modified, deleted or disputed.
        for(String table:new String[]{"sync_events","sync_received"})try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" WHERE entity_type='SESSION' AND entity_id=? AND event_id!=? LIMIT 1",new String[]{e.entity,e.id})){if(c.moveToFirst())return false;}
        for(String table:new String[]{"sync_events","sync_received"})try(Cursor c=db.rawQuery("SELECT after_json FROM "+table+" WHERE entity_type='FOCUS' AND action='START' AND device_id=?",new String[]{e.device})){
            while(c.moveToNext()){try{if(e.entity.equals(MobileFocus.from(MobileData.decode(c.getString(0))).interval))return false;}catch(RuntimeException ex){return false;}}
        }
        return true;
    }
    boolean moreApplyPages(){return number(getReadableDatabase(),"apply_scan")!=0;}
    int applyReady(){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(pendingReset(db)!=null){db.setTransactionSuccessful();return 0;}int total=applyMerges(db);
        // Process bounded pages without skipping earlier pending forks. Other types remain staged.
        List<MobileSyncWire.Event> pending=new ArrayList<>();long scan=number(db,"apply_scan"),last=scan;
        try(Cursor c=db.rawQuery("SELECT "+WIRE+",arrival FROM sync_received WHERE arrival>? AND state IN ('WAITING','READY','CONFLICT','PROTECTED') AND (entity_type IN ('TASK','GOAL') OR (entity_type='SESSION' AND (origin='BASELINE' OR (origin='LOCAL' AND batch_id IS NULL)))) ORDER BY arrival LIMIT 500",new String[]{Long.toString(scan)})){while(c.moveToNext()){pending.add(wire(c));last=c.getLong(14);}}
        meta(db,"apply_scan",Long.toString(pending.size()<500?0:last));
        for(MobileSyncWire.Event e:pending){MobileData.Entity h=head(db,e.type,e.entity);boolean known=e.parent!=null&&find(db,"sync_events",e.parent)!=null;String state=e.state(h==null?0:h.version,h==null?null:h.eventId,h==null?null:h.payload,known);
            if(e.standaloneHistory()&&!independentHistory(db,e))state="PROTECTED";
            if(state.equals("READY")){try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM sync_received WHERE entity_type=? AND entity_id=? AND base_version=? AND state NOT IN ('APPLIED','RESET_DISCARDED')",new String[]{e.type,e.entity,Long.toString(e.base)})){c.moveToFirst();if(c.getLong(0)>1)state="CONFLICT";}}
            if(state.equals("READY")&&MobileData.TASK.equals(e.type)&&!safePayload(db,e.type,e.entity,e.after))state="WAITING";
            // Deletions of a goal with linked tasks require an explicit reconciliation.
            if(state.equals("READY")&&MobileData.GOAL.equals(e.type)&&e.after==null){try(Cursor c=db.rawQuery("SELECT payload FROM sync_heads WHERE entity_type='TASK' AND payload IS NOT NULL",null)){while(c.moveToNext())if(e.entity.equals(MobileData.decode(c.getString(0)).get("goal"))){state="CONFLICT";break;}}}
            if(state.equals("READY")){db.insertOrThrow("sync_events",null,values(e));ContentValues v=new ContentValues();v.put("entity_type",e.type);v.put("entity_id",e.entity);v.put("version",e.version);v.put("event_id",e.id);v.put("payload",e.after);db.insertWithOnConflict("sync_heads",null,v,SQLiteDatabase.CONFLICT_REPLACE);state="APPLIED";total++;}
            ContentValues v=new ContentValues();v.put("state",state);db.update("sync_received",v,"event_id=?",new String[]{e.id});
        }
        db.execSQL("UPDATE sync_received SET state='PROTECTED' WHERE state='WAITING' AND entity_type NOT IN ('TASK','GOAL','FOCUS') AND NOT (entity_type='SESSION' AND origin='BASELINE')");
        total+=applyTemporal(db);
        total+=applyMerges(db);db.setTransactionSuccessful();return total;
    }finally{db.endTransaction();}}
    private int applyTemporal(SQLiteDatabase db){
        int count=0;List<MobileSyncWire.Event> events=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT "+WIRE+" FROM sync_received WHERE entity_type='FOCUS' AND state NOT IN ('APPLIED','RESET_DISCARDED') AND origin!='RESOLUTION' ORDER BY base_version,arrival LIMIT 200",null)){while(c.moveToNext())events.add(wire(c));}
        for(MobileSyncWire.Event e:events){
            if(!MobileTemporalPreview.valid(e)){state(db,e.id,"INVALID");continue;}
            MobileData.Entity h=head(db,e.type,e.entity);long version=h==null?0:h.version;String parent=h==null?null:h.eventId,payload=h==null?null:h.payload;
            if(e.base!=version||!Objects.equals(e.parent,parent)||!Objects.equals(e.before,payload)){
                state(db,e.id,e.parent!=null&&find(db,"sync_events",e.parent)==null?"WAITING":"CONFLICT");continue;
            }
            try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM sync_received WHERE entity_type='FOCUS' AND base_version=? AND origin!='RESOLUTION' AND state NOT IN ('APPLIED','RESET_DISCARDED')",new String[]{Long.toString(e.base)})){c.moveToFirst();if(c.getLong(0)>1){state(db,e.id,"CONFLICT");continue;}}
            if(MobileTemporalPreview.needsHistory(e)){
                MobileFocus f=MobileFocus.from(MobileData.decode(e.before));MobileSyncWire.Event session=null;
                try(Cursor c=db.rawQuery("SELECT "+WIRE+" FROM sync_received WHERE entity_type='SESSION' AND entity_id=? AND state NOT IN ('APPLIED','RESET_DISCARDED')",new String[]{f.interval})){while(c.moveToNext()){MobileSyncWire.Event candidate=wire(c);if(MobileTemporalPreview.linked(e,candidate)){if(session!=null){session=null;break;}session=candidate;}}}
                if(session==null||head(db,"SESSION",f.interval)!=null||competing(db,session)){state(db,e.id,"PROTECTED");continue;}
                archive(db,session);setHead(db,session);count++;
            }
            archive(db,e);setHead(db,e);count++;
        }return count;
    }
    long protectedNotifications(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM sync_received WHERE entity_type='NOTIFICATION' AND state NOT IN ('APPLIED','RESET_DISCARDED')",null)){c.moveToFirst();return c.getLong(0);}}
    // PC owns default durations in paired mode; these preferences are never applied as task events.
    int desktopDuration(String desktop,boolean rest){String key=rest?"rest":"focus";int fallback=rest?10:50;
        try(Cursor c=getReadableDatabase().rawQuery("SELECT after_json FROM sync_received WHERE device_id=? AND entity_type='SETTING' AND entity_id=? AND (origin IN ('LOCAL','BASELINE') OR (origin='MAINTENANCE' AND state='APPLIED')) AND state!='RESET_DISCARDED' AND (state='APPLIED' OR arrival>COALESCE((SELECT arrival FROM sync_received WHERE event_id=(SELECT value FROM meta WHERE key='accepted_reset')),0)) ORDER BY version DESC,arrival DESC LIMIT 1",new String[]{desktop,key})){
            if(c.moveToFirst()&&!c.isNull(0)){int n=Integer.parseInt(MobileData.decode(c.getString(0)).get("value"));if(n>=1&&n<=(rest?60:180))return n;}
        }catch(RuntimeException ignored){}return fallback;
    }
    String syncBreakdown(){StringBuilder b=new StringBuilder();try(Cursor c=getReadableDatabase().rawQuery("SELECT entity_type,state,COUNT(*) FROM sync_received WHERE state NOT IN ('APPLIED','RESET_DISCARDED') GROUP BY entity_type,state ORDER BY entity_type,state",null)){while(c.moveToNext()){if(b.length()>0)b.append(" · ");b.append(c.getString(0)).append("/").append(c.getString(1)).append(": ").append(c.getLong(2));}}return b.length()==0?"Nenhum evento recebido em espera.":b.toString();}
    long[] syncCounts(String owner){SQLiteDatabase db=getReadableDatabase();long out=0,waiting=0,conflicts=0;try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM sync_events WHERE device_id=? AND origin_sequence>?",new String[]{owner,Long.toString(pushCursor())})){c.moveToFirst();out=c.getLong(0);}try(Cursor c=db.rawQuery("SELECT state,COUNT(*) FROM sync_received WHERE state NOT IN ('APPLIED','RESET_DISCARDED') AND entity_type!='NOTIFICATION' AND NOT (entity_type='MAINTENANCE' AND action IN ('RESET_SYNC','RESET_ACK','RESET_REQUEST')) GROUP BY state",null)){while(c.moveToNext()){if("WAITING".equals(c.getString(0))||"READY".equals(c.getString(0)))waiting+=c.getLong(1);if("CONFLICT".equals(c.getString(0))||"INVALID".equals(c.getString(0)))conflicts+=c.getLong(1);}}return new long[]{out,waiting,conflicts};}
}

package io.github.dcckaue.focusflow.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.View;
import android.widget.RemoteViews;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;

/** User-visible timer; network activity only during an existing active interval. */
public final class FocusForeground extends Service {
    static volatile boolean visible,started;
    private static final int ID=2401;
    private static final String CONTROL="io.github.dcckaue.focusflow.mobile.TIMER_CONTROL";
    static final java.util.concurrent.atomic.AtomicLong changes=new java.util.concurrent.atomic.AtomicLong();
    private long focusVersion;
    private String focusEvent="";
    private boolean foreground;
    private final java.util.concurrent.atomic.AtomicBoolean controlling=new java.util.concurrent.atomic.AtomicBoolean();
    private static final String CHANNEL="focusflow_timer_v1";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService dbWorker=Executors.newSingleThreadExecutor(),netWorker=Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean reading=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean closed;
    private MobileFocus focus;private MobileFreeFocus free;
    private String published="";
    private long publishedDeadline=Long.MIN_VALUE;
    private boolean notificationsEnabled;
    private volatile long nextSync;
    private long syncDelay=1500;
    private final Runnable pulse=new Runnable(){public void run(){if(closed)return;refreshState();if(!visible&&(focus!=null||free!=null)&&SystemClock.elapsedRealtime()>=nextSync)sync();handler.postDelayed(this,500);}};
    static void ensure(Context c){if(started)return;started=true;try{c.startForegroundService(new Intent(c,FocusForeground.class));}catch(RuntimeException ex){started=false;android.util.Log.w("FocusFlow","Temporizador externo indisponível",ex);}}
    @Override public void onCreate(){super.onCreate();started=true;NotificationManager nm=getSystemService(NotificationManager.class);NotificationChannel channel=new NotificationChannel(CHANNEL,MobileTimerAlerts.text(this,"Temporizador FocusFlow","FocusFlow timer"),NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.enableVibration(false);nm.createNotificationChannel(channel);MobileTimerAlerts.channels(this);}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(!foreground){try{startForeground(ID,notification(null));foreground=true;}catch(RuntimeException ex){stopSelf();return START_NOT_STICKY;}}
        if(i!=null&&CONTROL.equals(i.getAction()))command(i.getStringExtra("interval"),i.getLongExtra("version",-1),i.getStringExtra("event"),i.getStringExtra("command"));
        handler.removeCallbacks(pulse);handler.post(pulse);return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent i){return null;}
    private android.content.SharedPreferences prefs(){return getSharedPreferences(MobileTime.PREFS,MODE_PRIVATE);}
    private MobilePalette timerPalette(){return MobilePalette.of(MobilePalette.Element.parse(prefs().getString("element",null)),prefs().getBoolean("light",false));}
    private String timerStyle(){return prefs().getString("element", "CLASSIC")+":"+prefs().getBoolean("light",false)+":"+MobileTimerAlerts.english(this);}
    private int resource(String type,String name){return getResources().getIdentifier(name,type,getPackageName());}
    private String tr(String pt,String en){return MobileTimerAlerts.text(this,pt,en);}
    private String stateLabel(MobileFocus f,long left){return MobileTimerUi.label(f,left,MobileTimerAlerts.english(this));}
    private String commandLabel(String command){return MobileTimerUi.PAUSE.equals(command)?tr("Pausar","Pause"):tr("Continuar","Resume");}
    private PendingIntent commandIntent(MobileFocus f,String action){
        Intent i=new Intent(this,FocusForeground.class).setAction(CONTROL)
            .setData(new android.net.Uri.Builder().scheme("focusflow-timer").authority("control").appendPath(f.interval).appendPath(Long.toString(focusVersion)).appendPath(focusEvent).appendPath(action).build())
            .putExtra("interval",f.interval).putExtra("version",focusVersion).putExtra("event",focusEvent).putExtra("command",action);
        return PendingIntent.getService(this,2403,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private void command(String interval,long version,String event,String action){
        if(closed||MainActivity.externalTimerBlocked()||!controlling.compareAndSet(false,true))return;
        try{dbWorker.execute(()->{
            try(MobileDatabase db=new MobileDatabase(this)){
                if(closed||MainActivity.externalTimerBlocked())return;
                MobileData.Entity h=db.focusHead();MobileFocus f=h==null||h.deleted()?null:MobileFocus.from(h.fields);Instant now=MobileTime.now(this);
                if(h!=null&&MobileTimerUi.accepts(f,h.version,h.eventId,interval,version,event,action,now)){
                    db.focusChange(h.version,f.toggle(now),now);changes.incrementAndGet();nextSync=0;
                }
            }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Timer control changed; refresh",ex);}
            finally{controlling.set(false);handler.post(()->{if(!closed)refreshState();});}
        });}catch(RejectedExecutionException ex){controlling.set(false);}
    }
    private RemoteViews timerView(String layout,MobileFocus f,long left,long base,PendingIntent tap){
        int layoutId=resource("layout",layout), root=resource("id","ff_timer_root"), label=resource("id","ff_timer_label"), clock=resource("id","ff_timer_clock"), fixed=resource("id","ff_timer_fixed");
        if(layoutId==0||root==0||label==0||clock==0||fixed==0)return null;
        MobilePalette p=timerPalette();boolean running=f!=null&&f.running()&&left>0;
        RemoteViews v=new RemoteViews(getPackageName(),layoutId);
        v.setInt(root,"setBackgroundColor",p.panel);v.setTextColor(label,p.accent);v.setTextColor(clock,p.text);v.setTextColor(fixed,p.text);
        v.setTextViewText(label,stateLabel(f,left));v.setViewVisibility(clock,running?View.VISIBLE:View.GONE);v.setViewVisibility(fixed,running?View.GONE:View.VISIBLE);
        v.setChronometerCountDown(clock,true);v.setChronometer(clock,base,null,running);v.setTextViewText(fixed,f==null?"--:--":MobileFocus.display(left));v.setOnClickPendingIntent(root,tap);
        int hint=resource("id","ff_timer_hint");if(layout.equals("ff_timer_notification_big")&&hint!=0){v.setTextColor(hint,p.muted);v.setTextViewText(hint,f!=null&&left==0?tr("Aguardando conclusão sincronizada","Waiting for synced completion"):f!=null&&!f.running()?tr("Sessão pausada · toque para abrir","Session paused · tap to open"):tr("Toque para abrir o FocusFlow","Tap to open FocusFlow"));}
        return v;
    }
    private Notification freeNotification(MobileFreeFocus f){
        long elapsed=f.elapsedAt(Instant.now());int small=resource("drawable","ff_timer_notification");
        return new Notification.Builder(this,CHANNEL).setSmallIcon(small==0?android.R.drawable.ic_lock_idle_alarm:small)
            .setContentTitle("FocusFlow · "+tr("Sessão livre","Free session"))
            .setContentText(f.running?tr("Em andamento · toque para abrir","Running · tap to open"):tr("Pausada · ","Paused · ")+MobileFreeFocus.display(elapsed))
            .setContentIntent(MobileTimerAlerts.tap(this)).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setColor(timerPalette().accent)
            .setShowWhen(f.running).setWhen(System.currentTimeMillis()-elapsed).setUsesChronometer(f.running).setChronometerCountDown(false).build();
    }
    private Notification notification(MobileFocus f){long left=f==null?0:f.remainingAt(MobileTime.now(this));boolean running=f!=null&&f.running()&&left>0;String title="FocusFlow · "+stateLabel(f,left);
        String body=f==null?tr("Carregando cronômetro","Loading timer"):left==0?tr("Aguardando conclusão sincronizada","Waiting for synced completion"):MobileFocus.display(left)+tr(" restantes"," remaining");
        PendingIntent tap=MobileTimerAlerts.tap(this);
        int small=resource("drawable","ff_timer_notification");
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(small==0?android.R.drawable.ic_lock_idle_alarm:small).setContentTitle(title).setContentText(body).setContentIntent(tap).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).setColor(timerPalette().accent).setShowWhen(running).setWhen(running?System.currentTimeMillis()+left:System.currentTimeMillis()).setUsesChronometer(running).setChronometerCountDown(running);
        String action=MobileTimerUi.action(f,left);
        if(action!=null){int glyph=MobileTimerUi.PAUSE.equals(action)?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play;b.addAction(new Notification.Action.Builder(glyph,commandLabel(action),commandIntent(f,action)).build());}
        // Native Chronometer in SystemUI ticks itself; no per-second notification reposts.
        try{long base=SystemClock.elapsedRealtime()+left;RemoteViews compact=timerView("ff_timer_notification",f,left,base,tap),big=timerView("ff_timer_notification_big",f,left,base,tap);
            if(compact!=null&&big!=null)b.setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(compact).setCustomBigContentView(big).setShowWhen(false).setUsesChronometer(false);
        }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Usando notificação padrão",ex);}
        return b.build();
    }
    private void refreshState(){if(!reading.compareAndSet(false,true))return;try{dbWorker.execute(()->{try(MobileDatabase db=new MobileDatabase(this)){
            MobileData.Entity h=db.focusHead();MobileFocus f=h==null||h.deleted()?null:MobileFocus.from(h.fields);Instant now=MobileTime.now(this);
            if(!visible&&!MainActivity.externalTimerBlocked()&&f!=null&&f.running()&&f.remainingAt(now)==0&&db.mayFinishFocus(h.version)){try{db.focusEnd(h.version,true,now);prefs().edit().putBoolean("next_rest",!f.rest()).apply();MobileTimerAlerts.completed(this,f);changes.incrementAndGet();f=null;nextSync=0;}catch(RuntimeException ignored){/* version raced; reload next pulse */}}
            MobileFreeFocus local=db.freeFocus();if(f!=null&&local!=null&&local.running&&!MainActivity.externalTimerBlocked()){local=db.freePauseForCountdown(Instant.now());changes.incrementAndGet();}final MobileFreeFocus nextFree=local;final MobileFocus next=f;final String event=h==null?"":h.eventId;final long version=h==null?0:h.version;handler.post(()->{if(closed)return;focus=next;free=nextFree;focusVersion=version;focusEvent=event;if(next==null&&nextFree!=null){String key="free:"+nextFree.encode()+":"+timerStyle();if(!key.equals(published)){published=key;publishedDeadline=0;try{getSystemService(NotificationManager.class).notify(ID,freeNotification(nextFree));}catch(SecurityException ignored){}}return;}if(next==null){if(!visible&&prefs().getBoolean("auto_sync",false)&&MainActivity.PAIR_BUSY.get()){return;}if(!visible&&prefs().getBoolean("auto_sync",false)&&nextSync==0){sync();return;}stopSelf();return;}long left=next.remainingAt(MobileTime.now(this));long deadline=next.running()&&left>0?SystemClock.elapsedRealtime()+left:0;String key=event+":"+(left==0)+":"+timerStyle();NotificationManager nm=getSystemService(NotificationManager.class);boolean enabled=nm.areNotificationsEnabled();if(!key.equals(published)||Math.abs(deadline-publishedDeadline)>750||enabled!=notificationsEnabled){published=key;publishedDeadline=deadline;notificationsEnabled=enabled;try{nm.notify(ID,notification(next));}catch(SecurityException ignored){}}});
        }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Não foi possível atualizar temporizador",ex);}finally{reading.set(false);}});}catch(RejectedExecutionException e){reading.set(false);}}
    private boolean lanAllowed(){return Build.VERSION.SDK_INT<37||getApplicationInfo().targetSdkVersion<37||checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK")==PackageManager.PERMISSION_GRANTED;}
    private void sync(){nextSync=SystemClock.elapsedRealtime()+syncDelay;if(!prefs().getBoolean("auto_sync",false)||!lanAllowed()||!MainActivity.PAIR_BUSY.compareAndSet(false,true))return;String owner=prefs().getString("device_id","");try{netWorker.execute(()->{boolean ok=false;try{MobileSyncJob.Result r=MobileSyncJob.run(getApplicationContext(),UUID.fromString(owner));ok=r.issue.isEmpty();}catch(Exception ignored){}finally{MainActivity.PAIR_BUSY.set(false);final boolean success=ok;handler.post(()->{syncDelay=MobileSyncRetry.next(syncDelay,success,250);nextSync=SystemClock.elapsedRealtime()+syncDelay;});}});}catch(RejectedExecutionException e){MainActivity.PAIR_BUSY.set(false);}}
    @Override public void onDestroy(){if(!visible)MobileSyncJob.disconnect();closed=true;started=false;handler.removeCallbacksAndMessages(null);dbWorker.shutdownNow();netWorker.shutdown();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}

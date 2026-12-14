package io.github.dcckaue.focusflow.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;

/** User-visible timer; network activity only during an existing active interval. */
public final class FocusForeground extends Service {
    static volatile boolean visible,started;
    private static final int ID=2401;
    private static final String CHANNEL="focusflow_timer_v1";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService dbWorker=Executors.newSingleThreadExecutor(),netWorker=Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean reading=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean closed;
    private MobileFocus focus;
    private String published="";
    private long publishedDeadline=Long.MIN_VALUE;
    private boolean notificationsEnabled;
    private volatile long nextSync;
    private long syncDelay=1500;
    private WindowManager wm;private LinearLayout overlay;private TextView overlayLabel,overlayClock;private ProgressBar overlayProgress;private WindowManager.LayoutParams overlayParams;private String overlayStyle="";
    private final Runnable pulse=new Runnable(){public void run(){if(closed)return;refreshState();if(focus!=null)renderOverlay();if(!visible&&focus!=null&&SystemClock.elapsedRealtime()>=nextSync)sync();handler.postDelayed(this,500);}};
    static void ensure(Context c){if(started)return;started=true;try{c.startForegroundService(new Intent(c,FocusForeground.class));}catch(RuntimeException ex){started=false;android.util.Log.w("FocusFlow","Temporizador externo indisponível",ex);}}
    @Override public void onCreate(){super.onCreate();started=true;NotificationManager nm=getSystemService(NotificationManager.class);NotificationChannel channel=new NotificationChannel(CHANNEL,"Temporizador FocusFlow",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.enableVibration(false);nm.createNotificationChannel(channel);wm=getSystemService(WindowManager.class);}
    @Override public int onStartCommand(Intent i,int flags,int startId){try{startForeground(ID,notification(null));}catch(RuntimeException ex){stopSelf();return START_NOT_STICKY;}handler.removeCallbacks(pulse);handler.post(pulse);return START_NOT_STICKY;}
    @Override public IBinder onBind(Intent i){return null;}
    private android.content.SharedPreferences prefs(){return getSharedPreferences(MobileTime.PREFS,MODE_PRIVATE);}
    private MobilePalette timerPalette(){return MobilePalette.of(MobilePalette.Element.parse(prefs().getString("element",null)),prefs().getBoolean("light",false));}
    private String timerStyle(){return prefs().getString("element", "CLASSIC")+":"+prefs().getBoolean("light",false);}
    private int resource(String type,String name){return getResources().getIdentifier(name,type,getPackageName());}
    private String stateLabel(MobileFocus f,long left){return f==null?"Carregando":left==0?"Sincronizando":!f.running()?"Pausado":f.rest()?"Descanso":"Em foco";}
    private RemoteViews timerView(String layout,MobileFocus f,long left,long base,PendingIntent tap){
        int layoutId=resource("layout",layout), root=resource("id","ff_timer_root"), label=resource("id","ff_timer_label"), clock=resource("id","ff_timer_clock"), fixed=resource("id","ff_timer_fixed");
        if(layoutId==0||root==0||label==0||clock==0||fixed==0)return null;
        MobilePalette p=timerPalette();boolean running=f!=null&&f.running()&&left>0;
        RemoteViews v=new RemoteViews(getPackageName(),layoutId);
        v.setInt(root,"setBackgroundColor",p.panel);v.setTextColor(label,p.accent);v.setTextColor(clock,p.text);v.setTextColor(fixed,p.text);
        v.setTextViewText(label,stateLabel(f,left));v.setViewVisibility(clock,running?View.VISIBLE:View.GONE);v.setViewVisibility(fixed,running?View.GONE:View.VISIBLE);
        v.setChronometerCountDown(clock,true);v.setChronometer(clock,base,null,running);v.setTextViewText(fixed,f==null?"--:--":MobileFocus.display(left));v.setOnClickPendingIntent(root,tap);
        int hint=resource("id","ff_timer_hint");if(layout.equals("ff_timer_notification_big")&&hint!=0){v.setTextColor(hint,p.muted);v.setTextViewText(hint,f!=null&&left==0?"Aguardando conclusão sincronizada":f!=null&&!f.running()?"Sessão pausada · toque para abrir":"Toque para abrir o FocusFlow");}
        return v;
    }
    private Notification notification(MobileFocus f){long left=f==null?0:f.remainingAt(MobileTime.now(this));boolean running=f!=null&&f.running()&&left>0;String title="FocusFlow · "+stateLabel(f,left);
        String body=f==null?"Carregando cronômetro":left==0?"Aguardando conclusão sincronizada":MobileFocus.display(left)+" restantes";
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        int small=resource("drawable","ff_timer_notification");
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(small==0?android.R.drawable.ic_lock_idle_alarm:small).setContentTitle(title).setContentText(body).setContentIntent(tap).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setColor(timerPalette().accent).setShowWhen(running).setWhen(running?System.currentTimeMillis()+left:System.currentTimeMillis()).setUsesChronometer(running).setChronometerCountDown(running);
        // Native Chronometer in SystemUI ticks itself; no per-second notification reposts.
        try{long base=SystemClock.elapsedRealtime()+left;RemoteViews compact=timerView("ff_timer_notification",f,left,base,tap),big=timerView("ff_timer_notification_big",f,left,base,tap);
            if(compact!=null&&big!=null)b.setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(compact).setCustomBigContentView(big).setShowWhen(false).setUsesChronometer(false);
        }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Usando notificação padrão",ex);}
        return b.build();
    }
    private void refreshState(){if(!reading.compareAndSet(false,true))return;try{dbWorker.execute(()->{try(MobileDatabase db=new MobileDatabase(this)){
            MobileData.Entity h=db.focusHead();MobileFocus f=h==null||h.deleted()?null:MobileFocus.from(h.fields);Instant now=MobileTime.now(this);
            if(!visible&&f!=null&&f.running()&&f.remainingAt(now)==0&&db.mayFinishFocus(h.version)){try{db.focusEnd(h.version,true,now);prefs().edit().putBoolean("next_rest",!f.rest()).apply();f=null;nextSync=0;}catch(RuntimeException ignored){/* version raced; reload next pulse */}}
            final MobileFocus next=f;final String event=h==null?"":h.eventId;handler.post(()->{if(closed)return;focus=next;if(next==null){removeOverlay();if(!visible&&prefs().getBoolean("auto_sync",false)&&MainActivity.PAIR_BUSY.get()){return;}if(!visible&&prefs().getBoolean("auto_sync",false)&&nextSync==0){sync();return;}stopSelf();return;}long left=next.remainingAt(MobileTime.now(this));long deadline=next.running()&&left>0?SystemClock.elapsedRealtime()+left:0;String key=event+":"+(left==0)+":"+timerStyle();NotificationManager nm=getSystemService(NotificationManager.class);boolean enabled=nm.areNotificationsEnabled();if(!key.equals(published)||Math.abs(deadline-publishedDeadline)>750||enabled!=notificationsEnabled){published=key;publishedDeadline=deadline;notificationsEnabled=enabled;try{nm.notify(ID,notification(next));}catch(SecurityException ignored){}}renderOverlay();});
        }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Não foi possível atualizar temporizador",ex);}finally{reading.set(false);}});}catch(RejectedExecutionException e){reading.set(false);}}
    private boolean lanAllowed(){return Build.VERSION.SDK_INT<37||getApplicationInfo().targetSdkVersion<37||checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK")==PackageManager.PERMISSION_GRANTED;}
    private void sync(){nextSync=SystemClock.elapsedRealtime()+syncDelay;if(!prefs().getBoolean("auto_sync",false)||!lanAllowed()||!MainActivity.PAIR_BUSY.compareAndSet(false,true))return;String owner=prefs().getString("device_id","");try{netWorker.execute(()->{boolean ok=false;try{MobileSyncJob.Result r=MobileSyncJob.run(getApplicationContext(),UUID.fromString(owner));ok=r.issue.isEmpty();}catch(Exception ignored){}finally{MainActivity.PAIR_BUSY.set(false);final boolean success=ok;handler.post(()->{syncDelay=success?250:Math.min(30_000,Math.max(1000,syncDelay*2));nextSync=SystemClock.elapsedRealtime()+syncDelay;});}});}catch(RejectedExecutionException e){MainActivity.PAIR_BUSY.set(false);}}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView overlayText(float size,boolean mono){TextView t=new TextView(this);t.setTextSize(size);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setIncludeFontPadding(false);t.setTypeface(mono?Typeface.MONOSPACE:Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void clampOverlay(View v,WindowManager.LayoutParams params){android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();params.x=Math.max(0,Math.min(Math.max(0,metrics.widthPixels-Math.max(v.getWidth(),params.width)),params.x));params.y=Math.max(0,Math.min(Math.max(0,metrics.heightPixels-Math.max(v.getHeight(),dp(116))-dp(30)),params.y));}
    private void renderOverlay(){if(visible||focus==null||!prefs().getBoolean("timer_overlay",false)||!Settings.canDrawOverlays(this)){removeOverlay();return;}
        if(overlay==null){
            LinearLayout view=new LinearLayout(this);view.setOrientation(LinearLayout.VERTICAL);view.setGravity(Gravity.CENTER);view.setPadding(dp(14),dp(12),dp(14),dp(12));
            TextView label=overlayText(12,false),clock=overlayText(42,true);clock.setAutoSizeTextTypeUniformWithConfiguration(24,42,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);progress.setIndeterminate(false);
            view.addView(label,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams clockLp=new LinearLayout.LayoutParams(-1,dp(58));clockLp.topMargin=dp(3);view.addView(clock,clockLp);
            LinearLayout.LayoutParams progressLp=new LinearLayout.LayoutParams(-1,dp(6));progressLp.topMargin=dp(7);view.addView(progress,progressLp);
            int width=Math.min(dp(216),Math.max(dp(100),getResources().getDisplayMetrics().widthPixels-dp(16)));
            WindowManager.LayoutParams params=new WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);params.gravity=Gravity.TOP|Gravity.START;params.x=prefs().getInt("timer_overlay_x",dp(12));params.y=prefs().getInt("timer_overlay_y",dp(100));clampOverlay(view,params);
            view.setContentDescription("Temporizador FocusFlow. Arraste para mover. Toque para abrir.");view.setClickable(true);view.setOnClickListener(v->{try{startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));}catch(RuntimeException ignored){}});
            view.setOnTouchListener(new View.OnTouchListener(){float x,y;int px,py;boolean moved;public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();px=params.x;py=params.y;moved=false;return true;case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-x,dy=e.getRawY()-y;if(!moved&&Math.hypot(dx,dy)<ViewConfiguration.get(FocusForeground.this).getScaledTouchSlop())return true;moved=true;params.x=px+Math.round(dx);params.y=py+Math.round(dy);clampOverlay(v,params);try{wm.updateViewLayout(v,params);}catch(RuntimeException ignored){}return true;case MotionEvent.ACTION_UP:if(moved)prefs().edit().putInt("timer_overlay_x",params.x).putInt("timer_overlay_y",params.y).apply();else v.performClick();return true;default:return true;}}});
            try{wm.addView(view,params);overlay=view;overlayLabel=label;overlayClock=clock;overlayProgress=progress;overlayParams=params;overlayStyle="";}catch(RuntimeException ex){return;}}
        if(!overlayStyle.equals(timerStyle())){overlayStyle=timerStyle();MobilePalette p=timerPalette();GradientDrawable bg=new GradientDrawable();bg.setColor(p.panel);bg.setCornerRadius(dp(18));bg.setStroke(dp(1),p.accent);overlay.setBackground(bg);overlayLabel.setTextColor(p.accent);overlayClock.setTextColor(p.text);overlayProgress.setProgressTintList(ColorStateList.valueOf(p.accent));overlayProgress.setProgressBackgroundTintList(ColorStateList.valueOf(p.border));}
        long left=focus.remainingAt(MobileTime.now(this));overlayLabel.setText(stateLabel(focus,left).toUpperCase(java.util.Locale.ROOT));overlayClock.setText(MobileFocus.display(left));overlayProgress.setProgress((int)Math.max(0,Math.min(1000,1000-left*1000/(focus.minutes*60000L))));}
    private void removeOverlay(){if(overlay!=null){try{wm.removeView(overlay);}catch(RuntimeException ignored){}overlay=null;overlayLabel=null;overlayClock=null;overlayProgress=null;overlayParams=null;}}
    @Override public void onDestroy(){if(!visible)MobileSyncJob.disconnect();closed=true;started=false;handler.removeCallbacksAndMessages(null);removeOverlay();dbWorker.shutdownNow();netWorker.shutdown();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}

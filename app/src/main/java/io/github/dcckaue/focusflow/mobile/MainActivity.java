package io.github.dcckaue.focusflow.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.Toast;
import android.text.InputType;
import android.text.InputFilter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

/** Native Android shell with local, offline-first storage. Transport is not connected yet. */
public final class MainActivity extends Activity {
    private String tr(String value) { return UiLanguage.text(value, prefs != null && "en".equals(prefs.getString("ui.language", "pt"))); }
    private boolean isEnglishUi() { return prefs != null && "en".equals(prefs.getString("ui.language", "pt")); }
    private Locale uiLocale() { return isEnglishUi()?Locale.US:Locale.forLanguageTag("pt-BR"); }
    private static final Locale PT = new Locale("pt","BR");
    private static final String PREFS="focusflow_mobile_v1";
    private final MobilePage[] tabs={MobilePage.DASHBOARD,MobilePage.TASKS,MobilePage.FOCUS,MobilePage.HISTORY,MobilePage.SETTINGS};
    private static final String[] ICON_NAMES={"ff_home","ff_tasks","ff_focus","ff_chart","ff_settings"};
    private final int[] icons=new int[ICON_NAMES.length];
    private final Map<String,Integer> resourceIds=new java.util.HashMap<>();

    // The generated R class belongs to the Gradle namespace, not necessarily this Java package.
    private int resourceId(String type,String name){
        String key=type+"/"+name;
        Integer cached=resourceIds.get(key);
        if(cached!=null)return cached;
        int id=getResources().getIdentifier(name,type,getPackageName());
        if(id==0)throw new android.content.res.Resources.NotFoundException("FocusFlow: recurso ausente: "+key);
        resourceIds.put(key,id);
        return id;
    }
    private SharedPreferences prefs;
    private MobilePalette.Element element;
    private MobilePalette palette;
    private MobileUi ui;
    private MobileCategoryIcons categoryIcons;
    private MobileCategoryCatalog categoryCatalog;
    private boolean categoryBusy;
    private MobilePage page;
    private MobileSettingsIndex.Section settingsSection;
    private String settingsQuery="";
    private boolean light;
    private String deviceId;
    private LinearLayout root,content,nav;
    private TextView syncStatusText,pairStatusText,syncDataText,syncPendingText,syncLastText;
    private long lastOverviewRefresh;
    private boolean syncProblem=false;
    private ScrollView scroll;
    private View navLine;
    private MobileDatabase database;
    private List<MobileData.Entity> records;
    private MobileData.Dashboard stats;
    private long journalCount;
    private boolean storageOk;
    private boolean showGoals,showArchived;
    private final MobileCompactSections compactSections=new MobileCompactSections();
    private final Map<String,Integer> planningTaskLimits=new java.util.HashMap<>();
    private int planningGoalLimit=6;
    private int taskStatus=1,taskListLimit=60;
    private String taskQuery="",taskCategory="",taskPriority="";
    private String goalQuery="",goalCategory="";
    private String goalDetailId=null;private int goalDetailTab,goalDetailTaskLimit=40,goalDetailSessionLimit=20,goalListScroll,goalListLimit=40;
    private LocalDate goalDetailReference;
    private java.time.YearMonth calendarMonth=java.time.YearMonth.now();
    private LocalDate selectedDate;
    private boolean progressSessions;
    private int summaryDays=7;
    private MobileHistory.Period analyticsPeriod=MobileHistory.Period.WEEK;
    private LocalDate analyticsAnchor,analyticsDay;
    private java.time.YearMonth analyticsMonth;
    private MobileHistoryBrowser.Range historyRange=MobileHistoryBrowser.Range.LAST_7;
    private LocalDate historyAnchor,historyFrom,historyTo;
    private String historyQuery="",historyGoal=null,historyCategory=null;
    private int historyPage=0,historyPageSize=10;
    private View historyListHeader;
    private MobileData.Entity focusHead;
    private MobileFocus activeFocus;
    private MobileFreeFocus freeFocus;
    private FocusDial focusDial;
    private TextView focusToggle,focusCancel,focusReset,dashboardLive;
    private String preparedGoal="",preparedTask="";
    private int focusOverride,restOverride;
    private final android.os.Handler timerHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private long seenTimerChanges;
    static boolean externalTimerBlocked(){return SNAPSHOT_BUSY.get();}
    private final Runnable timerTick=new Runnable(){public void run(){
        long generation=FocusForeground.changes.get();
        if(generation!=seenTimerChanges&&!localMaintenance&&!SNAPSHOT_BUSY.get()){seenTimerChanges=generation;refreshKeepScroll();kickSync();}
        if(!localMaintenance&&!SNAPSHOT_BUSY.get()&&storageOk&&activeFocus!=null&&activeFocus.running()){
            Instant now=MobileTime.now(MainActivity.this);if(activeFocus.remainingAt(now)==0&&database.mayFinishFocus(focusVersion())){try{database.focusEnd(focusHead.version,true,now);prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();MobileTimerAlerts.completed(MainActivity.this,activeFocus);Toast.makeText(MainActivity.this,tr(activeFocus.rest()?"Descanso concluído!":"Pomodoro concluído!"),Toast.LENGTH_LONG).show();refreshKeepScroll();}catch(RuntimeException e){refreshKeepScroll();}}
            else{if(focusDial!=null&&page==MobilePage.FOCUS)updateDial();if(dashboardLive!=null&&page==MobilePage.DASHBOARD)updateDashboardFocus();}
        }
        if(freeFocus!=null&&activeFocus==null&&storageOk&&!localMaintenance&&!SNAPSHOT_BUSY.get()){if(page==MobilePage.FOCUS)updateDial();if(page==MobilePage.DASHBOARD)updateDashboardFocus();}
        if(page==MobilePage.SYNC&&android.os.SystemClock.elapsedRealtime()-lastOverviewRefresh>=1000)updateSyncOverview();
        timerHandler.postDelayed(this,500);
    }};
    private int duration(boolean rest){if(storageOk&&pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false))return database.desktopDuration(pairState.desktop.toString(),rest);int n=prefs.getInt(rest?"rest_minutes":"focus_minutes",rest?10:50);return Math.max(1,Math.min(rest?60:180,n));}
    private boolean prepareFree(){return prefs.getBoolean("focus.free.mode",false);}
    private boolean prepareRest(){return prefs.getBoolean("next_rest",false);}
    private long focusVersion(){return focusHead==null?0:focusHead.version;}


    // Public GitHub releases; checks run only while this activity is visible.
    private static final long RELEASE_INTERVAL_MS=30*60*1000L;
    private boolean releaseVisible,releaseBusy;
    private AlertDialog downloadDialog;
    private java.io.File pendingUpdate;
    private static final int LAN_REQUEST=607;
    private static final int UPDATE_PERMISSION_REQUEST=9431;
    private long lastReleaseCheck=-1;
    private AlertDialog releaseDialog;
    private String updateText(String pt,String en){return "en".equals(prefs.getString("ui.language","pt"))?en:pt;}
    private final Runnable releaseTick=new Runnable(){public void run(){
        if(!releaseVisible)return;
        checkPublicRelease(false);timerHandler.postDelayed(this,60000L);
    }};
    private void resumeReleaseChecks(){releaseVisible=true;timerHandler.removeCallbacks(releaseTick);timerHandler.postDelayed(releaseTick,2500);}
    private void pauseReleaseChecks(){
        releaseVisible=false;timerHandler.removeCallbacks(releaseTick);
        if(releaseDialog!=null){releaseDialog.dismiss();releaseDialog=null;}
    }
    private void releaseMessage(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void checkPublicRelease(boolean manual){
        if(!releaseVisible||isFinishing()||isDestroyed())return;
        if(ApkUpdates.isDev(this)){if(manual)releaseMessage(updateText("Ambiente DEV: atualização pelo BAT.","DEV environment: updates via BAT."));return;}
        if(!manual&&(prefs.getString("ui.language","").isEmpty()||activeFocus!=null||freeFocus!=null||directOfferDialog!=null||directCodeDialog!=null||localMaintenance||SNAPSHOT_BUSY.get()))return;
        if(releaseBusy||releaseDialog!=null||downloadDialog!=null||pendingUpdate!=null){if(manual)releaseMessage(updateText("Verificação já em andamento.","Update check already running."));return;}
        long now=android.os.SystemClock.elapsedRealtime();
        if(!manual&&lastReleaseCheck>=0&&now-lastReleaseCheck<RELEASE_INTERVAL_MS)return;
        lastReleaseCheck=now;releaseBusy=true;
        String installed=GitHubUpdates.version(this);
        if(manual)releaseMessage(updateText("Verificando atualizações...","Checking for updates..."));
        Thread worker=new Thread(()->{
            ReleaseSupport.Result result=null;Exception failure=null;
            try{result=GitHubUpdates.check(installed);}catch(Exception ex){failure=ex;}
            ReleaseSupport.Result found=result;Exception error=failure;
            runOnUiThread(()->{
                releaseBusy=false;
                if(!releaseVisible||isFinishing()||isDestroyed()){lastReleaseCheck=-1;return;}
                if(!manual&&(activeFocus!=null||freeFocus!=null||directOfferDialog!=null||directCodeDialog!=null||localMaintenance||SNAPSHOT_BUSY.get())){lastReleaseCheck=-1;return;}
                if(error!=null){if(manual)releaseMessage(updateText("Não foi possível consultar o GitHub. Confira a conexão e tente novamente.","Could not check GitHub. Check your connection and try again."));return;}
                if(found.status==ReleaseSupport.Status.AVAILABLE){showReleaseOffer(found,installed);return;}
                if(!manual)return;
                String message;
                switch(found.status){
                    case CURRENT: message=updateText("Nenhuma atualização mais recente disponível.","No newer update available.");break;
                    case NO_ASSET: message=updateText("A nova release ainda não contém o APK oficial e seu arquivo de verificação.","The new release does not yet include the official APK and its checksum file.");break;
                    case NO_RELEASE: message=updateText("Nenhuma release pública acessível encontrada.","No accessible public release found.");break;
                    default:message=updateText("A versão publicada não segue o padrão v1.0.0.","The published version does not match the v1.0.0 format.");
                }
                releaseMessage(message);
            });
        },"focusflow-release-check");worker.setDaemon(true);worker.start();
    }
    private void showReleaseOffer(ReleaseSupport.Result result,String installed){
        if(releaseDialog!=null||!releaseVisible||isFinishing()||isDestroyed())return;
        String message=updateText("Versão instalada: ","Installed version: ")+installed+"\n"+
                updateText("Nova versão: ","New version: ")+result.version+"\n\n"+
                (result.notes.trim().isEmpty()?updateText("Atualização oficial do FocusFlow.","Official FocusFlow update."):result.notes)+"\n\n"+
                updateText("O FocusFlow baixará e verificará o APK oficial. Confirme a instalação no Android; não desinstale o aplicativo atual.","FocusFlow will download and verify the official APK. Confirm installation in Android; do not uninstall the current app.");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(updateText("Nova atualização disponível!","New update available!"))
                .setMessage(message).setPositiveButton(updateText("Baixar atualização","Download update"),(d,w)->{
                    downloadPublicRelease(result);
                }).setNegativeButton(updateText("Lembrar mais tarde","Remind me later"),null).create();
        releaseDialog=dialog;dialog.setOnDismissListener(d->{if(releaseDialog==dialog)releaseDialog=null;});dialog.show();
    }

    private void downloadPublicRelease(ReleaseSupport.Result result){
        if(releaseBusy||downloadDialog!=null)return;
        releaseBusy=true;
        java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean(false);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(24),dp(12),dp(24),dp(12));
        TextView label=new TextView(this);label.setText(updateText("Preparando download...","Preparing download..."));panel.addView(label);
        android.widget.ProgressBar bar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setIndeterminate(true);panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(24)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(updateText("Atualizando FocusFlow","Updating FocusFlow")).setView(panel).setNegativeButton(updateText("Cancelar","Cancel"),(d,w)->cancelled.set(true)).create();
        dialog.setOnCancelListener(d->cancelled.set(true));downloadDialog=dialog;dialog.show();
        new Thread(()->{
            java.io.File file=null;Exception failure=null;
            try{file=ApkUpdates.download(getApplicationContext(),result,cancelled,(count,total,speed)->runOnUiThread(()->{
                if(downloadDialog!=dialog||isDestroyed())return;
                bar.setIndeterminate(total<=0);if(total>0)bar.setProgress((int)Math.min(100,count*100/total));
                label.setText(String.format(Locale.getDefault(),"%.1f MB / %s · %.1f MB/s",count/1048576.0,total>0?String.format(Locale.getDefault(),"%.1f MB",total/1048576.0):"?",speed/1048576.0));
            }));}catch(Exception ex){failure=ex;}
            java.io.File ready=file;Exception error=failure;
            runOnUiThread(()->{
                releaseBusy=false;if(downloadDialog==dialog){downloadDialog=null;dialog.dismiss();}
                if(cancelled.get()||isFinishing()||isDestroyed()||!releaseVisible){if(ready!=null)ready.delete();return;}
                if(error!=null){new AlertDialog.Builder(this).setTitle(updateText("Não foi possível atualizar","Update failed")).setMessage(error.getMessage()).setPositiveButton("OK",null).show();return;}
                pendingUpdate=ready;requestApkInstall();
            });
        },"focusflow-apk-download").start();
    }
    private void requestApkInstall(){
        if(pendingUpdate==null)return;
        if(!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle(updateText("Permitir atualização","Allow update"))
                .setMessage(updateText("Autorize a instalação de aplicativos por esta fonte nas configurações do Android. Depois volte ao FocusFlow.","Allow installs from this source in Android settings, then return to FocusFlow."))
                .setNegativeButton(updateText("Cancelar","Cancel"),(d,w)->clearPendingUpdate())
                .setOnCancelListener(d->clearPendingUpdate())
                .setPositiveButton(updateText("Abrir configurações","Open settings"),(d,w)->{
                    try{startActivityForResult(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName())),UPDATE_PERMISSION_REQUEST);}catch(Exception ex){clearPendingUpdate();releaseMessage(ex.getMessage());}
                }).show();return;
        }
        try{ApkUpdates.openInstaller(this,pendingUpdate);pendingUpdate=null;}
        catch(Exception ex){clearPendingUpdate();releaseMessage(ex.getMessage());}
    }
    private void clearPendingUpdate(){if(pendingUpdate!=null)pendingUpdate.delete();pendingUpdate=null;}

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        for(int i=0;i<ICON_NAMES.length;i++)icons[i]=resourceId("drawable",ICON_NAMES[i]);
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        if(prefs.contains("timer_overlay")||prefs.contains("timer_overlay_x")||prefs.contains("timer_overlay_y")||prefs.contains("timer.overlay.size")||prefs.contains("timer.overlay.hidden"))
            prefs.edit().remove("timer_overlay").remove("timer_overlay_x").remove("timer_overlay_y").remove("timer.overlay.size").remove("timer.overlay.hidden").apply();
        element=MobilePalette.Element.parse(prefs.getString("element",null));
        light=prefs.getBoolean("light",false);
        deviceId=prefs.getString("device_id",null);
        try { UUID.fromString(deviceId); } catch (IllegalArgumentException | NullPointerException e) {
            deviceId=UUID.randomUUID().toString();
            prefs.edit().putString("device_id",deviceId).apply();
        }
        database=new MobileDatabase(this);
        page=MobilePage.parse(state==null?null:state.getString("page"));if(MobileTimerAlerts.OPEN_FOCUS.equals(getIntent().getAction())){page=MobilePage.FOCUS;getIntent().setAction(null);}
        if(state!=null){
            showGoals=state.getBoolean("showGoals",false);showArchived=state.getBoolean("showArchived",false);
            taskQuery=state.getString("taskQuery","");taskCategory=state.getString("taskCategory","");taskPriority=state.getString("taskPriority","");taskStatus=Math.max(0,Math.min(3,state.getInt("taskStatus",1)));
            String month=state.getString("calendarMonth"),date=state.getString("selectedDate");
            if(month!=null)try{calendarMonth=java.time.YearMonth.parse(month);}catch(RuntimeException ignored){}
            if(date!=null)try{selectedDate=LocalDate.parse(date);}catch(RuntimeException ignored){}
            goalQuery=state.getString("goalQuery","");goalCategory=state.getString("goalCategory","");
            goalDetailId=state.getString("goalDetailId");goalDetailTab=Math.max(0,Math.min(2,state.getInt("goalDetailTab",0)));
            goalListScroll=state.getInt("goalListScroll",0);goalListLimit=Math.max(40,state.getInt("goalListLimit",40));goalDetailTaskLimit=Math.max(40,state.getInt("goalDetailTaskLimit",40));goalDetailSessionLimit=Math.max(20,state.getInt("goalDetailSessionLimit",20));String reference=state.getString("goalDetailReference");
            if(reference!=null)try{goalDetailReference=LocalDate.parse(reference);}catch(RuntimeException ignored){}
            if(showGoals&&goalDetailId==null&&state.getString("planningUnified")==null){taskQuery=goalQuery;taskCategory=goalCategory;}
            compactSections.restore(state.getStringArrayList("compactSections"));
            planningGoalLimit=Math.max(6,state.getInt("compactGoalLimit",6));
            if(goalDetailId!=null)showGoals=true;
        }
        if(state!=null){
            boolean legacyStats=state.getBoolean("dashboardDetailed",false);
            progressSessions=state.getBoolean("progressSessions",page==MobilePage.HISTORY&&!legacyStats);
            summaryDays=MobileProgressSummary.validDays(state.getInt("summaryDays",7));
            page=MobilePage.restore(page,legacyStats);
            try{analyticsPeriod=MobileHistory.Period.valueOf(state.getString("analyticsPeriod","WEEK"));}catch(RuntimeException ignored){}
            try{analyticsAnchor=LocalDate.parse(state.getString("analyticsAnchor"));}catch(RuntimeException ignored){}
            try{analyticsDay=LocalDate.parse(state.getString("analyticsDay"));}catch(RuntimeException ignored){}
            try{analyticsMonth=java.time.YearMonth.parse(state.getString("analyticsMonth"));}catch(RuntimeException ignored){}
        }
        if(state!=null){
            try{historyRange=MobileHistoryBrowser.Range.valueOf(state.getString("historyRange","LAST_7"));}catch(RuntimeException ignored){}
            try{historyAnchor=LocalDate.parse(state.getString("historyAnchor"));}catch(RuntimeException ignored){}
            try{historyFrom=LocalDate.parse(state.getString("historyFrom"));}catch(RuntimeException ignored){}
            try{historyTo=LocalDate.parse(state.getString("historyTo"));}catch(RuntimeException ignored){}
            historyQuery=state.getString("historyQuery","");historyGoal=state.getString("historyGoal");historyCategory=state.getString("historyCategory");
            historyPage=state.getInt("historyPage",0);historyPageSize=MobileHistoryBrowser.validSize(state.getInt("historyPageSize",10));
        }
        preparedGoal=prefs.getString("focus.prepared.goal","");preparedTask=prefs.getString("focus.prepared.task","");
        if(state!=null){focusOverride=state.getInt("focusOverride",0);restOverride=state.getInt("restOverride",0);}
        if(state!=null){settingsSection=MobileSettingsIndex.Section.parse(state.getString("settingsSection"));settingsQuery=state.getString("settingsQuery","");addingDevice=state.getBoolean("addingDevice");syncDetailsExpanded=state.getBoolean("syncDetailsExpanded");showConflicts=state.getBoolean("showConflicts");conflictOffset=state.getInt("conflictOffset");}
        setContentView(resourceId("layout","ff_activity_main"));
        root=findViewById(resourceId("id","ff_root"));content=findViewById(resourceId("id","ff_content"));
        nav=findViewById(resourceId("id","ff_nav"));navLine=findViewById(resourceId("id","ff_nav_line"));scroll=findViewById(resourceId("id","ff_scroll"));
        if(Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(false);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(i.left,i.top,i.right,i.bottom);
            }else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.requestApplyInsets();render();readPairing();
        if(state!=null){int y=state.getInt("scroll",0);scroll.post(()->scroll.scrollTo(0,y));}
        chooseLanguageOnFirstLaunch();
    }
    private void chooseLanguageOnFirstLaunch() {
        String saved = prefs.getString("ui.language", "");
        if ("pt".equals(saved) || "en".equals(saved)) return;
        String[] languages = {"Português (Brasil)", "English (US)"};
        int[] selected = {0};
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Escolha seu idioma / Choose your language")
                .setSingleChoiceItems(languages, 0, (d, which) -> selected[0] = which)
                .setPositiveButton("Continuar / Continue", null)
                .setCancelable(false).create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!prefs.edit().putString("ui.language", selected[0] == 1 ? "en" : "pt").commit()) {
                Toast.makeText(this, "Erro ao salvar / Could not save language", Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            render();
            if(releaseVisible)resumeReleaseChecks();
        });
    }

    @Override protected void onNewIntent(android.content.Intent intent){super.onNewIntent(intent);if(MobileTimerAlerts.OPEN_FOCUS.equals(intent.getAction())){intent.setAction(null);setIntent(intent);if(page==MobilePage.FOCUS)refreshKeepScroll();else go(MobilePage.FOCUS);}}
    @Override protected void onResume(){super.onResume();if(SNAPSHOT_BUSY.get())showSnapshotProgress();else closeSnapshotProgress();if(root!=null){readPairing();refreshKeepScroll();if(PAIR_BUSY.get()){timerHandler.removeCallbacks(pairingPoll);timerHandler.postDelayed(pairingPoll,500);}}timerHandler.removeCallbacks(timerTick);timerHandler.post(timerTick);syncVisible=true;if(prefs.getBoolean("auto_sync",false)){startNearby();if(page==MobilePage.SYNC)refreshKeepScroll();}FocusForeground.visible=true;updateOutsideTimer();timerHandler.removeCallbacks(syncTick);timerHandler.post(syncTick);resumeReleaseChecks();}
    @Override protected void onPause(){pauseReleaseChecks();if(activeFocus==null&&freeFocus==null)MobileSyncJob.disconnect();stopNearby();syncVisible=false;if(directOfferDialog!=null)directOfferDialog.dismiss();if(directCodeDialog!=null)directCodeDialog.cancel();FocusForeground.visible=false;timerHandler.removeCallbacks(syncTick);timerHandler.removeCallbacks(pairingPoll);timerHandler.removeCallbacks(timerTick);super.onPause();}
    @Override protected void onDestroy(){pauseReleaseChecks();if(downloadDialog!=null){downloadDialog.dismiss();downloadDialog=null;}clearPendingUpdate();stopNearby();syncVisible=false;timerHandler.removeCallbacks(syncTick);timerHandler.removeCallbacks(pairingPoll);timerHandler.removeCallbacks(timerTick);if(database!=null)database.close();closeSnapshotProgress();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){out.putString("page",page.name());out.putInt("scroll",scroll.getScrollY());out.putString("planningUnified","1");out.putStringArrayList("compactSections",new ArrayList<>(compactSections.snapshot()));out.putInt("compactGoalLimit",planningGoalLimit);out.putBoolean("showGoals",showGoals);out.putBoolean("showArchived",showArchived);out.putString("taskQuery",taskQuery);out.putString("taskCategory",taskCategory);out.putString("taskPriority",taskPriority);out.putInt("taskStatus",taskStatus);out.putString("calendarMonth",calendarMonth.toString());if(selectedDate!=null)out.putString("selectedDate",selectedDate.toString());out.putString("goalQuery",goalQuery);out.putString("goalCategory",goalCategory);out.putString("goalDetailId",goalDetailId);out.putInt("goalDetailTab",goalDetailTab);out.putInt("goalListScroll",goalListScroll);out.putInt("goalListLimit",goalListLimit);out.putInt("goalDetailTaskLimit",goalDetailTaskLimit);out.putInt("goalDetailSessionLimit",goalDetailSessionLimit);if(goalDetailReference!=null)out.putString("goalDetailReference",goalDetailReference.toString());out.putBoolean("progressSessions",progressSessions);out.putInt("summaryDays",summaryDays);out.putString("analyticsPeriod",analyticsPeriod.name());if(analyticsAnchor!=null)out.putString("analyticsAnchor",analyticsAnchor.toString());if(analyticsDay!=null)out.putString("analyticsDay",analyticsDay.toString());if(analyticsMonth!=null)out.putString("analyticsMonth",analyticsMonth.toString());out.putString("historyRange",historyRange.name());if(historyAnchor!=null)out.putString("historyAnchor",historyAnchor.toString());if(historyFrom!=null)out.putString("historyFrom",historyFrom.toString());if(historyTo!=null)out.putString("historyTo",historyTo.toString());out.putString("historyQuery",historyQuery);out.putString("historyGoal",historyGoal);out.putString("historyCategory",historyCategory);out.putInt("historyPage",historyPage);out.putInt("historyPageSize",historyPageSize);out.putInt("focusOverride",focusOverride);out.putInt("restOverride",restOverride);if(settingsSection!=null)out.putString("settingsSection",settingsSection.name());out.putString("settingsQuery",settingsQuery);out.putBoolean("addingDevice",addingDevice);out.putBoolean("syncDetailsExpanded",syncDetailsExpanded);out.putBoolean("showConflicts",showConflicts);out.putInt("conflictOffset",conflictOffset);super.onSaveInstanceState(out);}
    @Override public void onBackPressed(){if(page==MobilePage.TASKS&&goalDetailId!=null){goalBack();return;}if(page==MobilePage.SYNC){if(addingDevice||showConflicts){addingDevice=false;showConflicts=false;refreshKeepScroll();return;}settingsMenu(false);return;}if(page==MobilePage.SETTINGS&&settingsSection!=null){settingsMenu(false);return;}if(page!=MobilePage.DASHBOARD)go(MobilePage.DASHBOARD);else super.onBackPressed();}
    private void go(MobilePage next){if(page==next)return;if(next!=MobilePage.TASKS)goalDetailId=null;content.animate().cancel();page=next;if(next==MobilePage.SYNC){addingDevice=false;showConflicts=false;}render();scroll.scrollTo(0,0);if(pixelMotion()&&android.animation.ValueAnimator.areAnimatorsEnabled()){content.setAlpha(0.78f);content.animate().alpha(1f).setDuration(160).start();}else content.setAlpha(1f);}
    private void changeAppearance(MobilePalette.Element next,boolean bright){element=next;light=bright;prefs.edit().putString("element",element.name()).putBoolean("light",light).apply();int y=scroll.getScrollY();render();scroll.post(()->scroll.scrollTo(0,y));}
    private void refreshKeepScroll(){int y=scroll.getScrollY();render();scroll.post(()->scroll.scrollTo(0,y));updateOutsideTimer();}
    private void loadData(){
        MobileFocus previousFocus=activeFocus;
        storageOk=false;records=null;stats=null;focusHead=null;activeFocus=null;freeFocus=null;
        try{deviceId=database.identity(deviceId);prefs.edit().putString("device_id",deviceId).apply();focusHead=database.focusHead();activeFocus=focusHead==null||focusHead.deleted()?null:MobileFocus.from(focusHead.fields);Instant now=MobileTime.now(this);if(!localMaintenance&&!SNAPSHOT_BUSY.get()&&activeFocus!=null&&activeFocus.running()&&activeFocus.remainingAt(now)==0&&database.mayFinishFocus(focusVersion())){database.focusEnd(focusHead.version,true,now);prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();MobileTimerAlerts.completed(this,activeFocus);focusHead=database.focusHead();activeFocus=null;}if(previousFocus!=null&&activeFocus==null&&focusHead!=null&&focusHead.deleted()&&database.focusFinished())prefs.edit().putBoolean("next_rest",!previousFocus.rest()).apply();freeFocus=localMaintenance||SNAPSHOT_BUSY.get()?database.freeFocus():database.freePauseForCountdown(Instant.now());if(freeFocus!=null)prefs.edit().putBoolean("focus.free.mode",true).apply();records=database.snapshot();stats=new MobileData.Dashboard(records,LocalDate.now(),ZoneId.systemDefault());journalCount=database.eventCount();storageOk=true;}catch(RuntimeException e){android.util.Log.e("FocusFlow","Falha ao carregar armazenamento",e);}
    }
    private void storageError(){infoCard(tr("Dados indisponíveis"),"Não foi possível abrir ou validar o banco local. Nenhum dado foi apagado. Tente novamente.",resourceId("drawable","ff_sync"),"Tentar novamente",this::refreshKeepScroll);}
    private void render(){
        loadData();
        palette=MobilePalette.of(element,light);ui=new MobileUi(this,palette);root.setBackgroundColor(palette.bg);nav.setBackgroundColor(palette.bg);navLine.setBackgroundColor(palette.border);
        int edge=dp(MobileDesign.modernScreen(page)?MobileDesign.PAGE_INSET:20);content.setPadding(edge,dp(12),edge,dp(20));
        if(Build.VERSION.SDK_INT>=30){WindowInsetsController ctl=getWindow().getInsetsController();if(ctl!=null){int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ctl.setSystemBarsAppearance(light?mask:0,mask);}}
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|(light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0));
        renderNav();focusDial=null;focusToggle=null;focusCancel=null;focusReset=null;dashboardLive=null;pairStatusText=null;syncStatusText=null;syncDataText=null;syncPendingText=null;syncLastText=null;content.removeAllViews();
        switch(page){case DASHBOARD: dashboard();break;case TASKS: tasks();break;case FOCUS: focus();break;case HISTORY: progress();break;case SETTINGS: settings();break;case SYNC: sync();break;}
    }
    private void renderNav(){
        nav.removeAllViews();
        for(int i=0;i<tabs.length;i++){
            final MobilePage target=tabs[i];boolean active=page.tabPage()==target;
            LinearLayout item=ui.navigationItem(tr(target.tab),icons[i],active,isEnglishUi(),()->{if(target==MobilePage.SETTINGS)settingsMenu(true);else go(target);});
            nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        }
    }
    private void progress(){
        if(!storageOk){storageError();return;}
        history();
    }
    private String learn(MobileLearning.Copy copy){return copy.get(isEnglishUi());}
    private void dashboard(){
        if(!storageOk){storageError();return;}
        if(activeFocus!=null||freeFocus!=null)dashboardActiveSession();
        // Notices remain actionable, but disappear from Home after dismissal.
        List<MobileData.Entity> overdue=MobilePlanning.tasks(records,"",3,"","",null,stats.today);
        int notices=MobileOverdueNotices.visible(overdue,overdueDismissed(overdue)).size();
        if(notices>0){
            LinearLayout notice=card();notice.setPadding(dp(10),dp(2),dp(10),dp(2));
            notice.addView(ui.detailRow(updateText("Avisos de atraso","Overdue notices"),Integer.toString(notices),resourceId("drawable","ff_tasks"),light?0xffad2828:0xffff8585,this::overdueNoticesDialog));addCard(notice);
        }
        MobileLearning.Guide daily=MobileLearning.daily(stats.today);
        LinearLayout hero=card();hero.setPadding(dp(18),dp(16),dp(18),dp(16));hero.setBackground(ripple(palette.selected,MobileDesign.SURFACE_RADIUS,0));
        LinearLayout tipTop=new LinearLayout(this);tipTop.setGravity(Gravity.CENTER_VERTICAL);tipTop.addView(icon(resourceId("drawable","ff_goal"),20,palette.accent));
        TextView tag=text(updateText("Dica do dia","Tip of the day"),13,palette.accent,true);tag.setPadding(dp(7),0,0,0);tipTop.addView(tag);hero.addView(tipTop);spacer(hero,10);
        hero.addView(text(learn(daily.tipTitle),24,palette.text,true));spacer(hero,8);hero.addView(text(learn(daily.tipBody),15,palette.text,false));spacer(hero,14);
        TextView tipLink=text(updateText("Veja como aplicar  ›","See how to apply  ›"),14,palette.accent,true);hero.addView(tipLink);
        hero.setFocusable(true);hero.setContentDescription(updateText("Dica do dia: ","Tip of the day: ")+learn(daily.tipTitle)+". "+learn(daily.tipBody));hero.setOnClickListener(v->learningGuide(daily));addCard(hero);
        section(updateText("Aprenda a se organizar","Learn to get organized"));
        LinearLayout core=card();core.setPadding(dp(10),dp(4),dp(10),dp(4));
        String[] featured={"day","goals","concentration"};
        for(int i=0;i<featured.length;i++){MobileLearning.Guide guide=MobileLearning.guide(featured[i]);if(i>0)analyticsDivider(core);core.addView(learningRow(learn(guide.title),learn(guide.subtitle),guide.icon,()->learningGuide(guide)));}
        addCard(core);
        section(updateText("Explore","Explore"));
        LinearLayout row=new LinearLayout(this);
        learningTile(row,updateText("Guia do FocusFlow","FocusFlow guide"),updateText("Conheça o aplicativo.","Get to know the app."),"ff_home",()->learningGuide(MobileLearning.guide("app")),false);
        learningTile(row,updateText("Métodos de produtividade","Productivity methods"),updateText("Experimente novas técnicas.","Try new techniques."),"ff_goal",this::learningMethods,true);
        content.addView(row);spacer(content,10);
        LinearLayout second=new LinearLayout(this);
        learningTile(second,updateText("Modelos prontos","Templates"),updateText("Comece com uma ideia.","Start with an idea."),"ff_tasks",this::learningTemplates,false);
        learningTile(second,updateText("Revisão semanal","Weekly review"),updateText("Prepare os próximos dias.","Prepare for the next days."),"ff_history",this::learningReview,true);
        content.addView(second);spacer(content,MobileDesign.GAP_LG);
        companion();
    }
    private View learningRow(String title,String subtitle,String drawable,Runnable click){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(76));row.setPadding(dp(4),dp(10),dp(4),dp(10));row.setBackground(ripple(Color.TRANSPARENT,10,0));
        LinearLayout glyph=column();glyph.setGravity(Gravity.CENTER);glyph.setBackground(shape(palette.selected,12,0));glyph.addView(icon(resourceId("drawable",drawable),24,palette.accent),new LinearLayout.LayoutParams(dp(24),dp(24)));row.addView(glyph,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout words=column();words.addView(text(title,16,palette.text,true));spacer(words,3);words.addView(text(subtitle,13,palette.muted,false));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.setMarginStart(dp(12));row.addView(words,wp);TextView arrow=text("›",22,palette.muted,false);arrow.setPadding(dp(6),0,dp(4),0);row.addView(arrow);
        row.setFocusable(true);row.setContentDescription(title+". "+subtitle);row.setOnClickListener(v->click.run());return row;
    }
    private void learningTile(LinearLayout row,String title,String subtitle,String drawable,Runnable click,boolean right){
        LinearLayout tile=card();tile.setPadding(dp(14),dp(14),dp(12),dp(14));tile.setMinimumHeight(dp(140));tile.setBackground(ripple(palette.panel,MobileDesign.SURFACE_RADIUS,palette.border));
        tile.addView(icon(resourceId("drawable",drawable),26,palette.accent),new LinearLayout.LayoutParams(dp(26),dp(26)));spacer(tile,10);tile.addView(text(title,16,palette.text,true));spacer(tile,4);tile.addView(text(subtitle,13,palette.muted,false));
        tile.setFocusable(true);tile.setContentDescription(title+". "+subtitle);tile.setOnClickListener(v->click.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(right)lp.setMarginStart(dp(10));row.addView(tile,lp);
    }
    private void learningGuide(MobileLearning.Guide guide){
        LinearLayout body=column();body.addView(text(learn(guide.intro),15,palette.text,false));spacer(body,16);
        body.addView(text(updateText("Como aplicar","How to apply"),16,palette.text,true));spacer(body,8);
        for(int i=0;i<guide.steps.size();i++){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);row.setPadding(0,dp(6),0,dp(6));
            TextView number=text(Integer.toString(i+1),13,palette.accent,true);number.setGravity(Gravity.CENTER);number.setBackground(shape(palette.selected,10,0));row.addView(number,new LinearLayout.LayoutParams(dp(30),dp(30)));
            TextView step=text(learn(guide.steps.get(i)),15,palette.text,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(10));row.addView(step,lp);body.addView(row);
        }
        spacer(body,12);LinearLayout example=column();example.setPadding(dp(14),dp(12),dp(14),dp(12));example.setBackground(shape(palette.selected,14,0));
        example.addView(text(updateText("Exemplo prático","Practical example"),13,palette.accent,true));spacer(example,6);example.addView(text(learn(guide.example),14,palette.text,false));body.addView(example);
        final android.app.Dialog[] dialog={null};
        spacer(body,14);body.addView(action(learningActionLabel(guide.action),true,()->{dialog[0].dismiss();learningAction(guide.action);}));
        if("app".equals(guide.id)){
            spacer(body,8);body.addView(action(updateText("Gerenciar avisos de atraso","Manage overdue notices"),false,()->{dialog[0].dismiss();overdueNoticesDialog();}));
        }
        dialog[0]=focusModal(learn(guide.title),body,tr("Fechar"),null,null,null);
    }
    private String learningActionLabel(MobileLearning.Action action){
        switch(action){
            case TASK:return updateText("Criar uma tarefa","Create a task");
            case GOAL:return updateText("Criar um objetivo","Create a goal");
            case FOCUS:return updateText("Abrir Foco","Open Focus");
            case PROGRESS:return updateText("Abrir Progresso","Open Progress");
            case REVIEW:return updateText("Iniciar revisão","Start review");
            default:return updateText("Abrir Planejar","Open Plan");
        }
    }
    private void learningAction(MobileLearning.Action action){
        switch(action){
            case TASK:dashboardPlanning(false,false);if(storageOk)quickTask();break;
            case GOAL:dashboardPlanning(true,false);if(storageOk)quickGoal();break;
            case FOCUS:go(MobilePage.FOCUS);break;
            case PROGRESS:go(MobilePage.HISTORY);break;
            case REVIEW:learningReview();break;
            default:dashboardPlanning(false,false);break;
        }
    }
    private void learningMethods(){
        LinearLayout body=column();final android.app.Dialog[] dialog={null};
        String[] ids={"pomodoro","matrix","blocks","start","consistency","review"};
        for(int i=0;i<ids.length;i++){MobileLearning.Guide guide=MobileLearning.guide(ids[i]);if(i>0)analyticsDivider(body);body.addView(learningRow(learn(guide.title),learn(guide.subtitle),guide.icon,()->{dialog[0].dismiss();learningGuide(guide);}));}
        dialog[0]=focusModal(updateText("Métodos de produtividade","Productivity methods"),body,tr("Fechar"),null,null,null);
    }
    private void learningTemplates(){
        LinearLayout body=column();final android.app.Dialog[] dialog={null};
        body.addView(learningRow(updateText("Modelos de tarefas","Task templates"),updateText("Escolha uma atividade pronta e personalize.","Choose a ready-made activity and customize it."),"ff_tasks",()->{dialog[0].dismiss();dashboardPlanning(false,false);if(storageOk)taskEditor(null,new MobileTaskDraft(null,null),true);}));
        analyticsDivider(body);
        body.addView(learningRow(updateText("Modelos de objetivos","Goal templates"),updateText("Comece com uma meta e adapte à sua rotina.","Start with a goal and adapt it to your routine."),"ff_goal",()->{dialog[0].dismiss();dashboardPlanning(true,false);if(storageOk)goalEditor(null,new MobileGoalDraft(null),true);}));
        dialog[0]=focusModal(updateText("Modelos prontos","Templates"),body,tr("Fechar"),null,null,null);
    }
    private static final String REVIEW_WEEK="learning.review.week",REVIEW_MASK="learning.review.mask";
    private void learningReview(){
        LocalDate today=stats.today;String week=MobileLearning.week(today);LocalDate monday=LocalDate.parse(week);
        int[] mask={MobileLearning.reviewMask(prefs.getString(REVIEW_WEEK,""),prefs.getInt(REVIEW_MASK,0),today)};
        LinearLayout body=column();body.addView(text(goalDate(monday)+" – "+goalDate(monday.plusDays(6)),13,palette.muted,false));spacer(body,8);
        TextView count=text("",16,palette.text,true);body.addView(count);spacer(body,6);
        LinearLayout bar=column();body.addView(bar);Runnable progress=()->{int completed=Integer.bitCount(mask[0]);count.setText(completed+" / "+MobileLearning.REVIEW_STEPS.size()+updateText(" etapas concluídas"," steps completed"));bar.removeAllViews();progressBar(bar,completed,MobileLearning.REVIEW_STEPS.size());};progress.run();spacer(body,12);
        for(int i=0;i<MobileLearning.REVIEW_STEPS.size();i++){
            final int index=i;android.widget.CheckBox box=new android.widget.CheckBox(this);box.setText(learn(MobileLearning.REVIEW_STEPS.get(i)));box.setTextColor(palette.text);box.setTextSize(15);box.setMinHeight(dp(48));box.setButtonTintList(ColorStateList.valueOf(palette.accent));box.setChecked((mask[0]&(1<<i))!=0);body.addView(box,new LinearLayout.LayoutParams(-1,-2));
            box.setOnCheckedChangeListener((v,checked)->{mask[0]=MobileLearning.setStep(mask[0],index,checked);prefs.edit().putString(REVIEW_WEEK,week).putInt(REVIEW_MASK,mask[0]).apply();progress.run();});
        }
        spacer(body,10);body.addView(text(updateText("A revisão é pessoal e se renova a cada segunda-feira. Marcar etapas não conclui tarefas.","Your review is personal and renews every Monday. Checking steps does not complete tasks."),12,palette.muted,false));spacer(body,12);
        final android.app.Dialog[] dialog={null};
        body.addView(action(updateText("Consultar Progresso","Review Progress"),false,()->{dialog[0].dismiss();go(MobilePage.HISTORY);}));
        spacer(body,6);body.addView(action(updateText("Revisar Planejar","Review Plan"),false,()->{dialog[0].dismiss();dashboardPlanning(false,false);}));
        dialog[0]=focusModal(updateText("Revisão semanal","Weekly review"),body,tr("Fechar"),null,null,null);
    }
    /** Show the running session only when one exists; never add an idle focus banner. */
    private void dashboardActiveSession(){
        boolean free=activeFocus==null;boolean paused=free?!freeFocus.running:!activeFocus.running();
        String kind=free?updateText("Livre","Free"):activeFocus.rest()?updateText("Descanso","Break"):updateText("Foco","Focus");
        LinearLayout hero=card();hero.setBackground(ripple(palette.selected,MobileDesign.SURFACE_RADIUS,0));hero.setFocusable(true);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words=column();words.addView(text(kind+(paused?updateText(" pausado"," paused"):updateText(" em andamento"," in progress")),15,palette.text,true));
        String linked=free?(freeFocus.taskName.isEmpty()?freeFocus.goalName:freeFocus.taskName):(activeFocus.taskName.isEmpty()?activeFocus.goalName:activeFocus.taskName);
        if(!linked.isEmpty()){spacer(words,4);TextView context=text(linked,12,palette.muted,false);context.setMaxLines(1);context.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(context);}
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1.35f));
        dashboardLive=metricValue("",24);dashboardLive.setTextColor(palette.accent);dashboardLive.setGravity(Gravity.END);
        LinearLayout.LayoutParams value=new LinearLayout.LayoutParams(0,-2,1);value.setMarginStart(dp(8));row.addView(dashboardLive,value);
        TextView arrow=text("›",24,palette.accent,false);arrow.setGravity(Gravity.END);row.addView(arrow,new LinearLayout.LayoutParams(dp(18),-2));
        hero.addView(row);hero.setOnClickListener(v->go(MobilePage.FOCUS));updateDashboardFocus();addCard(hero);
    }
    private void dashboardPlanning(boolean goals,boolean create){
        showGoals=goals;showArchived=false;goalDetailId=null;selectedDate=null;taskQuery="";taskCategory="";taskPriority="";taskStatus=goals?0:1;goalQuery="";goalCategory="";
        resetPlanningLayout();go(MobilePage.TASKS);if(create&&storageOk)createDialog(goals);
    }
    private void dashboardHistory(LocalDate day){
        LocalDate today=stats.today;
        showDashboardSessions(day==null?today.minusDays(6):day,day==null?today.plusDays(1):day.plusDays(1),null);
    }

    /** Inspect a period in-place: no page navigation, no mutation of History filters. */
    private void showDashboardSessions(LocalDate from,LocalDate until,String goal){
        showSessionWindow(from,until,goal,null,"");
    }
    private void showSessionWindow(LocalDate from,LocalDate until,String goal,String category,String query){
        if(!storageOk||isFinishing()||isDestroyed())return;
        LocalDate today=stats.today,limit=today.plusDays(1);if(until.isAfter(limit))until=limit;
        if(!from.isBefore(until))return;
        ZoneId zone=ZoneId.systemDefault();
        MobileHistoryBrowser view=new MobileHistoryBrowser(records,MobileHistoryBrowser.Range.CUSTOM,null,from,until.minusDays(1),today,zone,query,goal,category,categoryCatalog()::resolve,this::categoryLabel,0,20);
        LinearLayout title=column();title.setPadding(dp(20),dp(20),dp(20),dp(8));title.setBackgroundColor(palette.panel);
        title.addView(text(updateText("Sessões concluídas","Completed sessions"),20,palette.text,true));spacer(title,4);
        title.addView(text(analyticsDates(from,until),14,palette.muted,false));
        if(goal!=null){spacer(title,4);title.addView(text(goal.isEmpty()?updateText("Sem objetivo","No goal"):historyGoalLabel(view.all,goal),13,palette.accent,true));}
        LinearLayout form=dialogFields();
        LinearLayout totals=card();totals.setBackground(shape(palette.bg,12,palette.border));totals.setPadding(dp(12),dp(12),dp(12),dp(12));
        totals.addView(text(summaryDuration(view.total.totalMillis),24,palette.accent,true));
        totals.addView(text(view.total.count+updateText(view.total.count==1?" sessão · ":" sessões · ",view.total.count==1?" session · ":" sessions · ")+view.total.dates.size()+updateText(view.total.dates.size()==1?" dia ativo":" dias ativos",view.total.dates.size()==1?" active day":" active days"),13,palette.muted,false));
        form.addView(totals);spacer(form,12);
        ScrollView body=dialogScroll(form);
        if(view.entries.isEmpty())form.addView(text(updateText("Nenhuma sessão concluída neste período.","No completed sessions in this period."),15,palette.muted,false));
        else {
            LinearLayout list=column();form.addView(list,new LinearLayout.LayoutParams(-1,-2));
            int[] selectedPage={0};
            LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);
            TextView prev=action("‹",false,()->{}),next=action("›",false,()->{}),position=text("",13,palette.muted,true);position.setGravity(Gravity.CENTER);
            prev.setContentDescription(updateText("Página anterior","Previous page"));next.setContentDescription(updateText("Próxima página","Next page"));
            nav.addView(prev,new LinearLayout.LayoutParams(dp(48),-2));nav.addView(position,new LinearLayout.LayoutParams(0,-2,1));nav.addView(next,new LinearLayout.LayoutParams(dp(48),-2));
            if(view.pages>1){spacer(form,8);form.addView(nav);}
            Runnable load=()->{
                list.removeAllViews();
                for(MobileHistoryBrowser.DayGroup group:view.pageDays(selectedPage[0])){
                    boolean singleDay=view.window.from.equals(view.window.until.minusDays(1));
                    LinearLayout item=historyTimelineDay(group,today,zone,!singleDay,true);
                    list.addView(item,new LinearLayout.LayoutParams(-1,-2));spacer(list,8);
                }
                position.setText((selectedPage[0]+1)+" / "+view.pages);
                prev.setEnabled(selectedPage[0]>0);prev.setAlpha(prev.isEnabled()?1f:.45f);
                next.setEnabled(selectedPage[0]+1<view.pages);next.setAlpha(next.isEnabled()?1f:.45f);
            };
            prev.setOnClickListener(v->{if(selectedPage[0]>0){selectedPage[0]--;load.run();body.post(()->body.scrollTo(0,0));}});
            next.setOnClickListener(v->{if(selectedPage[0]+1<view.pages){selectedPage[0]++;load.run();body.post(()->body.scrollTo(0,0));}});load.run();
        }
        AlertDialog dialog=new AlertDialog.Builder(this).setCustomTitle(title).setView(body).setPositiveButton(tr("Fechar"),null).create();
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(palette.panel,20,palette.border));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(palette.accent);
    }
    private void dashboardSection(LinearLayout c,String title,String button,Runnable click){
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text(title,18,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        if(click!=null){TextView more=action(button,false,click);more.setTextSize(12);top.addView(more);}
        c.addView(top);spacer(c,10);
    }
    /** Optional read-only task details; stay on Home rather than switching to Planning. */
    private void dashboardTaskItems(String heading,List<MobileData.Entity> items,boolean overdue){
        if(isFinishing()||isDestroyed())return;
        LinearLayout form=dialogFields();
        if(items.isEmpty()){
            form.addView(text(overdue?updateText("Nenhuma tarefa atrasada.","No overdue tasks."):updateText("Nenhuma tarefa pendente para hoje.","No pending tasks due today."),14,palette.muted,false));
        }
        for(int i=0;i<items.size();i++){
            MobileData.Entity item=items.get(i);
            if(i>0)analyticsDivider(form);
            LinearLayout row=column();row.setPadding(0,dp(12),0,dp(12));
            row.addView(text(item.field("title"),16,palette.text,true));
            String category=categoryLabel(item.field("category"));
            String detail=overdue?goalDate(LocalDate.parse(item.field("due"))):category;
            if(overdue&&!category.isEmpty())detail+=" · "+category;
            if(!detail.isEmpty()){spacer(row,4);row.addView(text(detail,13,palette.muted,false));}
            form.addView(row);
        }
        analyticsDialog(heading+" · "+items.size(),form);
    }
    private static final String OVERDUE_DISMISSED="home.overdue.dismissed";
    private java.util.Set<String> overdueDismissed(List<MobileData.Entity> overdue){
        java.util.Set<String> saved=prefs.getStringSet(OVERDUE_DISMISSED,java.util.Collections.emptySet());
        java.util.Set<String> valid=MobileOverdueNotices.retain(saved,overdue);
        if(!valid.equals(saved))prefs.edit().putStringSet(OVERDUE_DISMISSED,valid).apply();
        return valid;
    }
    private void overdueNoticesDialog(){
        if(isFinishing()||isDestroyed())return;
        LinearLayout form=dialogFields();
        final Runnable[] rebuild={null};
        rebuild[0]=()->{
            form.removeAllViews();
            if(!storageOk){form.addView(text(updateText("Dados indisponíveis.","Data unavailable."),14,palette.muted,false));return;}
            List<MobileData.Entity> overdue=MobilePlanning.tasks(records,"",3,"","",null,stats.today);
            java.util.Set<String> dismissed=overdueDismissed(overdue);
            List<MobileData.Entity> visible=MobileOverdueNotices.visible(overdue,dismissed);
            if(visible.isEmpty())form.addView(text(updateText("Nenhum aviso de atraso.","No overdue notices."),15,palette.muted,false));
            else{
                form.addView(text(visible.size()+updateText(visible.size()==1?" aviso":" avisos",visible.size()==1?" notice":" notices"),14,palette.muted,true));spacer(form,8);
                form.addView(action(updateText("Limpar avisos","Clear notices"),false,()->{
                    prefs.edit().putStringSet(OVERDUE_DISMISSED,MobileOverdueNotices.dismiss(overdueDismissed(overdue),visible)).apply();
                    refreshKeepScroll();rebuild[0].run();
                }));
                spacer(form,8);
                for(MobileData.Entity item:visible){
                    LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(56));row.setPadding(0,dp(8),0,dp(8));
                    LinearLayout words=column();words.addView(text(item.field("title"),15,palette.text,true));spacer(words,4);
                    words.addView(text(goalDate(LocalDate.parse(item.field("due")))+" · "+categoryLabel(item.field("category")),12,palette.muted,false));
                    row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
                    TextView dismiss=action("×",false,()->{
                        prefs.edit().putStringSet(OVERDUE_DISMISSED,MobileOverdueNotices.dismiss(overdueDismissed(overdue),java.util.Collections.singletonList(item))).apply();
                        refreshKeepScroll();rebuild[0].run();
                    });
                    dismiss.setTextSize(22);dismiss.setContentDescription(updateText("Dispensar aviso de ","Dismiss notice for ")+item.field("title"));dismiss.setPadding(0,0,0,0);
                    row.addView(dismiss,new LinearLayout.LayoutParams(dp(48),dp(48)));form.addView(row);analyticsDivider(form);
                }
            }
            spacer(form,12);form.addView(text(updateText("Dispensar avisos não conclui nem exclui tarefas. Elas continuam atrasadas em Planejar.","Dismissing notices does not complete or delete tasks. They remain overdue in Planning."),12,palette.muted,false));
            if(!dismissed.isEmpty()){
                spacer(form,8);form.addView(action(updateText("Restaurar avisos dispensados","Restore dismissed notices"),false,()->{
                    prefs.edit().remove(OVERDUE_DISMISSED).apply();refreshKeepScroll();rebuild[0].run();
                }));
            }
        };
        rebuild[0].run();analyticsDialog(updateText("Avisos de atraso","Overdue notices"),form);
    }
    private String analyticsLabel(MobileHistory.Period period){
        switch(period){case DAY:return updateText("Dia","Day");case WEEK:return updateText("Semana","Week");case MONTH:return updateText("Mês","Month");case YEAR:return updateText("Ano","Year");case LAST_7:return updateText("7 dias","7 days");default:return updateText("30 dias","30 days");}
    }
    private String analyticsDates(LocalDate from,LocalDate until){return goalDate(from)+(until.equals(from.plusDays(1))?"":" – "+goalDate(until.minusDays(1)));}
    /** The summary and every drill-down share the exact elapsed range, not the nominal period. */
    private void analyticsRangeSessions(MobileAnalytics a,String goal){
        showDashboardSessions(a.range.from,a.range.until,goal);
    }
    private String summaryDuration(long millis){
        long seconds=Math.max(0,millis)/1000;
        if(seconds<60)return seconds+" s";
        if(seconds<3600)return (seconds/60)+" min"+(seconds%60==0?"":" "+(seconds%60)+" s");
        return (seconds/3600)+"h "+String.format(Locale.ROOT,"%02d",(seconds/60)%60)+"m";
    }
    /** New overview: invested time, actual rhythm and where the time went. */
    private void analyticsDashboard(){
        if(!storageOk){storageError();return;}
        MobileProgressSummary summary=new MobileProgressSummary(records,summaryDays,stats.today,ZoneId.systemDefault());
        int selected=summaryDays==365?2:summaryDays==30?1:0;
        content.addView(ui.segments(new String[]{updateText("7 dias","7 days"),updateText("30 dias","30 days"),updateText("365 dias","365 days")},selected,isEnglishUi(),index->{
            summaryDays=MobileProgressSummary.DAYS[index];refreshKeepScroll();
        }));spacer(content,12);
        LinearLayout hero=card();
        hero.addView(text(analyticsDates(summary.from,summary.until),12,palette.muted,false));
        spacer(hero,8);hero.addView(text(updateText("Tempo investido","Time invested"),15,palette.muted,true));
        spacer(hero,4);
        TextView amount=metricValue(summaryDuration(summary.total.totalMillis),40);amount.setTextColor(palette.accent);hero.addView(amount,new LinearLayout.LayoutParams(-1,-2));
        spacer(hero,14);LinearLayout pair=new LinearLayout(this);
        summaryMetric(pair,summary.total.dates.size()+" / "+summary.days,updateText("Dias ativos","Active days"));
        summaryMetric(pair,summaryDuration(summary.averageActiveMillis),updateText("Média por dia ativo","Avg. per active day"));hero.addView(pair);
        if(summary.total.count>0){
            spacer(hero,16);
            LinearLayout split=new LinearLayout(this);
            split.setBackground(shape(palette.bg,6,0));
            double f=summary.total.freeMillis/(double)Math.max(1,summary.total.totalMillis);
            if(f<1){View a=new View(this);a.setBackground(shape(palette.accent,5,0));split.addView(a,new LinearLayout.LayoutParams(0,dp(9),(float)(1-f)));}
            if(f>0){View a=new View(this);a.setBackground(shape(heatColor(2),5,0));split.addView(a,new LinearLayout.LayoutParams(0,dp(9),(float)f));}
            hero.addView(split,new LinearLayout.LayoutParams(-1,dp(9)));spacer(hero,10);
            summaryModeRow(hero,"Pomodoros",summary.total.pomodoros,summary.pomodoroMillis(),palette.accent);
            spacer(hero,7);summaryModeRow(hero,updateText("Sessões livres","Free sessions"),summary.total.freeCount,summary.total.freeMillis,heatColor(2));
        }else{
            spacer(hero,12);hero.addView(text(updateText("Nenhuma sessão concluída neste período.","No completed sessions in this period."),13,palette.muted,false));
        }
        addCard(hero);
        summaryRhythm(summary);
        summaryGoals(summary);
    }
    private void summaryMetric(LinearLayout row,String value,String label){
        LinearLayout box=column();box.setPadding(dp(12),dp(12),dp(10),dp(12));box.setBackground(shape(palette.bar,MobileDesign.CONTROL_RADIUS,0));
        TextView number=metricValue(value,22);box.addView(number,new LinearLayout.LayoutParams(-1,-2));spacer(box,4);box.addView(text(label,12,palette.muted,false));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.setMarginStart(dp(8));row.addView(box,lp);
    }
    private void summaryModeRow(LinearLayout parent,String title,long count,long millis,int color){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        View dot=new View(this);dot.setBackground(shape(color,5,0));row.addView(dot,new LinearLayout.LayoutParams(dp(10),dp(10)));
        TextView label=text(title+" · "+count,13,palette.muted,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(8));row.addView(label,lp);
        row.addView(text(summaryDuration(millis),14,palette.text,true));parent.addView(row);
    }
    private void summaryRhythm(MobileProgressSummary summary){
        LinearLayout c=card();LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);
        title.addView(text(updateText("Consistência","Consistency"),18,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        c.addView(title);spacer(c,8);
        LinearLayout rhythm=new LinearLayout(this);rhythm.setGravity(Gravity.CENTER_VERTICAL);
        rhythm.addView(text(updateText("Sequência atual","Current streak"),13,palette.muted,false),new LinearLayout.LayoutParams(0,-2,1));
        rhythm.addView(text(summary.streak+updateText(summary.streak==1?" dia":" dias",summary.streak==1?" day":" days"),16,palette.accent,true));
        c.addView(rhythm);spacer(c,12);
        List<LocalDate> cells=summary.calendarCells();
        if(summary.days==365){
            // One column per week, like the desktop; keep the most recent weeks visible initially.
            android.widget.HorizontalScrollView horizontal=new android.widget.HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(true);
            LinearLayout grid=column();int size=dp(22),gap=dp(3);
            LinearLayout months=new LinearLayout(this);
            for(int i=0;i<cells.size();i+=7){
                LocalDate date=null;for(int j=i;j<i+7;j++){LocalDate d=cells.get(j);if(d!=null&&(date==null||d.getDayOfMonth()==1))date=d;}
                String label=date!=null&&(i==0||date.getDayOfMonth()==1)?date.format(DateTimeFormatter.ofPattern("MMM",uiLocale())):"";
                TextView m=text(label,9,palette.muted,false);m.setSingleLine(true);months.addView(m,new LinearLayout.LayoutParams(size+gap,dp(18)));
            }grid.addView(months);
            for(int weekday=0;weekday<7;weekday++){
                LinearLayout row=new LinearLayout(this);
                for(int i=weekday;i<cells.size();i+=7){
                    View cell=summaryDayCell(cells.get(i),summary,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(size,size);lp.setMargins(0,0,gap,gap);row.addView(cell,lp);
                }grid.addView(row);
            }
            horizontal.addView(grid,new android.widget.FrameLayout.LayoutParams(-2,-2));c.addView(horizontal);
            horizontal.post(()->horizontal.scrollTo(Math.max(0,grid.getWidth()-horizontal.getWidth()),0));
        }else{
            String[] weekdays=isEnglishUi()?new String[]{"M","T","W","T","F","S","S"}:new String[]{"S","T","Q","Q","S","S","D"};
            LinearLayout names=new LinearLayout(this);
            for(String name:weekdays){TextView t=text(name,11,palette.muted,false);t.setGravity(Gravity.CENTER);names.addView(t,new LinearLayout.LayoutParams(0,-2,1));}c.addView(names);spacer(c,5);
            for(int i=0;i<cells.size();i+=7){
                LinearLayout row=new LinearLayout(this);
                for(int j=i;j<i+7;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(34),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(summaryDayCell(cells.get(j),summary,true),lp);}c.addView(row);
            }
        }
        spacer(c,8);
        LinearLayout legend=new LinearLayout(this);legend.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);legend.addView(text(updateText("Menos","Less"),11,palette.muted,false));
        for(int i=0;i<=4;i++){View cell=new View(this);cell.setBackground(shape(heatColor(i),3,0));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(13),dp(13));lp.setMarginStart(dp(4));legend.addView(cell,lp);}
        TextView more=text(updateText("Mais","More"),11,palette.muted,false);more.setPadding(dp(5),0,0,0);legend.addView(more);c.addView(legend);addCard(c);
    }
    private View summaryDayCell(LocalDate day,MobileProgressSummary summary,boolean showNumber){
        if(day==null)return new View(this);
        long millis=summary.millis(day);int level=MobileProgressSummary.heat(millis),color=heatColor(level);
        TextView cell=text(showNumber?Integer.toString(day.getDayOfMonth()):"",12,summaryHeatText(color),day.equals(summary.today));
        cell.setGravity(Gravity.CENTER);cell.setBackground(ripple(color,7,day.equals(summary.today)?palette.accent:0));
        cell.setContentDescription(goalDate(day)+" · "+summaryDuration(millis)+updateText(" · Ver sessões"," · View sessions"));cell.setFocusable(true);
        cell.setOnClickListener(v->showDashboardSessions(day,day.plusDays(1),null));return cell;
    }
    private int summaryHeatText(int bg){
        // Choose contrasting dark or light lettering independently of the current theme.
        double y=.2126*summaryLinear(Color.red(bg))+.7152*summaryLinear(Color.green(bg))+.0722*summaryLinear(Color.blue(bg));
        return y>.179?Color.BLACK:Color.WHITE;
    }
    private double summaryLinear(int channel){double c=channel/255d;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);}
    private void summaryGoals(MobileProgressSummary summary){
        if(summary.goals.isEmpty())return;
        LinearLayout c=card();c.addView(text(updateText("Onde foi seu tempo","Where your time went"),18,palette.text,true));spacer(c,10);
        int visible=Math.min(4,summary.goals.size());
        for(int i=0;i<visible;i++){if(i>0)spacer(c,12);summaryGoalRow(c,summary,summary.goals.get(i));}
        if(summary.goals.size()>visible){
            spacer(c,12);c.addView(ui.button(updateText("Ver todos os objetivos","View all goals"),false,()->{
                LinearLayout body=column();
                for(int i=0;i<summary.goals.size();i++){if(i>0)spacer(body,12);summaryGoalRow(body,summary,summary.goals.get(i));}
                focusModal(updateText("Onde foi seu tempo","Where your time went"),body,tr("Fechar"),null,null,null);
            }));
        }addCard(c);
    }
    private void summaryGoalRow(LinearLayout parent,MobileProgressSummary summary,MobileProgressSummary.GoalTime goal){
        LinearLayout row=column();row.setPadding(0,dp(4),0,dp(4));row.setFocusable(true);row.setBackground(ripple(Color.TRANSPARENT,8,0));
        LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);
        String name=goal.id.isEmpty()?updateText("Sem objetivo","No goal"):goal.name.isEmpty()?updateText("Objetivo","Goal"):goal.name;
        title.addView(text(name,14,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));title.addView(text(summaryDuration(goal.millis),13,palette.muted,true));row.addView(title);
        spacer(row,6);progressBar(row,goal.millis,summary.total.totalMillis);
        row.setContentDescription(name+" · "+summaryDuration(goal.millis));row.setOnClickListener(v->showDashboardSessions(summary.from,summary.until,goal.id));parent.addView(row);
    }
    /** A single date navigator/select control. Historical ranges always have a way back to today. */
    private void analyticsRangeControl(MobileAnalytics a,LocalDate today){
        LinearLayout selector=new LinearLayout(this);selector.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev=analyticsArrow("‹",()->{analyticsAnchor=analyticsPeriod.move(a.range.anchor,-1);refreshKeepScroll();});
        prev.setContentDescription(updateText("Período anterior","Previous period"));selector.addView(prev,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout center=column();center.setGravity(Gravity.CENTER);
        center.setMinimumHeight(dp(48));center.setPadding(dp(4),dp(6),dp(4),dp(6));
        center.setBackground(ripple(palette.panel,MobileDesign.CONTROL_RADIUS,0));
        TextView label=text(analyticsLabel(analyticsPeriod)+"  ▾",15,palette.accent,true);label.setGravity(Gravity.CENTER);center.addView(label);
        TextView range=text(analyticsDates(a.range.from,a.range.until),12,palette.muted,false);range.setGravity(Gravity.CENTER);center.addView(range);
        center.setContentDescription(updateText("Alterar período: ","Change period: ")+analyticsLabel(analyticsPeriod)+", "+analyticsDates(a.range.from,a.range.until));
        center.setFocusable(true);center.setOnClickListener(v->analyticsPeriodPicker());
        LinearLayout.LayoutParams middle=new LinearLayout.LayoutParams(0,-2,1);middle.setMargins(dp(4),0,dp(4),0);selector.addView(center,middle);
        TextView next=analyticsArrow("›",()->{LocalDate n=analyticsPeriod.move(a.range.anchor,1);analyticsAnchor=n.isAfter(today)?null:n;refreshKeepScroll();});
        next.setContentDescription(updateText("Próximo período","Next period"));next.setEnabled(a.range.canNext(today));next.setAlpha(next.isEnabled()?1f:.35f);
        selector.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));content.addView(selector);
        if(a.range.canNext(today)){
            spacer(content,4);
            TextView current=action(updateText("Voltar ao período atual","Return to current period"),false,()->{analyticsAnchor=null;refreshKeepScroll();});
            current.setTextColor(palette.accent);content.addView(current);
        }
        spacer(content,MobileDesign.GAP_MD);
    }
    private TextView analyticsArrow(String glyph,Runnable click){
        TextView v=action(glyph,false,click);v.setBackground(ripple(palette.bg,10,0));v.setTextSize(24);v.setMinHeight(0);v.setMinimumHeight(0);v.setPadding(0,0,0,0);return v;
    }
    private void analyticsDivider(LinearLayout parent){
        View line=new View(this);line.setBackgroundColor(palette.border);parent.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private void analyticsSmallMetric(LinearLayout row,String label,long value){
        LinearLayout box=column();box.addView(metricValue(Long.toString(value),25),new LinearLayout.LayoutParams(-1,-2));spacer(box,3);box.addView(text(label,13,palette.muted,false));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.setMarginStart(dp(16));row.addView(box,lp);
    }
    private void analyticsLink(LinearLayout parent,String label,String value,Runnable click){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(48));row.setPadding(0,dp(8),0,dp(8));row.setBackground(ripple(palette.panel,8,0));
        row.addView(text(label,14,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        if(!value.isEmpty()){TextView amount=text(value,14,palette.muted,true);amount.setGravity(Gravity.END);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMarginStart(dp(8));row.addView(amount,lp);}
        TextView arrow=text("›",22,palette.muted,false);arrow.setGravity(Gravity.END);row.addView(arrow,new LinearLayout.LayoutParams(dp(22),-2));
        row.setContentDescription(label+(value.isEmpty()?"":": "+value));row.setFocusable(true);row.setOnClickListener(v->click.run());parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private AlertDialog analyticsDialog(String heading,LinearLayout form){
        LinearLayout title=column();title.setPadding(dp(20),dp(20),dp(20),dp(8));title.setBackgroundColor(palette.panel);title.addView(text(heading,20,palette.text,true));
        AlertDialog dialog=new AlertDialog.Builder(this).setCustomTitle(title).setView(dialogScroll(form)).setPositiveButton(tr("Fechar"),null).create();
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(palette.panel,20,palette.border));dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(palette.accent);return dialog;
    }
    private void analyticsPeriodPicker(){
        LinearLayout form=dialogFields();
        final AlertDialog[] opened={null};
        for(MobileHistory.Period p:MobileHistory.Period.values()){
            TextView option=action((p==analyticsPeriod?"✓  ":"")+analyticsLabel(p),false,()->{analyticsPeriod=p;analyticsAnchor=null;opened[0].dismiss();refreshKeepScroll();});
            option.setTextColor(p==analyticsPeriod?palette.accent:palette.text);option.setBackground(ripple(p==analyticsPeriod?palette.selected:palette.panel,8,0));option.setGravity(Gravity.CENTER_VERTICAL);form.addView(option);spacer(form,4);
        }
        opened[0]=analyticsDialog(updateText("Período de análise","Analysis period"),form);
    }
    private void analyticsComparison(MobileAnalytics a){
        LinearLayout form=dialogFields();
        form.addView(text(updateText("Atual: ","Current: ")+analyticsDates(a.range.from,a.range.until),13,palette.muted,false));
        form.addView(text(updateText("Anterior: ","Previous: ")+analyticsDates(a.range.priorFrom,a.range.priorUntil),13,palette.muted,false));spacer(form,12);
        analyticsMetric(form,updateText("Tempo de foco","Focus time"),a.total.minutes,a.previous.minutes,true);
        analyticsMetric(form,updateText("Pomodoros concluídos","Completed pomodoros"),a.total.pomodoros,a.previous.pomodoros,false);
        analyticsMetric(form,updateText("Dias ativos","Active days"),a.total.dates.size(),a.previous.dates.size(),false);
        form.addView(text(updateText("Períodos em andamento comparam apenas os dias decorridos, limitados ao período anterior.","Ongoing periods compare only elapsed days, capped at the previous period."),12,palette.muted,false));
        analyticsDialog(updateText("Comparação","Comparison"),form);
    }
    private String analyticsChangeText(MobileAnalytics.Change change,boolean time){
        long amount=Math.abs(change.delta);
        String value=(change.delta>0?"+":change.delta<0?"−":"")+(time?duration(amount):Long.toString(amount));
        if(change.percent!=null&&change.percent!=0)value+=" ("+(change.percent>0?"+":"−")+Math.abs(change.percent)+"%)";
        return value;
    }
    private void analyticsMetric(LinearLayout parent,String label,long current,long prior,boolean time){
        parent.addView(text(label,13,palette.muted,true));spacer(parent,3);
        parent.addView(text(time?duration(current):Long.toString(current),23,palette.text,true));
        MobileAnalytics.Change change=new MobileAnalytics.Change(current,prior);
        parent.addView(text(analyticsChangeText(change,time)+" · "+updateText("Anterior: ","Previous: ")+(time?duration(prior):Long.toString(prior)),13,change.delta>0?palette.accent:palette.muted,false));
        spacer(parent,12);analyticsDivider(parent);spacer(parent,12);
    }
    private String analyticsChartLabel(LocalDate day,boolean monthly){
        DateTimeFormatter fmt=DateTimeFormatter.ofPattern(monthly?"MMM":isEnglishUi()?"M/d":"d/M",uiLocale());
        return day.format(fmt).replace(".","");
    }
    private int analyticsChartLineHeight(int sp){
        return Math.round(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,sp,getResources().getDisplayMetrics()));
    }
    private void analyticsChart(MobileAnalytics a){
        LinearLayout c=card();c.addView(text(updateText("Distribuição do foco","Focus distribution"),18,palette.text,true));spacer(c,4);
        boolean monthly=a.range.period==MobileHistory.Period.YEAR;
        List<MobileAnalytics.Point> points=MobileAnalytics.compactPoints(a.chart,7);
        boolean grouped=points.size()<a.chart.size();
        c.addView(text(grouped?updateText("Minutos por intervalo","Minutes per interval"):monthly?updateText("Minutos por mês","Minutes per month"):updateText("Minutos por dia","Minutes per day"),12,palette.muted,false));spacer(c,12);
        if(a.total.minutes==0)c.addView(text(updateText("Nenhuma sessão neste período.","No sessions in this period."),14,palette.muted,false));
        else{
            long max=1;for(MobileAnalytics.Point p:points)max=Math.max(max,p.minutes);
            LinearLayout bars=new LinearLayout(this);bars.setGravity(Gravity.BOTTOM);
            for(MobileAnalytics.Point p:points){
                LinearLayout cell=column();cell.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);cell.setPadding(dp(1),0,dp(1),0);
                TextView amount=metricValue(Long.toString(p.minutes),12);amount.setTextColor(palette.text);amount.setGravity(Gravity.CENTER);
                amount.setMinimumHeight(analyticsChartLineHeight(18));cell.addView(amount,new LinearLayout.LayoutParams(-1,-2));
                spacer(cell,4);
                LinearLayout track=column();track.setGravity(Gravity.BOTTOM);
                if(p.minutes>0){
                    View fill=new View(this);fill.setBackground(shape(palette.accent,4,0));
                    track.addView(fill,new LinearLayout.LayoutParams(-1,dp(Math.max(2,(int)Math.round(100d*p.minutes/max)))));
                }
                cell.addView(track,new LinearLayout.LayoutParams(dp(16),dp(100)));
                View baseline=new View(this);baseline.setBackgroundColor(palette.border);cell.addView(baseline,new LinearLayout.LayoutParams(-1,dp(1)));spacer(cell,6);
                String first=analyticsChartLabel(p.from,monthly),last=analyticsChartLabel(p.until.minusDays(1),monthly);
                TextView tick=metricValue(first,12);tick.setTextColor(palette.muted);tick.setTypeface(Typeface.DEFAULT);tick.setGravity(Gravity.CENTER);tick.setMinimumHeight(analyticsChartLineHeight(18));cell.addView(tick,new LinearLayout.LayoutParams(-1,-2));
                if(grouped){
                    // Reserve the same second line in every column, including the last short bucket.
                    TextView end=metricValue(first.equals(last)?" ":("–"+last),11);end.setTextColor(palette.muted);end.setTypeface(Typeface.DEFAULT);end.setGravity(Gravity.CENTER);end.setMinimumHeight(analyticsChartLineHeight(17));cell.addView(end,new LinearLayout.LayoutParams(-1,-2));
                }
                cell.setFocusable(true);cell.setBackground(ripple(palette.panel,6,0));cell.setContentDescription(analyticsDates(p.from,p.until)+": "+duration(p.minutes)+", "+p.count+updateText(" pomodoros. Ver sessões."," pomodoros. View sessions."));
                cell.setOnClickListener(v->showDashboardSessions(p.from,p.until,null));bars.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
            }
            c.addView(bars);
            spacer(c,8);c.addView(text(updateText("Toque em uma barra para ver as sessões.","Tap a bar to view its sessions."),12,palette.muted,false));
        }
        addCard(c);
    }
    private String analyticsGroupName(MobileAnalytics.Group g){
        return g.id.isEmpty()?updateText("Sem objetivo","No goal"):g.name.isEmpty()?updateText("Objetivo indisponível","Unavailable goal"):g.name;
    }
    private LinearLayout analyticsGroupRow(MobileAnalytics a,MobileAnalytics.Group g,boolean detailed){
        LinearLayout row=column();row.setPadding(0,dp(10),0,dp(10));row.setBackground(ripple(palette.panel,8,0));row.setMinimumHeight(dp(48));
        String name=analyticsGroupName(g);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(name,15,palette.text,true),new LinearLayout.LayoutParams(0,-2,1.6f));
        TextView time=metricValue(duration(g.minutes),15);time.setGravity(Gravity.END);
        LinearLayout.LayoutParams value=new LinearLayout.LayoutParams(0,-2,1);value.setMarginStart(dp(8));heading.addView(time,value);
        row.addView(heading);
        if(detailed){spacer(row,4);row.addView(categoryRow(g.category,categoryLabel(g.category),12));}
        long share=MobileAnalytics.sharePercent(g.minutes,a.total.minutes);
        spacer(row,5);row.addView(text(g.count+" pomodoros · "+share+"%",12,palette.muted,false));
        spacer(row,6);progressBar(row,g.minutes,a.total.minutes);
        row.setContentDescription(name+", "+duration(g.minutes)+", "+g.count+" pomodoros, "+share+"%. "+updateText("Ver sessões.","View sessions."));
        row.setFocusable(true);row.setOnClickListener(v->analyticsRangeSessions(a,g.id));return row;
    }
    private void analyticsGoals(MobileAnalytics a){
        LinearLayout c=card();c.addView(text(updateText("Foco por objetivo","Focus by goal"),18,palette.text,true));spacer(c,4);
        if(a.groups.isEmpty())c.addView(text(updateText("Nenhuma sessão neste período.","No sessions in this period."),14,palette.muted,false));
        else{
            int visible=Math.min(3,a.groups.size());
            for(int i=0;i<visible;i++)c.addView(analyticsGroupRow(a,a.groups.get(i),false));
            analyticsDivider(c);
            analyticsLink(c,updateText("Ver distribuição completa","View full distribution"),Integer.toString(a.groups.size()),()->analyticsRanking(a));
        }
        spacer(c,8);analyticsDivider(c);
        LinearLayout attainment=column();attainment.setPadding(0,dp(12),0,dp(8));
        attainment.setBackground(ripple(palette.panel,8,0));
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(updateText("Cumprimento de metas","Goal attainment"),15,palette.text,true),new LinearLayout.LayoutParams(0,-2,1.7f));
        TextView percent=metricValue(a.compliance.periods==0?"—":a.compliance.percent()+"%",21);percent.setGravity(Gravity.END);
        LinearLayout.LayoutParams amount=new LinearLayout.LayoutParams(0,-2,1f);amount.setMarginStart(dp(8));heading.addView(percent,amount);
        TextView more=text("›",22,palette.muted,false);more.setGravity(Gravity.END);heading.addView(more,new LinearLayout.LayoutParams(dp(22),-2));
        attainment.addView(heading);spacer(attainment,4);
        String detail=a.compliance.periods==0?updateText("Sem períodos completos para avaliar.","No complete goal periods to evaluate."):
            a.compliance.achieved+"/"+a.compliance.periods+updateText(" períodos com meta atingida"," periods with target met");
        attainment.addView(text(detail,13,palette.muted,false));
        if(a.compliance.periods>0){spacer(attainment,8);progressBar(attainment,a.compliance.achieved,a.compliance.periods);}
        attainment.setMinimumHeight(dp(48));attainment.setFocusable(true);
        attainment.setContentDescription(updateText("Cumprimento de metas: ","Goal attainment: ")+percent.getText()+", "+detail+updateText(". Ver critérios e comparação.",". View criteria and comparison."));
        attainment.setOnClickListener(v->analyticsCompliance(a));c.addView(attainment);addCard(c);
    }
    private void analyticsRanking(MobileAnalytics a){
        LinearLayout form=dialogFields();
        form.addView(text(analyticsDates(a.range.from,a.range.until),13,palette.muted,false));spacer(form,12);
        if(a.groups.isEmpty())form.addView(text(updateText("Nenhuma sessão neste período.","No sessions in this period."),14,palette.muted,false));
        else{
            // Keep the full distribution available without inflating a large view hierarchy.
            int size=20,pages=MobileHistory.pages(a.groups.size(),size);
            int[] index={0};
            LinearLayout list=column();
            LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER_VERTICAL);
            TextView prev=analyticsArrow("‹",()->{}),next=analyticsArrow("›",()->{});
            prev.setContentDescription(updateText("Página anterior","Previous page"));next.setContentDescription(updateText("Próxima página","Next page"));
            TextView position=text("",13,palette.muted,true);position.setGravity(Gravity.CENTER);
            controls.addView(prev,new LinearLayout.LayoutParams(dp(48),dp(48)));controls.addView(position,new LinearLayout.LayoutParams(0,-2,1));controls.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));
            if(pages>1){form.addView(controls);spacer(form,8);}
            form.addView(list);
            Runnable load=()->{
                list.removeAllViews();
                int first=index[0]*size,last=Math.min(first+size,a.groups.size());
                for(int i=first;i<last;i++){if(i>first)analyticsDivider(list);list.addView(analyticsGroupRow(a,a.groups.get(i),true));}
                position.setText((index[0]+1)+" / "+pages);
                prev.setEnabled(index[0]>0);prev.setAlpha(prev.isEnabled()?1f:.35f);
                next.setEnabled(index[0]+1<pages);next.setAlpha(next.isEnabled()?1f:.35f);
            };
            prev.setOnClickListener(v->{if(index[0]>0){index[0]--;load.run();}});
            next.setOnClickListener(v->{if(index[0]+1<pages){index[0]++;load.run();}});load.run();
        }
        analyticsDialog(updateText("Foco por objetivo","Focus by goal"),form);
    }
    private void analyticsCompliance(MobileAnalytics a){
        LinearLayout form=dialogFields();
        form.addView(text(analyticsDates(a.range.from,a.range.until),13,palette.muted,false));spacer(form,12);
        if(a.compliance.periods==0)form.addView(text(updateText("Ainda não há períodos completos para avaliar.","No complete goal periods to evaluate yet."),14,palette.muted,false));
        else{form.addView(text(a.compliance.percent()+"%",30,palette.text,true));form.addView(text(a.compliance.achieved+"/"+a.compliance.periods+updateText(" períodos com meta atingida"," periods with target met"),14,palette.muted,false));spacer(form,8);progressBar(form,a.compliance.achieved,a.compliance.periods);}
        spacer(form,12);analyticsDivider(form);spacer(form,12);
        form.addView(text(updateText("Anterior: ","Previous: ")+(a.previousCompliance.periods==0?updateText("sem período completo","no complete period"):a.previousCompliance.percent()+"% · "+a.previousCompliance.achieved+"/"+a.previousCompliance.periods),13,palette.muted,false));
        spacer(form,8);form.addView(text(updateText("Avalia períodos encerrados, sem alteração de meta, de objetivos atualmente ativos.","Includes closed periods with unchanged targets for currently active goals."),12,palette.muted,false));
        analyticsDialog(updateText("Cumprimento de metas","Goal attainment"),form);
    }
    private void analyticsConsistency(MobileAnalytics a,LocalDate today,ZoneId zone){
        java.time.YearMonth now=java.time.YearMonth.from(today);
        if(analyticsMonth==null||analyticsMonth.isAfter(now))analyticsMonth=now;
        int year=analyticsMonth.getYear();
        LocalDate first=LocalDate.of(year,1,1);
        if(analyticsDay==null||analyticsDay.isAfter(today)||analyticsDay.getYear()!=year)analyticsDay=year==today.getYear()?today:first;
        Map<LocalDate,MobileHistory.Total> days=MobileAnalytics.yearDays(a.sessions,year,zone,today);
        long yearMinutes=0;for(MobileHistory.Total total:days.values())yearMinutes+=total.minutes;
        LinearLayout c=card();c.addView(text(updateText("Consistência anual","Yearly consistency"),18,palette.text,true));spacer(c,8);
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev=analyticsArrow("‹",()->{analyticsMonth=analyticsMonth.minusYears(1);analyticsDay=null;refreshKeepScroll();});
        prev.setContentDescription(updateText("Ano anterior","Previous year"));nav.addView(prev,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView yearText=text(Integer.toString(year),18,palette.text,true);yearText.setGravity(Gravity.CENTER);nav.addView(yearText,new LinearLayout.LayoutParams(0,-2,1));
        TextView next=analyticsArrow("›",()->{analyticsMonth=analyticsMonth.plusYears(1);if(analyticsMonth.isAfter(now))analyticsMonth=now;analyticsDay=null;refreshKeepScroll();});
        next.setContentDescription(updateText("Próximo ano","Next year"));next.setEnabled(year<today.getYear());next.setAlpha(next.isEnabled()?1f:.4f);nav.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));c.addView(nav);
        spacer(c,6);c.addView(text(days.size()+updateText(days.size()==1?" dia ativo · ":" dias ativos · ",days.size()==1?" active day · ":" active days · ")+duration(yearMinutes),14,palette.muted,true));
        if(year==today.getYear()){
            spacer(c,4);c.addView(text(updateText("Sequência atual: ","Current streak: ")+stats.streak+updateText(stats.streak==1?" dia":" dias",stats.streak==1?" day":" days"),12,palette.muted,false));
        }
        spacer(c,8);

        // Like the desktop heatmap: Monday at the top, weeks from left to right.
        List<LocalDate> cells=MobileAnalytics.yearGrid(year);
        int columns=cells.size()/7,cellSize=dp(18),gap=dp(3),step=cellSize+gap,headerHeight=dp(24);
        LinearLayout board=new LinearLayout(this);board.setGravity(Gravity.TOP);
        LinearLayout weekdays=column();weekdays.addView(new View(this),new LinearLayout.LayoutParams(dp(28),headerHeight));
        String[] names=isEnglishUi()?new String[]{"Mon","","Wed","","Fri","","Sun"}:new String[]{"Seg","","Qua","","Sex","","Dom"};
        for(String name:names){
            TextView label=text(name,10,palette.muted,false);label.setGravity(Gravity.CENTER_VERTICAL);
            weekdays.addView(label,new LinearLayout.LayoutParams(dp(28),step));
        }
        board.addView(weekdays);
        android.widget.HorizontalScrollView horizontal=new android.widget.HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(true);horizontal.setFillViewport(false);
        LinearLayout strip=column();
        LinearLayout months=new LinearLayout(this);
        int startColumn=first.getDayOfWeek().getValue()-1;
        // Month labels span their week columns; the first day determines the label position.
        for(int m=1;m<=12;m++){
            LocalDate month=LocalDate.of(year,m,1);
            int col=(startColumn+month.getDayOfYear()-1)/7;
            int end=m==12?columns:(startColumn+month.plusMonths(1).getDayOfYear()-1)/7;
            TextView label=text(month.format(DateTimeFormatter.ofPattern("MMM",uiLocale())),11,palette.muted,true);
            label.setSingleLine(true);label.setGravity(Gravity.CENTER_VERTICAL);
            months.addView(label,new LinearLayout.LayoutParams((end-col)*step,headerHeight));
        }
        strip.addView(months);
        for(int weekday=0;weekday<7;weekday++){
            LinearLayout row=new LinearLayout(this);
            for(int week=0;week<columns;week++){
                LocalDate day=cells.get(week*7+weekday);
                View cell=new View(this);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(cellSize,cellSize);lp.setMargins(0,0,gap,gap);
                if(day!=null){
                    MobileHistory.Total total=days.get(day);long minutes=total==null?0:total.minutes;boolean future=day.isAfter(today);
                    int color=future?palette.bg:heatColor(MobileAnalytics.heatLevel(minutes));
                    cell.setBackground(shape(color,3,day.equals(today)?palette.accent:future?0:palette.border));
                    cell.setContentDescription(goalDate(day)+" · "+duration(minutes)+(future?updateText(" · Dia futuro"," · Future day"):updateText(" · Ver sessões"," · View sessions")));
                    if(!future){cell.setFocusable(true);cell.setOnClickListener(v->{analyticsDay=day;dashboardHistory(day);});}
                }
                row.addView(cell,lp);
            }
            strip.addView(row);
        }
        horizontal.addView(strip,new android.widget.FrameLayout.LayoutParams(-2,-2));
        board.addView(horizontal,new LinearLayout.LayoutParams(0,-2,1));c.addView(board);
        int anchorColumn=(startColumn+analyticsDay.getDayOfYear()-1)/7;
        horizontal.post(()->horizontal.scrollTo(Math.max(0,anchorColumn*step-horizontal.getWidth()/2),0));
        spacer(c,10);
        LinearLayout legend=new LinearLayout(this);legend.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
        legend.addView(text(updateText("Menos","Less"),12,palette.muted,false));
        for(int i=0;i<5;i++){View color=new View(this);color.setBackground(shape(heatColor(i),3,palette.border));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(14),dp(14));lp.setMargins(dp(4),0,0,0);legend.addView(color,lp);}
        TextView more=text(updateText("Mais","More"),12,palette.muted,false);more.setPadding(dp(5),0,0,0);legend.addView(more);c.addView(legend);
        spacer(c,6);c.addView(text(updateText("Deslize e toque nos dias","Swipe and tap a day"),12,palette.muted,false));
        addCard(c);
    }
    private String duration(long min){return min<60?min+" min":(min/60)+"h "+String.format(PT,"%02d",min%60)+"m";}
    private void metric(LinearLayout row,String name,int icon,String value){LinearLayout box=card();box.setPadding(dp(12),dp(12),dp(12),dp(12));addMetricTop(box,icon,palette.accent,value,23);spacer(box,4);box.addView(text(name,12,palette.muted,false));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(row.getChildCount()>0)lp.setMarginStart(dp(10));row.addView(box,lp);}
    private MobileCategoryIcons categoryIcons(){
        if(categoryIcons==null)categoryIcons=new MobileCategoryIcons(this);
        return categoryIcons;
    }
    private MobileCategoryCatalog categoryCatalog(){
        if(categoryCatalog==null){
            categoryCatalog=new MobileCategoryCatalog(new java.io.File(getFilesDir(),"categories-local.properties").toPath(),categoryIcons().ids());
            try{categoryCatalog.load();}catch(java.io.IOException error){android.util.Log.e("FocusFlow","Category catalog preserved",error);}
        }
        return categoryCatalog;
    }
    private List<String> categoryIds(){
        java.util.Set<String> ids=new java.util.LinkedHashSet<>(MobileCategories.defaultIds());
        for(MobileData.Entity e:records)if(!e.deleted()&&(MobileData.TASK.equals(e.type)||MobileData.GOAL.equals(e.type))&&!e.field("category").isEmpty())ids.add(e.field("category"));
        for(MobileCategoryCatalog.Item item:categoryCatalog().all())ids.add(item.id);
        ids.removeIf(id->!id.equals(categoryCatalog().resolve(id)));
        List<String> result=new ArrayList<>(ids);
        result.sort(java.util.Comparator.comparing(id->MobilePlanning.normalize(categoryLabel(id))));
        return result;
    }
    private String categoryLabel(String id){
        if(id==null||id.isEmpty())return tr(MobileCategories.NONE);
        if("Todas as categorias".equals(id))return updateText("Todas as categorias","All categories");
        MobileCategoryCatalog.Item item=categoryCatalog().get(id);
        return item.translatedDefault?tr(item.name):item.name;
    }
    private LinearLayout categoryRow(String id,String description,int fontSize){
        MobileCategories.Entry entry=categoryCatalog().get(id).art();
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        View glyph=categoryIcons().view(this,entry.icon,MobileCategoryIcons.categoryColor(entry,light));
        LinearLayout.LayoutParams mark=new LinearLayout.LayoutParams(dp(24),dp(24));mark.setMarginEnd(dp(8));row.addView(glyph,mark);
        row.addView(text(description,fontSize,palette.muted,false),new LinearLayout.LayoutParams(0,-2,1));return row;
    }
    private android.widget.Spinner categoryDropdown(LinearLayout parent,String label,List<String> ids,int selected){
        parent.addView(text(tr(label),13,palette.muted,true));
        android.widget.Spinner spinner=new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,ids){
            private View row(int position){
                String id=getItem(position);LinearLayout r=categoryRow(id,categoryLabel(id),15);
                r.setPadding(dp(8),dp(10),dp(8),dp(10));r.setMinimumHeight(dp(48));r.setBackgroundColor(palette.panel);return r;
            }
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){return row(position);}
            @Override public View getDropDownView(int position,View convert,android.view.ViewGroup parent){return row(position);}
        };
        spinner.setAdapter(adapter);spinner.setSelection(Math.max(0,selected));spinner.setMinimumHeight(dp(48));
        parent.addView(spinner,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return spinner;
    }
    private void categoryGallery(){ chooseCategoryIcon(null); }
    private void chooseCategoryIcon(java.util.function.Consumer<String> onPick){
        LinearLayout panel=dialogFields();
        TextView count=text("",13,palette.muted,false);panel.addView(count);
        EditText search=field(panel,updateText("Buscar ícone","Search icon"),"",80,false);
        android.widget.ListView list=new android.widget.ListView(this);
        int height=Math.min(dp(360),getResources().getDisplayMetrics().heightPixels/2);
        panel.addView(list,new LinearLayout.LayoutParams(-1,height));
        final List<MobileCategories.Art> matches=new ArrayList<>();
        android.widget.BaseAdapter adapter=new android.widget.BaseAdapter(){
            public int getCount(){return matches.size();}
            public Object getItem(int position){return matches.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int position,View convert,android.view.ViewGroup parent){
                MobileCategories.Art a=matches.get(position);
                LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10),dp(8),dp(10),dp(8));
                row.addView(categoryIcons().view(MainActivity.this,a.id,palette.accent),new LinearLayout.LayoutParams(dp(32),dp(32)));
                TextView title=text(a.label(isEnglishUi()),15,palette.text,true);title.setPadding(dp(12),0,0,0);
                row.addView(title,new LinearLayout.LayoutParams(0,-2,1));return row;
            }
        };
        list.setAdapter(adapter);
        Runnable refresh=()->{matches.clear();matches.addAll(categoryIcons().search(search.getText().toString()));count.setText(matches.size()+" / "+categoryIcons().count()+" "+updateText("ícones","icons"));adapter.notifyDataSetChanged();list.setSelection(0);};
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){refresh.run();}
            public void afterTextChanged(android.text.Editable e){}
        });refresh.run();
        AlertDialog gallery=new AlertDialog.Builder(this).setTitle(onPick==null?updateText("Biblioteca de ícones","Icon library"):updateText("Escolher ícone","Choose icon")).setView(panel).setPositiveButton(tr("Fechar"),null).create();
        if(onPick!=null)list.setOnItemClickListener((parent,v,position,id)->{String selected=matches.get(position).id;gallery.dismiss();onPick.accept(selected);});
        gallery.show();
    }
    private int categoryLinkCount(String id){
        int count=0;
        for(MobileData.Entity e:records)if(!e.deleted()&&(MobileData.TASK.equals(e.type)||MobileData.GOAL.equals(e.type))&&id.equals(e.field("category")))count++;
        return count;
    }
    private void manageCategories(){
        if(!storageOk)return;
        LinearLayout form=dialogFields();
        TextView warning=text(updateText("Sincronize as categorias antes de editar no PC. A troca preserva os IDs e não altera tarefas ou objetivos.","Sync categories before editing on the PC. Exchange preserves IDs and does not change tasks or goals."),12,palette.muted,false);
        form.addView(warning);spacer(form,10);
        EditText search=field(form,updateText("Buscar categoria","Search category"),"",80,false);
        LinearLayout tools=new LinearLayout(this);
        android.widget.ListView list=new android.widget.ListView(this);
        list.setDivider(null);list.setDividerHeight(dp(5));
        int height=Math.min(dp(360),getResources().getDisplayMetrics().heightPixels/3);
        final List<String> visible=new ArrayList<>();
        final Runnable[] refresh={null};
        android.widget.BaseAdapter adapter=new android.widget.BaseAdapter(){
            public int getCount(){return visible.size();}
            public Object getItem(int position){return visible.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int position,View unused,android.view.ViewGroup parent){
                String id=visible.get(position);
                LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(8),dp(5),dp(5),dp(5));row.setBackground(shape(palette.bg,10,palette.border));
                LinearLayout title=categoryRow(id,categoryLabel(id),15);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
                TextView edit=action(tr("Editar"),false,()->editCategory(id,refresh[0]));row.addView(edit,new LinearLayout.LayoutParams(-2,-2));
                if(!MobileCategories.isDefault(id)&&categoryCatalog().contains(id)){
                    TextView remove=action(tr("Excluir"),false,()->confirmCategoryRemoval(id,refresh[0]));
                    row.addView(remove,new LinearLayout.LayoutParams(-2,-2));
                }
                return row;
            }
        };
        list.setAdapter(adapter);
        refresh[0]=()->{
            visible.clear();String q=MobilePlanning.normalize(search.getText().toString());
            for(String id:categoryIds())if(!MobileCategories.NONE.equals(id)&&id.equals(categoryCatalog().resolve(id))&&MobilePlanning.normalize(categoryLabel(id)).contains(q))visible.add(id);
            adapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){refresh[0].run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        TextView create=action(updateText("+ Nova categoria","+ New category"),true,()->editCategory(null,refresh[0]));
        tools.addView(create,new LinearLayout.LayoutParams(0,-2,1));spacer(form,4);form.addView(tools);
        form.addView(action(updateText("Biblioteca de ícones","Icon library"),false,this::categoryGallery));spacer(form,8);
        form.addView(action(updateText("Sincronizar categorias com PC","Sync categories with PC"),false,()->syncCategories(refresh[0])));spacer(form,8);
        form.addView(list,new LinearLayout.LayoutParams(-1,height));refresh[0].run();
        AlertDialog manager=new AlertDialog.Builder(this).setTitle(updateText("Categorias","Categories")).setView(form).setPositiveButton(tr("Fechar"),null).create();
        manager.show();if(manager.getWindow()!=null)manager.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private void syncCategories(Runnable after){
        if(categoryBusy||!storageOk)return;
        if(pairState==null||!pairState.paired||!prefs.getBoolean("auto_sync",false)){Toast.makeText(this,updateText("Conecte ao PC e ative a sincronização.","Connect to the PC and enable sync."),Toast.LENGTH_LONG).show();return;}
        if(!PAIR_BUSY.compareAndSet(false,true)){Toast.makeText(this,updateText("Aguarde a troca atual e tente novamente.","Wait for the current transfer and retry."),Toast.LENGTH_SHORT).show();return;}
        categoryBusy=true;
        final UUID owner=UUID.fromString(deviceId);final android.content.Context app=getApplicationContext();
        final android.app.ProgressDialog progress=android.app.ProgressDialog.show(this,updateText("Categorias","Categories"),updateText("Sincronizando…","Syncing…"),true,false);
        PAIR_WORK.execute(()->{
            String error=null;try{MobileCategorySync.run(app,owner);}catch(Exception e){error=e.getMessage();}
            final String result=error;PAIR_BUSY.set(false);
            runOnUiThread(()->{categoryBusy=false;if(isFinishing()||isDestroyed())return;progress.dismiss();
                categoryCatalog=null;after.run();refreshKeepScroll();
                new AlertDialog.Builder(this).setTitle(updateText("Categorias","Categories")).setMessage(result==null?updateText("Catálogos sincronizados.","Catalogs synchronized."):result).setPositiveButton("OK",null).show();
            });
        });
    }
    private void editCategory(String id,Runnable after){
        if(categoryBusy)return;
        if(!categoryCatalog().writable()||categoryIcons().count()!=200){
            Toast.makeText(this,updateText("Catálogo indisponível. Arquivo original preservado.","Catalog unavailable. Original file preserved."),Toast.LENGTH_LONG).show();return;
        }
        MobileCategoryCatalog.Item item=id==null?null:categoryCatalog().get(id);
        LinearLayout form=dialogFields();
        EditText name=field(form,updateText("Nome da categoria","Category name"),item==null?"":item.name,80,false);
        final String[] selected={item==null?"tag":item.icon};
        final Runnable[] onPreview={null};
        LinearLayout preview=new LinearLayout(this);preview.setGravity(Gravity.CENTER_VERTICAL);form.addView(preview);
        form.addView(action(updateText("Escolher ícone","Choose icon"),false,()->chooseCategoryIcon(icon->{selected[0]=icon;if(onPreview[0]!=null)onPreview[0].run();})));
        spacer(form,12);
        EditText color=field(form,updateText("Cor (Hex)","Color (Hex)"),item==null?"#a78bfa":item.color,7,false);
        color.setSingleLine(true);color.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        String[] colors={"#a78bfa","#60a5fa","#38bdf8","#2dd4bf","#34d399","#4ade80","#fbbf24","#fb923c","#f87171","#f472b6","#e879f9","#818cf8","#94a3b8","#64748b","#ffffff","#111827"};
        for(int i=0;i<colors.length;i+=8){
            LinearLayout row=new LinearLayout(this);
            for(int j=i;j<i+8;j++){
                final String hex=colors[j];View swatch=new View(this);swatch.setBackground(shape(Color.parseColor(hex),9,palette.border));swatch.setContentDescription(hex);swatch.setOnClickListener(v->color.setText(hex));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(32),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(swatch,lp);
            }
            form.addView(row);
        }
        Runnable redraw=()->{
            preview.removeAllViews();String hex=color.getText().toString();if(!hex.matches("#[0-9a-fA-F]{6}"))hex="#94a3b8";
            MobileCategories.Entry art=new MobileCategories.Entry("",selected[0],hex);
            preview.addView(categoryIcons().view(this,selected[0],MobileCategoryIcons.categoryColor(art,light)),new LinearLayout.LayoutParams(dp(44),dp(44)));
            String title=name.getText().toString().trim();preview.addView(text(title.isEmpty()?updateText("Prévia","Preview"):title,17,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        };
        onPreview[0]=redraw;
        android.text.TextWatcher watcher=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){redraw.run();}
            public void afterTextChanged(android.text.Editable e){}
        };
        name.addTextChangedListener(watcher);color.addTextChangedListener(watcher);redraw.run();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(id==null?updateText("Nova categoria","New category"):updateText("Editar categoria","Edit category")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Salvar"),null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
            try{
                categoryCatalog().save(id,name.getText().toString(),selected[0],color.getText().toString());
                dialog.dismiss();after.run();refreshKeepScroll();
            }catch(IllegalArgumentException e){Toast.makeText(this,updateText("Confira o nome (único) e a cor #RRGGBB.","Check the unique name and #RRGGBB color."),Toast.LENGTH_LONG).show();}
            catch(java.io.IOException e){Toast.makeText(this,updateText("Não foi possível salvar a categoria.","Unable to save category."),Toast.LENGTH_LONG).show();}
        }));dialog.show();
    }
    private void confirmCategoryRemoval(String id,Runnable after){
        if(categoryBusy)return;
        if(categoryLinkCount(id)>0){Toast.makeText(this,updateText("Categoria vinculada a tarefas ou objetivos. Remoção indisponível.","Category linked to tasks or goals. Removal unavailable."),Toast.LENGTH_LONG).show();return;}
        new AlertDialog.Builder(this).setTitle(updateText("Excluir categoria?","Delete category?")).setMessage(categoryLabel(id))
            .setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Excluir"),(d,w)->{
                try{
                    boolean linked=false;for(MobileData.Entity e:database.snapshot())if(!e.deleted()&&(MobileData.TASK.equals(e.type)||MobileData.GOAL.equals(e.type))&&id.equals(e.field("category")))linked=true;
                    categoryCatalog().remove(id,linked);
                    if(id.equals(taskCategory))taskCategory="";
                    after.run();refreshKeepScroll();
                }catch(java.io.IOException|RuntimeException error){Toast.makeText(this,updateText("Categoria preservada. Não foi possível excluir.","Category preserved. Could not delete."),Toast.LENGTH_LONG).show();}
            }).show();
    }
    private void addCompactCard(View view){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(7);content.addView(view,lp);
    }
    private LinearLayout compactSection(String key,String title,String subtitle,String drawable,MobileData.Entity goal,java.util.function.Consumer<LinearLayout> fill){
        LinearLayout shell=card();shell.setPadding(dp(10),dp(3),dp(10),dp(3));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout toggle=new LinearLayout(this);toggle.setGravity(Gravity.CENTER_VERTICAL);toggle.setMinimumHeight(dp(54));toggle.setPadding(dp(3),dp(6),dp(6),dp(6));toggle.setBackground(ripple(Color.TRANSPARENT,10,0));toggle.setFocusable(true);
        toggle.addView(icon(resourceId("drawable",drawable),22,palette.accent),new LinearLayout.LayoutParams(dp(22),dp(22)));
        LinearLayout words=column();TextView name=text(title,15,palette.text,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(name);
        if(!subtitle.isEmpty()){TextView sub=text(subtitle,12,palette.muted,false);sub.setMaxLines(2);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(sub);}
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.setMarginStart(dp(10));toggle.addView(words,wp);
        TextView arrow=text("⌄",20,palette.muted,true);arrow.setGravity(Gravity.CENTER);toggle.addView(arrow,new LinearLayout.LayoutParams(dp(26),dp(36)));
        header.addView(toggle,new LinearLayout.LayoutParams(0,-2,1));
        if(goal!=null)header.addView(goalMenu(goal),new LinearLayout.LayoutParams(dp(48),dp(48)));
        shell.addView(goal==null?header:swipeDelete(header,goal));
        LinearLayout body=column();body.setPadding(0,dp(3),0,dp(7));shell.addView(body);
        boolean[] built={false};
        Runnable display=()->{
            boolean open=compactSections.isOpen(key);arrow.setText(open?"⌃":"⌄");
            toggle.setSelected(open);toggle.setContentDescription(title+(subtitle.isEmpty()?"":" · "+subtitle)+(open?updateText(" · Recolher"," · Collapse"):updateText(" · Expandir"," · Expand")));
            if(open&&!built[0]){analyticsDivider(body);fill.accept(body);built[0]=true;}
            body.setVisibility(open?View.VISIBLE:View.GONE);
        };
        display.run();
        toggle.setOnClickListener(v->{
            if(pixelMotion()&&android.animation.ValueAnimator.areAnimatorsEnabled()){
                android.transition.TransitionManager.beginDelayedTransition(content,new android.transition.ChangeBounds().setDuration(150));
            }
            compactSections.toggle(key);display.run();
        });
        return shell;
    }
    private void compactMetric(LinearLayout row,String value,String label,int color){
        LinearLayout col=column();col.setGravity(Gravity.CENTER_HORIZONTAL);TextView number=text(value,22,color,true);number.setGravity(Gravity.CENTER);col.addView(number);
        TextView caption=text(label,12,palette.muted,false);caption.setGravity(Gravity.CENTER);col.addView(caption);row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void tasks(){
        if(!storageOk){storageError();return;}
        if(goalDetailId!=null){goalDetails();return;}
        LocalDate today=stats.today;
        if(!taskCategory.isEmpty())taskCategory=categoryCatalog().resolve(taskCategory);
        if(!categoryIds().contains(taskCategory))taskCategory="";
        MobileUnifiedPlanning view=new MobileUnifiedPlanning(records,taskQuery,taskStatus,taskCategory,taskPriority,selectedDate,showArchived,today,this::categoryLabel,categoryCatalog()::resolve);
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.addView(action(updateText("+ Criar","+ Create"),true,this::planningCreate),new LinearLayout.LayoutParams(0,-2,1));
        int extra=(taskStatus!=1?1:0)+(!taskQuery.isEmpty()?1:0)+(!taskCategory.isEmpty()?1:0)+(!taskPriority.isEmpty()?1:0)+(showArchived?1:0)+(selectedDate!=null?1:0);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-2,-2);fp.setMarginStart(dp(8));
        toolbar.addView(action(updateText("Filtrar","Filter")+(extra>0?" · "+extra:""),false,this::planningFilters),fp);
        LinearLayout calendar=column();calendar.setGravity(Gravity.CENTER);calendar.setBackground(ripple(selectedDate==null?palette.bar:palette.selected,MobileDesign.CONTROL_RADIUS,0));
        calendar.addView(icon(resourceId("drawable","ff_calendar"),22,selectedDate==null?palette.text:palette.accent));
        calendar.setFocusable(true);calendar.setContentDescription(updateText("Calendário de tarefas","Task calendar"));calendar.setOnClickListener(v->taskCalendarDialog());
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(48),dp(48));cp.setMarginStart(dp(8));toolbar.addView(calendar,cp);content.addView(toolbar);spacer(content,12);
        LinearLayout overview=new LinearLayout(this);overview.setGravity(Gravity.CENTER_VERTICAL);
        overview.addView(text(view.matching.size()+updateText(" tarefas no filtro"," tasks in filter"),12,palette.muted,false),new LinearLayout.LayoutParams(0,-2,1));
        if(selectedDate!=null){TextView date=action(goalDate(selectedDate)+" ×",false,()->{selectedDate=null;resetPlanningLayout();refreshKeepScroll();});date.setTextColor(palette.accent);overview.addView(date);}
        content.addView(overview);
        List<String> labels=new ArrayList<>();
        if(taskStatus!=1)labels.add(taskStatusLabel(taskStatus));
        if(!taskQuery.isEmpty())labels.add(taskQuery);
        if(!taskCategory.isEmpty())labels.add(categoryLabel(taskCategory));
        if(!taskPriority.isEmpty())labels.add(tr(MobilePlanning.priorityLabel(taskPriority)));
        if(showArchived)labels.add(updateText("Inclui arquivados","Includes archived"));
        if(!labels.isEmpty()){TextView hint=text(String.join(" · ",labels),12,palette.muted,false);hint.setMaxLines(2);hint.setEllipsize(android.text.TextUtils.TruncateAt.END);content.addView(hint);}
        spacer(content,8);
        MobileCompactSections.Counts counts=new MobileCompactSections.Counts(view,today);
        LinearLayout indicators=card();indicators.setPadding(dp(8),dp(9),dp(8),dp(9));LinearLayout values=new LinearLayout(this);
        compactMetric(values,Integer.toString(counts.overdue),updateText("Atrasadas","Overdue"),counts.overdue>0?(light?0xffad2828:0xffff8585):palette.text);
        compactMetric(values,Integer.toString(counts.today),updateText("Hoje","Today"),palette.text);
        compactMetric(values,Integer.toString(counts.goals),updateText("Objetivos","Goals"),palette.text);indicators.addView(values);addCompactCard(indicators);
        if(view.matching.isEmpty()&&view.goals.isEmpty()){LinearLayout empty=card();empty.addView(text(extra>0?updateText("Nenhum resultado","No results"):updateText("Seu planejamento está vazio","Your planning is empty"),16,palette.text,true));
            if(extra>0){spacer(empty,8);empty.addView(action(updateText("Limpar filtros","Clear filters"),false,()->{resetUnifiedPlanningFilters();refreshKeepScroll();}));}addCard(empty);return;}
        if(!view.standalone.isEmpty()){
            addCompactCard(compactSection("plan:loose",updateText("Tarefas avulsas","Standalone tasks"),planningGroupCount(view.standalone,today),"ff_tasks",null,body->planningTaskRows(body,"loose",view.standalone,today,5)));
        }
        if(!view.goals.isEmpty()){
            MobileGoalList goalProgress=new MobileGoalList(records,MobileHistory.sessions(records),today,ZoneId.systemDefault());
            int shown=Math.min(planningGoalLimit,view.goals.size());
            for(int i=0;i<shown;i++){
                MobileUnifiedPlanning.GoalGroup group=view.goals.get(i);MobileData.Entity goal=group.goal;boolean archived=MobilePlanning.archived(goal);
                MobileHistory.GoalProgress progress=archived?null:goalProgress.progress(goal);
                String meta=planningGroupCount(group.tasks,today)+(archived?updateText(" · Arquivado"," · Archived"):progress==null?"":" · "+progress.count+"/"+progress.target+" pomodoros");
                addCompactCard(compactSection("plan:"+goal.id,goal.field("name"),meta,"ff_goal",goal,body->{
                    LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER_VERTICAL);
                    actions.addView(action(updateText("Detalhes","Details"),false,()->openGoalDetails(goal.id)),new LinearLayout.LayoutParams(0,-2,1));
                    if(!archived){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(6));actions.addView(action(updateText("+ Tarefa","+ Task"),false,()->quickTask(goal)),lp);}
                    body.addView(actions);if(progress!=null){spacer(body,5);progressBar(body,progress.count,progress.target);}
                    planningTaskRows(body,goal.id,group.tasks,today,3);
                }));
            }
            if(shown<view.goals.size())content.addView(action(updateText("Mostrar mais objetivos","Show more goals")+" ("+(view.goals.size()-shown)+")",false,()->{planningGoalLimit+=6;refreshKeepScroll();}));
        }
        if(!view.unavailable.isEmpty()){
            addCompactCard(compactSection("plan:unavailable",updateText("Objetivo indisponível","Unavailable goal"),planningGroupCount(view.unavailable,today),"ff_tasks",null,body->planningTaskRows(body,"unavailable",view.unavailable,today,5)));
        }
    }
    private String planningGroupCount(List<MobileData.Entity> tasks,LocalDate today){
        int late=MobilePlanning.statusCounts(tasks,today)[3];return tasks.size()+updateText(tasks.size()==1?" tarefa":" tarefas",tasks.size()==1?" task":" tasks")+(late>0?" · "+late+updateText(late==1?" atrasada":" atrasadas",late==1?" overdue":" overdue"):"");
    }
    private void planningCreate(){
        LinearLayout body=column();final android.app.Dialog[] d={null};
        body.addView(focusOption(updateText("Nova tarefa","New task"),"","ff_tasks",false,()->{d[0].dismiss();quickTask();}));
        spacer(body,8);body.addView(focusOption(updateText("Novo objetivo","New goal"),"","ff_goal",false,()->{d[0].dismiss();quickGoal();}));
        d[0]=focusModal(updateText("Criar","Create"),body,tr("Fechar"),null,null,null);
    }
    private void planningTaskRows(LinearLayout parent,String key,List<MobileData.Entity> tasks,LocalDate today,int limit){
        if(tasks.isEmpty()){TextView hint=text(taskStatus==1&&taskQuery.isEmpty()&&taskCategory.isEmpty()&&taskPriority.isEmpty()&&selectedDate==null?updateText("Nenhuma tarefa pendente","No pending tasks"):updateText("Nenhuma tarefa neste filtro","No tasks in this filter"),12,palette.muted,false);hint.setPadding(dp(4),dp(8),0,dp(6));parent.addView(hint);return;}
        int max=planningTaskLimits.getOrDefault(key,limit),remaining=max;
        for(Map.Entry<MobileTaskGroups.Group,List<MobileData.Entity>> part:MobileTaskGroups.partition(tasks,today).entrySet()){
            if(remaining<=0)break;
            TextView title=text(taskGroupLabel(part.getKey()),12,part.getKey()==MobileTaskGroups.Group.OVERDUE?(light?0xffad2828:0xffff8585):palette.muted,true);title.setPadding(dp(4),dp(8),0,dp(2));parent.addView(title);
            int shown=Math.min(remaining,part.getValue().size());
            for(int i=0;i<shown;i++){if(i>0)analyticsDivider(parent);parent.addView(taskCompactRow(part.getValue().get(i),today));}
            remaining-=shown;
        }
        if(tasks.size()>max)parent.addView(action(updateText("Mostrar mais tarefas","Show more tasks")+" ("+(tasks.size()-max)+")",false,()->{planningTaskLimits.put(key,max+12);refreshKeepScroll();}));
    }
    private String taskStatusLabel(int status){
        return status==0?updateText("Todas","All"):tr(MobilePlanning.STATUSES[status]);
    }
    private void resetPlanningLayout(){planningTaskLimits.clear();planningGoalLimit=6;}
    private void resetUnifiedPlanningFilters(){resetTaskFilters();resetGoalFilters();resetPlanningLayout();}
    private void planningFilters(){
        LinearLayout body=column();EditText query=focusInput(updateText("Buscar tarefa ou objetivo","Search task or goal"),taskQuery,160,false);body.addView(query);spacer(body,12);
        int[] status={taskStatus},category={0},priority={Math.max(0,java.util.Arrays.asList(MobilePlanning.PRIORITIES).indexOf(taskPriority)+1)};
        boolean[] archived={showArchived};LocalDate[] date={selectedDate};
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);heading.addView(text(updateText("Estado das tarefas","Task status"),14,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));TextView clear=action(updateText("Limpar","Clear"),false,()->{});heading.addView(clear);body.addView(heading);spacer(body,4);
        LinearLayout chips=column();body.addView(chips);Runnable[] rebuild={null};
        rebuild[0]=()->{chips.removeAllViews();for(int i=0;i<4;i+=2){LinearLayout row=new LinearLayout(this);for(int j=i;j<i+2;j++){final int index=j;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(j>i)lp.setMarginStart(dp(6));row.addView(historyFilterChip(taskStatusLabel(j),status[0]==j,()->{status[0]=index;rebuild[0].run();}),lp);}if(i>0)spacer(chips,6);chips.addView(row);}};rebuild[0].run();spacer(body,12);
        List<String> cats=new ArrayList<>(),names=new ArrayList<>();cats.add("");cats.addAll(categoryIds());names.add(updateText("Todas as categorias","All categories"));for(int i=1;i<cats.size();i++)names.add(categoryLabel(cats.get(i)));category[0]=Math.max(0,cats.indexOf(taskCategory));
        List<String> priorities=java.util.Arrays.asList(updateText("Todas","All"),updateText("Baixa","Low"),updateText("Normal","Normal"),updateText("Alta","High"));
        TextView cat=text(names.get(category[0]),15,palette.text,true),pri=text(priorities.get(priority[0]),15,palette.text,true);
        body.addView(historyPickerField(updateText("Categoria","Category"),cat,()->historyPickOption(updateText("Categoria","Category"),names,category[0],"ff_palette",i->{category[0]=i;cat.setText(names.get(i));})));spacer(body,8);
        body.addView(historyPickerField(updateText("Prioridade das tarefas","Task priority"),pri,()->historyPickOption(updateText("Prioridade","Priority"),priorities,priority[0],"ff_tasks",i->{priority[0]=i;pri.setText(priorities.get(i));})));spacer(body,8);
        TextView dateText=text(date[0]==null?updateText("Todos os dias","All days"):goalDate(date[0]),15,palette.text,true);
        body.addView(historyPickerField(updateText("Prazo das tarefas","Task due date"),dateText,()->{
            LocalDate initial=date[0]==null?stats.today:date[0];new android.app.DatePickerDialog(this,(v,y,m,day)->{date[0]=LocalDate.of(y,m+1,day);dateText.setText(goalDate(date[0]));},initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth()).show();
        }));body.addView(action(updateText("Remover data","Clear date"),false,()->{date[0]=null;dateText.setText(updateText("Todos os dias","All days"));}));spacer(body,8);
        TextView archive=historyFilterChip("",archived[0],()->{});Runnable archiveLabel=()->{archive.setText((archived[0]?"✓  ":"")+updateText("Mostrar todos os arquivados","Show all archived goals"));archive.setSelected(archived[0]);archive.setBackground(ripple(archived[0]?palette.selected:palette.bar,12,archived[0]?palette.accent:0));archive.setTextColor(archived[0]?palette.accent:palette.text);archive.setContentDescription(archive.getText());};archiveLabel.run();archive.setOnClickListener(v->{archived[0]=!archived[0];archiveLabel.run();});body.addView(archive);spacer(body,8);
        clear.setOnClickListener(v->{query.setText("");status[0]=1;category[0]=0;priority[0]=0;archived[0]=false;date[0]=null;dateText.setText(updateText("Todos os dias","All days"));cat.setText(names.get(0));pri.setText(priorities.get(0));archiveLabel.run();rebuild[0].run();});
        final android.app.Dialog[] dlg={null};body.addView(ui.detailRow(updateText("Gerenciar categorias","Manage categories"),"",0,palette.muted,()->{dlg[0].dismiss();manageCategories();}));
        dlg[0]=focusModal(updateText("Filtrar planejamento","Filter planning"),body,tr("Fechar"),null,tr("Aplicar"),()->{
            taskQuery=query.getText().toString().trim();taskStatus=status[0];taskCategory=cats.get(category[0]);taskPriority=priority[0]==0?"":MobilePlanning.PRIORITIES[priority[0]-1];showArchived=archived[0];selectedDate=date[0];if(selectedDate!=null)calendarMonth=java.time.YearMonth.from(selectedDate);resetPlanningLayout();dlg[0].dismiss();refreshKeepScroll();scroll.post(()->scroll.scrollTo(0,0));
        });
    }
    private String taskGroupLabel(MobileTaskGroups.Group group){
        switch(group){
            case OVERDUE:return updateText("Atrasadas","Overdue");
            case TODAY:return updateText("Hoje","Today");
            case UPCOMING:return updateText("Próximas","Upcoming");
            case UNDATED:return tr("Sem prazo");
            default:return updateText("Concluídas","Completed");
        }
    }
    private View taskCompactRow(MobileData.Entity e,LocalDate today){
        boolean done=MobilePlanning.done(e),late=MobilePlanning.overdue(e,today);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(60));row.setPadding(0,dp(4),0,dp(4));
        // A task is a focus item, not an independently completable checklist entry.
        boolean canFocus=!done&&activeFocus==null&&freeFocus==null&&MobilePlanningCalendar.focusEligible(e,records);
        TextView mark=text(done?"✓":canFocus?"▶":"•",19,done?(light?0xff197047:0xff80dca6):canFocus?palette.accent:palette.muted,true);
        mark.setGravity(Gravity.CENTER);
        if(canFocus){mark.setBackground(ripple(Color.TRANSPARENT,9,0));mark.setFocusable(true);mark.setContentDescription(updateText("Iniciar foco: ","Start focus: ")+e.field("title"));mark.setOnClickListener(v->playPlannedTask(e.id));}
        else{mark.setContentDescription(done?updateText("Concluída","Completed"):updateText("Pendente","Pending"));mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
        row.addView(mark,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout words=column();words.setPadding(0,dp(6),0,dp(6));words.setMinimumHeight(dp(48));words.setGravity(Gravity.CENTER_VERTICAL);
        words.setBackground(ripple(Color.TRANSPARENT,8,0));
        TextView title=text(e.field("title"),16,done?palette.muted:palette.text,true);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(done)title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);words.addView(title);
        List<String> details=new ArrayList<>();
        if(!e.field("due").isEmpty()&&!today.toString().equals(e.field("due")))details.add(goalDate(LocalDate.parse(e.field("due"))));
        String category=categoryLabel(e.field("category"));
        if(!MobileCategories.NONE.equals(categoryCatalog().resolve(e.field("category"))))details.add(category);
        if("ALTA".equals(e.field("priority")))details.add(updateText("Alta prioridade","High priority"));
        if(!details.isEmpty()){TextView meta=text(String.join(" · ",details),12,late?(light?0xffad2828:0xffff8585):palette.muted,false);meta.setMaxLines(2);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(meta);}
        words.setContentDescription(updateText("Editar tarefa: ","Edit task: ")+e.field("title"));words.setFocusable(true);words.setOnClickListener(v->editor(false,e));
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView menu=action("⋯",false,()->{});menu.setBackground(ripple(Color.TRANSPARENT,9,0));menu.setPadding(0,0,0,0);menu.setTextSize(23);
        menu.setContentDescription(updateText("Opções: ","Options: ")+e.field("title"));
        menu.setOnClickListener(v->{
            android.widget.PopupMenu popup=new android.widget.PopupMenu(this,menu);
            popup.getMenu().add(0,1,0,tr("Editar"));
            if(activeFocus==null&&freeFocus==null&&MobilePlanningCalendar.focusEligible(e,records))popup.getMenu().add(0,2,1,updateText("Iniciar foco","Start focus"));
            popup.getMenu().add(0,3,2,tr("Excluir"));
            popup.setOnMenuItemClickListener(item->{if(item.getItemId()==1)editor(false,e);else if(item.getItemId()==2)playPlannedTask(e.id);else if(item.getItemId()==3)deleteRecord(e);return true;});popup.show();
        });row.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));return swipeDelete(row,e);
    }
    private void resetTaskFilters(){
        taskStatus=1;taskQuery="";taskCategory="";taskPriority="";selectedDate=null;taskListLimit=60;
    }
    private void styleTaskDialog(AlertDialog dialog){
        if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(shape(palette.panel,MobileDesign.SURFACE_RADIUS,0));
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL})if(dialog.getButton(id)!=null)dialog.getButton(id).setTextColor(palette.accent);
    }
    private void taskCalendarDialog(){
        LinearLayout form=dialogFields();
        final AlertDialog[] dialog={null};
        java.time.YearMonth[] month={selectedDate==null?calendarMonth:java.time.YearMonth.from(selectedDate)};
        Runnable[] rebuild={null};
        java.util.function.Consumer<LocalDate> select=date->{selectedDate=date;if(date!=null)calendarMonth=java.time.YearMonth.from(date);else calendarMonth=month[0];taskListLimit=60;resetPlanningLayout();dialog[0].dismiss();refreshKeepScroll();scroll.post(()->scroll.scrollTo(0,0));};
        rebuild[0]=()->{
            form.removeAllViews();
            LinearLayout months=new LinearLayout(this);months.setGravity(Gravity.CENTER_VERTICAL);
            TextView prev=analyticsArrow("‹",()->{month[0]=month[0].minusMonths(1);rebuild[0].run();});prev.setContentDescription(updateText("Mês anterior","Previous month"));months.addView(prev,new LinearLayout.LayoutParams(dp(48),dp(44)));
            TextView name=text(month[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",uiLocale())),15,palette.text,true);name.setGravity(Gravity.CENTER);months.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView next=analyticsArrow("›",()->{month[0]=month[0].plusMonths(1);rebuild[0].run();});next.setContentDescription(updateText("Próximo mês","Next month"));months.addView(next,new LinearLayout.LayoutParams(dp(48),dp(44)));form.addView(months);spacer(form,8);
            LocalDate today=stats.today;MobilePlanningCalendar index=new MobilePlanningCalendar(records,month[0],today,categoryCatalog()::resolve);
            LinearLayout weekdays=new LinearLayout(this);
            for(String day:isEnglishUi()?new String[]{"Sun","Mon","Tue","Wed","Thu","Fri","Sat"}:new String[]{"Dom","Seg","Ter","Qua","Qui","Sex","Sáb"}){TextView v=text(day,10,palette.muted,true);v.setGravity(Gravity.CENTER);weekdays.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
            form.addView(weekdays);spacer(form,4);
            for(int w=0;w<6;w++){
                LinearLayout week=new LinearLayout(this);boolean populated=false;
                for(int i=0;i<7;i++){
                    LocalDate date=index.cells.get(w*7+i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);lp.setMargins(dp(1),dp(1),dp(1),dp(1));
                    if(date==null){week.addView(new View(this),lp);continue;}populated=true;
                    MobilePlanningCalendar.Day day=index.day(date);boolean chosen=date.equals(selectedDate);
                    LinearLayout cell=column();cell.setGravity(Gravity.CENTER);cell.setBackground(ripple(chosen?palette.selected:palette.panel,8,date.equals(today)?palette.accent:0));
                    TextView number=text(Integer.toString(date.getDayOfMonth()),14,chosen?palette.accent:palette.text,true);number.setGravity(Gravity.CENTER);cell.addView(number);
                    TextView marker=text(day.pending>0?(day.pending>99?"99+":Integer.toString(day.pending)):day.completed>0?"✓":"",10,day.overdue>0?(light?0xffad2828:0xffff8585):palette.accent,false);marker.setGravity(Gravity.CENTER);cell.addView(marker);
                    cell.setContentDescription(goalDate(date)+" · "+day.pending+updateText(" pendentes · "," pending · ")+day.completed+updateText(" concluídas"," completed"));cell.setSelected(chosen);cell.setFocusable(true);cell.setOnClickListener(v->select.accept(date));week.addView(cell,lp);
                }
                if(populated)form.addView(week);
            }
            spacer(form,6);form.addView(text(updateText("Números: tarefas pendentes · ✓ concluídas","Numbers: pending tasks · ✓ completed"),12,palette.muted,false));spacer(form,8);
            form.addView(action(tr("Hoje"),false,()->select.accept(today)));
        };
        rebuild[0].run();
        dialog[0]=new AlertDialog.Builder(this).setTitle(tr("Calendário")).setView(dialogScroll(form))
            .setNegativeButton(tr("Fechar"),null).setPositiveButton(tr("Todos os dias"),(d,w)->{selectedDate=null;calendarMonth=month[0];taskListLimit=60;resetPlanningLayout();refreshKeepScroll();}).create();
        dialog[0].show();styleTaskDialog(dialog[0]);
    }
    private void quickTask(){quickTask(null);}
    private void quickTask(MobileData.Entity goal){
        MobileTaskDraft draft=new MobileTaskDraft(null,goalDetailId==null?selectedDate:null);
        if(goal!=null){draft.goal=goal.id;draft.category=goal.field("category");}
        LinearLayout form=dialogFields();
        EditText title=taskEditorField(form,tr("Título"),updateText("O que precisa fazer?","What do you need to do?"),"",120,false);
        TextView due=action("",false,()->{});Runnable update=()->due.setText(draft.due==null?tr("Sem prazo"):goalDate(draft.due));update.run();
        due.setOnClickListener(v->{LocalDate d=draft.due==null?stats.today:draft.due;new android.app.DatePickerDialog(this,(p,y,m,day)->{draft.due=LocalDate.of(y,m+1,day);update.run();},d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();});
        LinearLayout dateRow=new LinearLayout(this);dateRow.setGravity(Gravity.CENTER_VERTICAL);dateRow.addView(due,new LinearLayout.LayoutParams(0,-2,1));
        TextView clear=action("×",false,()->{draft.due=null;update.run();});clear.setContentDescription(updateText("Remover prazo","Remove due date"));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),-2);lp.setMarginStart(dp(8));dateRow.addView(clear,lp);form.addView(dateRow);spacer(form,8);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(updateText("Nova tarefa","New task")).setView(dialogScroll(form))
            .setNegativeButton(tr("Cancelar"),null).setNeutralButton(updateText("Mais opções","More options"),(d,w)->{draft.title=title.getText().toString();taskEditor(null,draft);})
            .setPositiveButton(tr("Salvar"),null).create();
        dialog.show();styleTaskDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            draft.title=title.getText().toString();if(!draft.validTitle()){title.setError(updateText("Informe um título.","Enter a title."));return;}
            try{database.create(MobileData.TASK,draft.fields());}catch(RuntimeException ex){title.setError(updateText("Não foi possível salvar. Tente novamente.","Could not save. Try again."));return;}
            if(goalDetailId==null){resetUnifiedPlanningFilters();compactSections.expand(goal==null?"plan:loose":"plan:"+goal.id);
                if(draft.due!=null)calendarMonth=java.time.YearMonth.from(draft.due);}
            dialog.dismiss();refreshKeepScroll();kickSync();
        });
        title.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private String dateLabel(String date){return date.isEmpty()?"Sem prazo":LocalDate.parse(date).format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT));}
    private void resetGoalFilters(){goalQuery="";goalCategory="";showArchived=false;goalListLimit=40;}
    private TextView goalMenu(MobileData.Entity e){
        boolean archived=MobilePlanning.archived(e);
        TextView menu=action("⋯",false,()->{});menu.setTextSize(23);menu.setPadding(0,0,0,0);menu.setBackground(ripple(Color.TRANSPARENT,9,0));
        menu.setContentDescription(updateText("Opções: ","Options: ")+e.field("name"));
        menu.setOnClickListener(v->{android.widget.PopupMenu popup=new android.widget.PopupMenu(this,menu);
            if(goalDetailId==null)popup.getMenu().add(0,4,0,updateText("Detalhes","Details"));popup.getMenu().add(0,1,1,tr("Editar"));popup.getMenu().add(0,2,2,archived?updateText("Reativar","Restore"):tr("Arquivar"));popup.getMenu().add(0,3,2,tr("Excluir"));
            popup.setOnMenuItemClickListener(item->{if(item.getItemId()==1)editor(true,e);else if(item.getItemId()==2)toggleGoalArchive(e,!archived);else if(item.getItemId()==3)deleteRecord(e);else if(item.getItemId()==4)openGoalDetails(e.id);return true;});popup.show();});return menu;
    }
    private void openGoalDetails(String id){
        goalListScroll=scroll.getScrollY();goalDetailId=id;goalDetailTab=0;goalDetailReference=stats.today;goalDetailTaskLimit=40;goalDetailSessionLimit=20;
        showGoals=true;render();scroll.scrollTo(0,0);
    }
    private void closeGoalDetails(){goalDetailId=null;goalDetailTab=0;showGoals=true;render();scroll.post(()->scroll.scrollTo(0,goalListScroll));}
    private void goalDetailPage(int tab){goalDetailTab=tab;render();scroll.scrollTo(0,0);}
    private void goalBack(){if(goalDetailTab!=0)goalDetailPage(0);else closeGoalDetails();}
    private void goalDetails(){
        MobileData.Entity goal=null;for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type)&&e.id.equals(goalDetailId)){goal=e;break;}
        if(goal==null){content.addView(text(updateText("O objetivo foi removido ou não está disponível.","The goal has been removed or is unavailable."),14,palette.muted,false));spacer(content,12);content.addView(action(tr("Voltar"),false,this::closeGoalDetails));return;}
        MobileGoalDetails details=new MobileGoalDetails(goal,records,MobileHistory.sessions(records),stats.today,ZoneId.systemDefault());
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back=action(goalDetailTab==0?updateText("‹ Planejar","‹ Plan"):updateText("‹ Resumo do objetivo","‹ Goal summary"),false,this::goalBack);
        back.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);back.setTextColor(palette.muted);back.setBackground(ripple(Color.TRANSPARENT,8,0));back.setPadding(0,0,0,0);top.addView(back,new LinearLayout.LayoutParams(0,-2,1));
        if(goalDetailTab==0)top.addView(goalMenu(goal),new LinearLayout.LayoutParams(dp(48),dp(48)));content.addView(top);
        if(goalDetailTab!=0){
            content.addView(text(goalDetailTab==1?updateText("Tarefas vinculadas","Linked tasks"):updateText("Histórico do objetivo","Goal history"),22,palette.text,true));
            content.addView(text(goal.field("name"),13,palette.muted,false));spacer(content,MobileDesign.GAP_LG);
            if(goalDetailTab==1)goalDetailTasks(details);else goalDetailHistory(details);return;
        }
        content.addView(categoryRow(goal.field("category"),categoryLabel(goal.field("category"))+(MobilePlanning.archived(goal)?" · "+updateText("Arquivado","Archived"):""),13));spacer(content,6);
        content.addView(text(goal.field("name"),24,palette.text,true));
        if(!goal.field("description").isEmpty()){TextView desc=text(goal.field("description"),14,palette.muted,false);desc.setMaxLines(3);desc.setEllipsize(android.text.TextUtils.TruncateAt.END);desc.setOnClickListener(v->{LinearLayout form=dialogFields();form.addView(text(details.goal.field("description"),15,palette.text,false));analyticsDialog(updateText("Descrição","Description"),form);});desc.setFocusable(true);desc.setContentDescription(updateText("Ver descrição completa","View full description"));spacer(content,6);content.addView(desc);}
        spacer(content,MobileDesign.GAP_LG);goalDetailOverview(details);
    }
    private void goalDetailOverview(MobileGoalDetails details){
        MobileHistory.GoalProgress p=details.current;LinearLayout card=card();
        card.addView(text(updateText("Meta do período","Period target"),18,palette.text,true));spacer(card,6);
        if(p==null)card.addView(text(updateText("Sem meta vigente","No current target"),14,palette.muted,false));
        else{
            MobileGoalDetails.Revision revision=details.revisionAt(details.today);
            card.addView(text(tr(MobilePlanning.periodLabel(revision.period))+" · "+analyticsDates(p.from,p.until),12,palette.muted,false));spacer(card,12);
            LinearLayout metrics=new LinearLayout(this);metrics.setGravity(Gravity.BOTTOM);
            LinearLayout count=column();count.addView(metricValue(p.count+" / "+p.target,32),new LinearLayout.LayoutParams(-1,-2));count.addView(text("Pomodoros",13,palette.muted,false));metrics.addView(count,new LinearLayout.LayoutParams(0,-2,1.3f));
            LinearLayout time=column();time.addView(metricValue(duration(p.minutes),25),new LinearLayout.LayoutParams(-1,-2));time.addView(text(updateText("Tempo investido","Focus time"),13,palette.muted,false));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(10));metrics.addView(time,lp);card.addView(metrics);
            spacer(card,12);progressBar(card,p.count,p.target);spacer(card,6);
            card.addView(text(p.count>=p.target?updateText("Meta atingida","Target achieved"):updateText("Faltam ","Remaining: ")+(p.target-p.count)+" pomodoros",13,p.count>=p.target?(light?0xff197047:0xff80dca6):palette.muted,true));
        }
        if(!MobilePlanning.archived(details.goal)&&activeFocus==null&&freeFocus==null){spacer(card,12);card.addView(action(updateText("Abrir foco","Open focus"),true,()->openGoalFocus(details.goal.id)));}
        addCard(card);
        LinearLayout links=card();
        links.addView(ui.detailRow(updateText("Tarefas vinculadas","Linked tasks"),details.doneTasks+"/"+details.tasks.size(),resourceId("drawable","ff_tasks"),palette.text,()->goalDetailPage(1)));
        analyticsDivider(links);
        links.addView(ui.detailRow(updateText("Sessões e metas anteriores","Sessions and past targets"),"",resourceId("drawable","ff_history"),palette.muted,()->goalDetailPage(2)));
        addCard(links);
    }
    private void goalDetailTasks(MobileGoalDetails details){
        LinearLayout summary=card();
        summary.addView(text(details.doneTasks+" / "+details.tasks.size()+updateText(" concluídas"," completed"),15,palette.text,true));spacer(summary,8);progressBar(summary,details.doneTasks,details.tasks.size());
        if(!MobilePlanning.archived(details.goal)){spacer(summary,12);summary.addView(action(tr("+ Nova tarefa"),true,()->quickTask(details.goal)));}
        addCard(summary);
        if(details.tasks.isEmpty()){content.addView(text(updateText("Nenhuma tarefa vinculada.","No linked tasks."),14,palette.muted,false));return;}
        int remaining=goalDetailTaskLimit;
        for(Map.Entry<MobileTaskGroups.Group,List<MobileData.Entity>> part:MobileTaskGroups.partition(details.tasks,details.today).entrySet()){
            if(remaining<=0)break;
            TextView title=text(taskGroupLabel(part.getKey())+" · "+part.getValue().size(),14,palette.muted,true);title.setPadding(dp(4),0,0,dp(8));content.addView(title);
            LinearLayout group=card();group.setPadding(dp(4),dp(2),dp(4),dp(2));int shown=Math.min(remaining,part.getValue().size());
            for(int i=0;i<shown;i++){if(i>0)analyticsDivider(group);group.addView(taskCompactRow(part.getValue().get(i),details.today));}
            remaining-=shown;addCard(group);
        }
        if(details.tasks.size()>goalDetailTaskLimit)content.addView(action(updateText("Mostrar mais tarefas","Show more tasks"),false,()->{goalDetailTaskLimit+=40;refreshKeepScroll();}));
    }
    private void goalDetailHistory(MobileGoalDetails details){
        if(goalDetailReference==null||goalDetailReference.isAfter(details.today))goalDetailReference=details.today;
        LinearLayout summary=card();summary.addView(text(updateText("Histórico de foco","Focus history"),17,palette.text,true));spacer(summary,8);
        LinearLayout totals=new LinearLayout(this);LinearLayout time=column();time.addView(metricValue(duration(details.totalMinutes),28),new LinearLayout.LayoutParams(-1,-2));time.addView(text(updateText("Foco acumulado","Total focus"),12,palette.muted,false));totals.addView(time,new LinearLayout.LayoutParams(0,-2,1.4f));
        LinearLayout sessions=column();sessions.addView(metricValue(Integer.toString(details.sessions.size()),25),new LinearLayout.LayoutParams(-1,-2));sessions.addView(text(updateText("Sessões","Sessions"),12,palette.muted,false));totals.addView(sessions,new LinearLayout.LayoutParams(0,-2,1));summary.addView(totals);spacer(summary,12);analyticsDivider(summary);
        summary.addView(ui.detailRow(updateText("Consultar meta por data","Review target by date"),"",0,palette.muted,()->goalPastPicker(details)));
        analyticsDivider(summary);summary.addView(ui.detailRow(updateText("Revisões de meta","Target revisions"),Integer.toString(details.revisions.size()),0,palette.muted,()->goalRevisionsDialog(details)));addCard(summary);
        if(details.sessions.isEmpty()){content.addView(text(updateText("Nenhuma sessão registrada.","No sessions recorded."),14,palette.muted,false));return;}
        section(updateText("Sessões recentes","Recent sessions"));
        LinearLayout list=card();list.setPadding(dp(12),dp(4),dp(12),dp(4));
        DateTimeFormatter clock=DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(uiLocale()).withZone(details.zone);
        int shown=Math.min(goalDetailSessionLimit,details.sessions.size());LocalDate previous=null;
        for(int i=0;i<shown;i++){
            MobileData.Entity e=details.sessions.get(i);LocalDate day=MobileHistory.date(e,details.zone);
            if(!day.equals(previous)){if(previous!=null)spacer(list,8);TextView label=text(goalDate(day),13,palette.muted,true);label.setPadding(0,dp(8),0,dp(4));list.addView(label);previous=day;}else analyticsDivider(list);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(8),0,dp(8));
            LinearLayout words=column();words.addView(text(e.field("taskName").isEmpty()?updateText("Sessão de foco","Focus session"):e.field("taskName"),15,palette.text,true));words.addView(text(clock.format(Instant.parse(e.field("end")))+(MobileFreeFocus.isFree(e)?" · "+updateText("Livre","Free"):""),12,palette.muted,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
            TextView length=metricValue(MobileFreeFocus.isFree(e)?MobileFreeFocus.display(MobileFreeFocus.millis(e)):duration(Long.parseLong(e.field("minutes"))),17);length.setGravity(Gravity.END);row.addView(length,new LinearLayout.LayoutParams(0,-2,.55f));list.addView(row);
        }
        addCard(list);if(shown<details.sessions.size())content.addView(action(updateText("Mostrar mais sessões","Show more sessions"),false,()->{goalDetailSessionLimit+=20;refreshKeepScroll();}));
    }
    private void goalPastPicker(MobileGoalDetails details){
        LocalDate initial=goalDetailReference==null?details.today:goalDetailReference;
        android.app.DatePickerDialog picker=new android.app.DatePickerDialog(this,(v,y,m,d)->{
            goalDetailReference=LocalDate.of(y,m+1,d);LinearLayout form=dialogFields();form.addView(text(goalDate(goalDetailReference),14,palette.muted,false));spacer(form,12);
            goalProgressBlock(form,details,goalDetailReference,true);analyticsDialog(updateText("Meta consultada","Selected target"),form);
        },initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        picker.getDatePicker().setMaxDate(details.today.plusDays(1).atStartOfDay(details.zone).toInstant().toEpochMilli()-1);picker.show();
    }
    private void goalRevisionsDialog(MobileGoalDetails details){
        LinearLayout form=dialogFields();
        for(int i=0;i<details.revisions.size();i++){if(i>0)analyticsDivider(form);MobileGoalDetails.Revision revision=details.revisions.get(i);LinearLayout row=column();row.setPadding(0,dp(10),0,dp(10));row.addView(text(revision.target+" pomodoros · "+tr(MobilePlanning.periodLabel(revision.period)),15,palette.text,true));row.addView(text(updateText("Desde ","Since ")+goalDate(revision.from),12,palette.muted,false));form.addView(row);}
        analyticsDialog(updateText("Revisões de meta","Target revisions"),form);
    }
    private void quickGoal(){
        MobileGoalDraft draft=new MobileGoalDraft(null);LinearLayout form=dialogFields();
        EditText name=taskEditorField(form,tr("Nome"),updateText("Ex.: Estudar inglês","E.g. Study English"),"",120,false);
        EditText target=taskEditorField(form,updateText("Pomodoros por período","Pomodoros per period"),"",draft.amount,3,false);target.setInputType(InputType.TYPE_CLASS_NUMBER);
        android.widget.Spinner period=dropdown(form,tr("Recorrência"),java.util.Arrays.asList(updateText("Diária","Daily"),updateText("Semanal","Weekly"),updateText("Mensal","Monthly")),1);
        Runnable capture=()->{draft.name=name.getText().toString();draft.amount=target.getText().toString();draft.period=MobilePlanning.PERIODS[Math.max(0,period.getSelectedItemPosition())];};
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(updateText("Novo objetivo","New goal")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null)
            .setNeutralButton(updateText("Mais opções","More options"),(d,w)->{capture.run();goalEditor(null,draft);}).setPositiveButton(tr("Salvar"),null).create();
        dialog.show();styleTaskDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{capture.run();if(!draft.validName()){name.setError(updateText("Informe um nome.","Enter a name."));return;}if(!draft.validTarget()){target.setError(updateText("Escolha de 1 a 200.","Choose from 1 to 200."));return;}
            try{database.create(MobileData.GOAL,draft.fields(stats.today));}catch(RuntimeException ex){name.setError(updateText("Não foi possível salvar. Tente novamente.","Could not save. Try again."));return;}
            resetUnifiedPlanningFilters();dialog.dismiss();refreshKeepScroll();kickSync();});
        name.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private void openGoalFocus(String id){
        if(activeFocus!=null||freeFocus!=null||!storageOk)return;
        setPreparedLink(id,"");prefs.edit().putBoolean("next_rest",false).apply();go(MobilePage.FOCUS);
    }
    private String goalDate(LocalDate date){return date.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(uiLocale()));}
    private void goalProgressBlock(LinearLayout c,MobileGoalDetails details,LocalDate date,boolean detailed){
        MobileHistory.GoalProgress p=date.equals(details.today)?details.current:details.progress(date);MobileGoalDetails.Revision revision=details.revisionAt(date);
        if(p==null||revision==null){c.addView(text(updateText("Sem meta registrada nesta data.","No target recorded on this date."),14,palette.muted,false));return;}
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);
        TextView value=text(p.count+" / "+p.target+" pomodoros",19,palette.text,true);r.addView(value,new LinearLayout.LayoutParams(0,-2,1));
        long percent=MobileGoalDetails.percent(p.count,p.target);r.addView(text(percent+"%",19,p.count>=p.target?(light?0xff197047:0xff80dca6):palette.accent,true));c.addView(r);spacer(c,8);
        progressBar(c,p.count,p.target);spacer(c,6);
        c.addView(text(p.count>=p.target?updateText("Meta atingida","Target achieved"):updateText("Faltam ","Remaining: ")+(p.target-p.count)+" pomodoros",13,palette.muted,false));
        if(detailed){
            spacer(c,8);c.addView(text(tr(MobilePlanning.periodLabel(revision.period))+" · "+goalDate(p.from)+" – "+goalDate(p.until.minusDays(1)),13,palette.muted,false));
            c.addView(text(updateText("Contabilizado até: ","Counted through: ")+goalDate(date),13,palette.muted,false));
            if(p.partial)c.addView(text(updateText("Meta vigente desde "+goalDate(revision.from)+".","Target effective since "+goalDate(revision.from)+"."),13,palette.muted,false));
            else if(date.isBefore(details.today))c.addView(text(updateText("Consulta histórica: apenas sessões até a data escolhida.","Historical view: sessions only through selected date."),12,palette.muted,false));
        }
    }
    private void toggleGoalArchive(MobileData.Entity e,boolean value){if(!MobileData.GOAL.equals(e.type))return;try{Map<String,String> m=new TreeMap<>(e.fields);m.put("archived",Boolean.toString(value));database.write(e.type,e.id,e.version,m);refreshKeepScroll();kickSync();}catch(RuntimeException ex){saveError();}}
    private View swipeDelete(View row,MobileData.Entity item){
        return new MobileSwipeActionRow(this,row,palette.panel,tr("Excluir"),0xffad2828,()->deleteRecord(item));
    }
    private void deleteRecord(MobileData.Entity e){boolean goal=MobileData.GOAL.equals(e.type);if(goal&&MobilePlanning.linked(records,e.id)){new AlertDialog.Builder(this).setTitle(tr("Objetivo vinculado")).setMessage("Este objetivo possui tarefas vinculadas. Arquive-o ou remova os vínculos antes de excluir.").setPositiveButton("OK",null).show();return;}new AlertDialog.Builder(this).setTitle(goal?"Excluir objetivo?":"Excluir tarefa?").setMessage("Excluir \""+e.field(goal?"name":"title")+"\"? O histórico de eventos será preservado.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Excluir"),(d,w)->{try{database.write(e.type,e.id,e.version,null);refreshKeepScroll();kickSync();}catch(RuntimeException ex){saveError();}}).show();}
    private void saveError(){Toast.makeText(this,"Não foi possível salvar. Atualize e tente novamente.",Toast.LENGTH_LONG).show();refreshKeepScroll();}
    private void createDialog(boolean goal){editor(goal,null);}
    private EditText field(LinearLayout parent,String label,String value,int max,boolean multiline){parent.addView(text(label,13,palette.muted,true));EditText e=new EditText(this);e.setTextColor(palette.text);e.setHintTextColor(palette.muted);e.setSingleLine(!multiline);if(multiline){e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMinLines(2);}e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});e.setText(value);parent.addView(e,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return e;}
    private android.widget.ArrayAdapter<String> spinnerAdapter(List<String> items){android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,items){@Override public View getView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getView(p,v,g);t.setTextColor(palette.text);return t;}@Override public View getDropDownView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getDropDownView(p,v,g);t.setTextColor(palette.text);t.setBackgroundColor(palette.panel);return t;}};adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return adapter;}
    private android.widget.Spinner dropdown(LinearLayout parent,String label,List<String> items,int selected){parent.addView(text(label,13,palette.muted,true));android.widget.Spinner s=new android.widget.Spinner(this);s.setAdapter(spinnerAdapter(items));s.setSelection(Math.max(0,selected));s.setMinimumHeight(dp(48));parent.addView(s,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return s;}

    private LinearLayout dialogFields(){LinearLayout form=column();form.setPadding(dp(20),dp(12),dp(20),dp(8));form.setBackgroundColor(palette.panel);return form;}
    private ScrollView dialogScroll(LinearLayout form){ScrollView s=new ScrollView(this);s.setFillViewport(false);s.addView(form);return s;}
    private void editor(boolean goal,MobileData.Entity old){
        if(!storageOk)return;
        if(goal)goalEditor(old);else taskEditor(old);
    }
    /** Native, themed editor with scrolling form and a fixed footer. */
    private void goalEditor(MobileData.Entity old){goalEditor(old,new MobileGoalDraft(old));}
    private void goalEditor(MobileData.Entity old,MobileGoalDraft draft){goalEditor(old,draft,false);}
    private void goalEditor(MobileData.Entity old,MobileGoalDraft draft,boolean startTemplates){
        LinearLayout form=column();form.setPadding(dp(16),dp(8),dp(16),dp(12));form.setBackgroundColor(palette.bg);form.setFocusableInTouchMode(true);
        LinearLayout info=taskEditorSection(form,updateText("Informações","Information"));
        EditText name=taskEditorField(info,tr("Nome"),updateText("Ex.: Estudar inglês","E.g. Study English"),draft.name,Math.max(120,draft.name.length()),false);
        EditText desc=taskEditorField(info,tr("Descrição (opcional)"),updateText("Descreva seu objetivo","Describe your goal"),draft.description,Math.max(2000,draft.description.length()),true);
        LinearLayout organization=taskEditorSection(form,updateText("Organização","Organization"));
        List<String> known=categoryIds();if(!known.contains(draft.category))known.add(draft.category);
        android.widget.Spinner cat=categoryDropdown(organization,"Categoria",known,known.indexOf(draft.category));cat.setBackgroundTintList(ColorStateList.valueOf(palette.muted));
        organization.addView(text(tr("Recorrência"),13,palette.muted,true));spacer(organization,6);
        TextView[] periods=new TextView[3];
        String[] periodNames={updateText("Diária","Daily"),updateText("Semanal","Weekly"),updateText("Mensal","Monthly")};
        Runnable refreshPeriod=()->{for(int i=0;i<3;i++){boolean selected=MobilePlanning.PERIODS[i].equals(draft.period);periods[i].setText(periodNames[i]);editorMode(periods[i],selected);}};
        LinearLayout periodRow=new LinearLayout(this);
        for(int i=0;i<3;i++){final int index=i;TextView v=action(periodNames[i],false,()->{draft.period=MobilePlanning.PERIODS[index];refreshPeriod.run();});v.setTextSize(13);v.setPadding(dp(3),dp(8),dp(3),dp(8));periods[i]=v;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.setMarginStart(dp(6));periodRow.addView(v,lp);}
        organization.addView(periodRow);refreshPeriod.run();

        LinearLayout focus=taskEditorSection(form,updateText("Meta de dedicação","Focus target"));
        focus.addView(text(updateText("Pomodoros por período (1 a 200)","Pomodoros per period (1–200)"),13,palette.muted,true));spacer(focus,8);
        LinearLayout stepper=new LinearLayout(this);stepper.setGravity(Gravity.CENTER_VERTICAL);
        EditText amount=new EditText(this);amount.setSingleLine(true);amount.setInputType(InputType.TYPE_CLASS_NUMBER);amount.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        amount.setText(draft.amount);amount.setTextSize(20);amount.setTextColor(palette.text);amount.setGravity(Gravity.CENTER);amount.setBackground(shape(palette.bg,12,palette.border));amount.setMinimumHeight(dp(48));amount.setContentDescription(updateText("Pomodoros por período","Pomodoros per period"));
        TextView minus=action("−",false,()->{}),plus=action("+",false,()->{});minus.setTextSize(20);plus.setTextSize(20);
        minus.setContentDescription(updateText("Diminuir pomodoros","Decrease pomodoros"));plus.setContentDescription(updateText("Aumentar pomodoros","Increase pomodoros"));
        minus.setOnClickListener(v->{draft.amount=amount.getText().toString();amount.setText(Integer.toString(draft.step(-1)));});plus.setOnClickListener(v->{draft.amount=amount.getText().toString();amount.setText(Integer.toString(draft.step(1)));});
        stepper.addView(minus,new LinearLayout.LayoutParams(dp(48),dp(48)));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(48),1);ap.setMargins(dp(8),0,dp(8),0);stepper.addView(amount,ap);stepper.addView(plus,new LinearLayout.LayoutParams(dp(48),dp(48)));focus.addView(stepper);spacer(focus,10);
        TextView estimateText=text("",16,palette.accent,true);focus.addView(estimateText);
        int sessionMinutes=duration(false);
        Runnable estimate=()->{draft.amount=amount.getText().toString();if(!draft.validTarget()){estimateText.setText(updateText("Informe uma meta válida","Enter a valid target"));return;}long mins=(long)draft.target()*sessionMinutes;estimateText.setText(updateText("Tempo estimado: ","Estimated time: ")+(mins/60)+"h "+(mins%60)+"min · "+sessionMinutes+updateText(" min por sessão"," min per session"));};
        amount.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence t,int start,int count,int after){}public void onTextChanged(CharSequence t,int start,int before,int count){estimate.run();}public void afterTextChanged(android.text.Editable t){}});
        estimate.run();
        if(old!=null){spacer(focus,8);focus.addView(text(updateText("Alterações na meta ou recorrência valem a partir de hoje. O histórico anterior é preservado.","Target or recurrence changes take effect today. Previous history is preserved."),13,palette.muted,false));}
        TextView saveModel=action(updateText("Salvar como modelo pessoal","Save as personal template"),false,()->{});form.addView(saveModel,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout layout=column();layout.setBackgroundColor(palette.bg);
        LinearLayout headerBox=new LinearLayout(this);headerBox.setGravity(Gravity.CENTER_VERTICAL);headerBox.setPadding(dp(16),dp(10),dp(12),dp(10));headerBox.setBackgroundColor(palette.panel);
        headerBox.addView(icon(resourceId("drawable","ff_goal"),24,palette.accent));
        TextView headerTitle=text(old==null?updateText("Novo objetivo","New goal"):updateText("Editar objetivo","Edit goal"),22,palette.text,true);headerTitle.setPadding(dp(10),0,dp(8),0);
        headerBox.addView(headerTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView close=action("×",false,()->{});close.setTextSize(22);close.setContentDescription(tr("Fechar"));headerBox.addView(close,new LinearLayout.LayoutParams(dp(48),-2));layout.addView(headerBox);
        LinearLayout modeRow=new LinearLayout(this);modeRow.setPadding(dp(16),dp(8),dp(16),dp(8));
        TextView formMode=action(updateText("Formulário","Form"),false,()->{});
        TextView modelMode=action(updateText("Usar modelo","Use template"),false,()->{});
        modeRow.addView(formMode,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams modelLp=new LinearLayout.LayoutParams(0,-2,1);modelLp.setMarginStart(dp(8));modeRow.addView(modelMode,modelLp);layout.addView(modeRow);
        ScrollView body=dialogScroll(form);body.setFillViewport(true);layout.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout modelHost=column();modelHost.setVisibility(View.GONE);layout.addView(modelHost,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=column();footer.setPadding(dp(16),dp(10),dp(16),dp(12));footer.setBackgroundColor(palette.panel);
        TextView error=text("",13,light?0xffad2828:0xffff8585,true);error.setVisibility(View.GONE);footer.addView(error);
        LinearLayout buttons=new LinearLayout(this);TextView cancel=action(tr("Cancelar"),false,()->{});
        TextView save=action(updateText("Salvar objetivo","Save goal"),true,()->{});
        buttons.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams saveLp=new LinearLayout.LayoutParams(0,-2,2);saveLp.setMarginStart(dp(8));buttons.addView(save,saveLp);footer.addView(buttons);layout.addView(footer);
        Runnable capture=()->{
            draft.name=name.getText().toString();draft.description=desc.getText().toString();draft.amount=amount.getText().toString();
            int categoryIndex=cat.getSelectedItemPosition();if(categoryIndex>=0&&categoryIndex<known.size())draft.category=known.get(categoryIndex);
        };
        boolean[] browsing={false};
        Runnable showForm=()->{
            android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(keyboard!=null&&modelHost.getWindowToken()!=null)keyboard.hideSoftInputFromWindow(modelHost.getWindowToken(),0);
            browsing[0]=false;modelHost.setVisibility(View.GONE);modelHost.removeAllViews();body.setVisibility(View.VISIBLE);footer.setVisibility(View.VISIBLE);
            editorMode(formMode,true);editorMode(modelMode,false);
        };
        java.util.function.Consumer<MobileTemplates.Template> useModel=t->{
            capture.run();
            Runnable apply=()->{
                draft.applyTemplate(t,isEnglishUi(),categoryCatalog()::resolve);
                if(!known.contains(draft.category)){known.add(draft.category);((android.widget.ArrayAdapter<?>)cat.getAdapter()).notifyDataSetChanged();}
                cat.setSelection(known.indexOf(draft.category));name.setText(draft.name);desc.setText(draft.description);amount.setText(draft.amount);refreshPeriod.run();estimate.run();
                name.setError(null);desc.setError(null);amount.setError(null);error.setVisibility(View.GONE);
                showForm.run();form.requestFocus();body.post(()->body.smoothScrollTo(0,0));
            };
            if(!draft.name.trim().isEmpty()||!draft.description.trim().isEmpty())
                new AlertDialog.Builder(this).setTitle(updateText("Aplicar modelo?","Apply template?")).setMessage(updateText("O nome, a descrição, a categoria, a recorrência e a meta serão substituídos.","Name, description, category, recurrence and target will be replaced."))
                    .setNegativeButton(tr("Cancelar"),null).setPositiveButton(updateText("Aplicar","Apply"),(d,w)->apply.run()).show();
            else apply.run();
        };
        formMode.setOnClickListener(v->showForm.run());
        modelMode.setOnClickListener(v->{
            if(browsing[0])return;
            capture.run();
            android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(keyboard!=null&&name.getWindowToken()!=null)keyboard.hideSoftInputFromWindow(name.getWindowToken(),0);
            browsing[0]=true;body.setVisibility(View.GONE);footer.setVisibility(View.GONE);modelHost.setVisibility(View.VISIBLE);
            editorMode(formMode,false);editorMode(modelMode,true);
            modelHost.removeAllViews();modelHost.addView(templateBrowser(true,useModel),new LinearLayout.LayoutParams(-1,-1));
        });
        saveModel.setOnClickListener(v->{
            capture.run();
            try{
                boolean added=templates(true).addGoal(draft.name,categoryCatalog().resolve(draft.category),draft.description,draft.target(),draft.period);
                Toast.makeText(this,added?updateText("Modelo pessoal salvo. Nenhum objetivo foi criado.","Personal template saved. No goal was created."):updateText("Esse modelo já existe.","This template already exists."),Toast.LENGTH_LONG).show();
            }catch(IllegalArgumentException ex){
                Toast.makeText(this,updateText("Confira o nome, a descrição e a meta de 1 a 200.","Check the name, description and target (1–200)."),Toast.LENGTH_LONG).show();
            }catch(java.io.IOException ex){
                Toast.makeText(this,updateText("Não foi possível salvar o modelo. Os modelos existentes foram preservados.","Could not save the template. Existing templates were preserved."),Toast.LENGTH_LONG).show();
            }
        });
        editorMode(formMode,true);editorMode(modelMode,false);
        final Runnable[] quit={null};
        android.app.Dialog dialog=new android.app.Dialog(this,light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar){
            @Override public void onBackPressed(){if(quit[0]!=null)quit[0].run();else super.onBackPressed();}
        };
        quit[0]=()->{
            if(browsing[0]){showForm.run();return;}
            capture.run();
            if(!draft.changed()){dialog.dismiss();return;}
            new AlertDialog.Builder(dialog.getContext()).setTitle(updateText("Descartar alterações?","Discard changes?"))
                .setMessage(updateText("As alterações que ainda não foram salvas serão perdidas.","Unsaved changes will be lost."))
                .setNegativeButton(updateText("Continuar editando","Keep editing"),null)
                .setPositiveButton(updateText("Descartar","Discard"),(d,w)->dialog.dismiss()).show();
        };
        close.setOnClickListener(v->quit[0].run());cancel.setOnClickListener(v->quit[0].run());
        save.setOnClickListener(v->{
            capture.run();error.setVisibility(View.GONE);name.setError(null);desc.setError(null);amount.setError(null);
            if(!draft.validName()){name.setError(updateText("Informe um nome de até 120 caracteres.","Enter a name of up to 120 characters."));name.requestFocus();body.post(()->body.smoothScrollTo(0,0));return;}
            if(!draft.validDescription()){desc.setError(updateText("A descrição pode ter até 2000 caracteres.","Description can contain up to 2000 characters."));desc.requestFocus();return;}
            if(!draft.validTarget()){amount.setError(updateText("Informe uma meta de 1 a 200.","Enter a target from 1 to 200."));amount.requestFocus();return;}
            Map<String,String> fields;
            try{fields=draft.fields(LocalDate.now());}catch(RuntimeException ex){error.setText(updateText("Confira os campos do objetivo.","Check the goal fields."));error.setVisibility(View.VISIBLE);return;}
            save.setEnabled(false);
            try{
                if(old==null)database.create(MobileData.GOAL,fields);else database.write(old.type,old.id,old.version,fields);
            }catch(RuntimeException ex){
                error.setText(updateText("Não foi possível salvar. Se o objetivo mudou no PC, copie o texto e reabra o editor.","Could not save. If the goal changed on the PC, copy your text and reopen the editor."));
                error.setVisibility(View.VISIBLE);save.setEnabled(true);return;
            }
            android.view.inputmethod.InputMethodManager ime=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(ime!=null)ime.hideSoftInputFromWindow(name.getWindowToken(),0);
            dialog.dismiss();
            if(old==null&&page==MobilePage.TASKS){showGoals=true;resetUnifiedPlanningFilters();}
            refreshKeepScroll();kickSync();
        });
        dialog.setContentView(layout);dialog.setCanceledOnTouchOutside(false);dialog.show();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            window.setLayout(-1,-1);window.setStatusBarColor(palette.panel);window.setNavigationBarColor(palette.panel);
            window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            if(Build.VERSION.SDK_INT>=30){
                window.setDecorFitsSystemWindows(false);window.setStatusBarColor(Color.TRANSPARENT);window.setNavigationBarColor(Color.TRANSPARENT);
                layout.setOnApplyWindowInsetsListener((view,insets)->{
                    android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                    android.graphics.Insets keyboard=insets.getInsets(WindowInsets.Type.ime());
                    view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard.bottom));return insets;
                });
                layout.requestApplyInsets();
                if(window.getInsetsController()!=null){
                    int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    window.getInsetsController().setSystemBarsAppearance(light?mask:0,mask);
                }
            }
            if(Build.VERSION.SDK_INT>=33)window.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->quit[0].run());
        }
        form.requestFocus();if(startTemplates)modelMode.performClick();
    }
    private void taskEditor(MobileData.Entity old){taskEditor(old,new MobileTaskDraft(old,page==MobilePage.TASKS?selectedDate:null));}
    private void taskEditor(MobileData.Entity old,MobileTaskDraft draft){taskEditor(old,draft,false);}
    private void taskEditor(MobileData.Entity old,MobileTaskDraft draft,boolean startTemplates){
        LinearLayout form=column();form.setPadding(dp(16),dp(8),dp(16),dp(12));form.setBackgroundColor(palette.bg);
        form.setFocusableInTouchMode(true);
        LinearLayout info=taskEditorSection(form,updateText("Informações","Information"));
        EditText name=taskEditorField(info,tr("Título"),updateText("Ex.: Revisar vocabulário","E.g. Review vocabulary"),draft.title,Math.max(120,draft.title.length()),false);
        EditText desc=taskEditorField(info,tr("Descrição (opcional)"),updateText("Adicione detalhes se precisar","Add details if needed"),draft.description,Math.max(2000,draft.description.length()),true);

        LinearLayout organization=taskEditorSection(form,updateText("Organização","Organization"));
        List<String> known=categoryIds();
        if(!known.contains(draft.category))known.add(draft.category);
        android.widget.Spinner cat=categoryDropdown(organization,"Categoria",known,known.indexOf(draft.category));
        cat.setBackgroundTintList(ColorStateList.valueOf(palette.muted));
        List<String> goalIds=new ArrayList<>(),goalNames=new ArrayList<>();
        goalIds.add("");goalNames.add(updateText("Sem objetivo","No goal"));
        for(MobileData.Entity e:MobileTaskDraft.goalOptions(records,draft.goal)){
            goalIds.add(e.id);goalNames.add(e.field("name")+(MobilePlanning.archived(e)?updateText(" (arquivado)"," (archived)"):""));
        }
        if(!goalIds.contains(draft.goal)){goalIds.add(draft.goal);goalNames.add(updateText("Objetivo indisponível","Goal unavailable"));}
        android.widget.Spinner goalChoice=dropdown(organization,tr("Objetivo (opcional)"),goalNames,goalIds.indexOf(draft.goal));
        goalChoice.setBackgroundTintList(ColorStateList.valueOf(palette.muted));

        LinearLayout planning=taskEditorSection(form,tr("Planejamento"));
        planning.addView(text(tr("Prazo (opcional)"),13,palette.muted,true));spacer(planning,6);
        TextView date=action("",false,()->{});date.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);date.setPadding(dp(12),dp(8),dp(12),dp(8));
        LinearLayout dateRow=new LinearLayout(this);dateRow.addView(date,new LinearLayout.LayoutParams(0,-2,1));
        TextView clear=action("×",false,()->{});clear.setTextSize(22);clear.setContentDescription(updateText("Remover prazo","Clear due date"));
        LinearLayout.LayoutParams clearParams=new LinearLayout.LayoutParams(dp(48),-2);clearParams.setMarginStart(dp(8));dateRow.addView(clear,clearParams);planning.addView(dateRow);
        Runnable refreshDate=()->{
            date.setText(draft.due==null?tr("Selecionar data"):draft.due.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(uiLocale())));
            date.setContentDescription(tr("Prazo (opcional)")+", "+(draft.due==null?tr("Sem prazo"):date.getText()));
            clear.setEnabled(draft.due!=null);clear.setAlpha(draft.due==null?.5f:1f);
        };
        date.setOnClickListener(v->{
            LocalDate initial=draft.due==null?LocalDate.now():draft.due;
            new android.app.DatePickerDialog(this,(picker,y,m,d)->{draft.due=LocalDate.of(y,m+1,d);refreshDate.run();},initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth()).show();
        });
        clear.setOnClickListener(v->{draft.due=null;refreshDate.run();});refreshDate.run();spacer(planning,8);
        LinearLayout quickDates=new LinearLayout(this);
        choice(quickDates,tr("Hoje"),false,()->{draft.due=LocalDate.now();refreshDate.run();});
        choice(quickDates,updateText("Amanhã","Tomorrow"),false,()->{draft.due=LocalDate.now().plusDays(1);refreshDate.run();});
        planning.addView(quickDates);spacer(planning,14);

        planning.addView(text(tr("Prioridade"),13,palette.muted,true));spacer(planning,6);
        String[] priorityLabels={updateText("Baixa","Low"),updateText("Normal","Normal"),updateText("Alta","High")};
        int[] priorityColors={light?0xff197047:0xff80dca6,light?0xff8b5b00:0xffffce77,light?0xffad2828:0xffff8585};
        TextView[] choices=new TextView[3];
        Runnable refreshPriority=()->{
            for(int i=0;i<choices.length;i++){
                boolean selected=MobilePlanning.PRIORITIES[i].equals(draft.priority);
                TextView v=choices[i];v.setSelected(selected);v.setText((selected?"✓ ":"")+priorityLabels[i]);v.setTextColor(priorityColors[i]);
                v.setBackground(ripple(selected?palette.selected:palette.bg,12,selected?priorityColors[i]:palette.border));
                v.setContentDescription(tr("Prioridade")+", "+priorityLabels[i]+(selected?updateText(", selecionada",", selected"):""));
            }
        };
        LinearLayout priorities=new LinearLayout(this);
        for(int i=0;i<choices.length;i++){
            final int index=i;TextView option=action(priorityLabels[i],false,()->{draft.priority=MobilePlanning.PRIORITIES[index];refreshPriority.run();});
            option.setPadding(dp(3),dp(8),dp(3),dp(8));option.setTextSize(13);choices[i]=option;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.setMarginStart(dp(6));priorities.addView(option,lp);
        }
        planning.addView(priorities);refreshPriority.run();
        TextView saveModel=action(updateText("Salvar como modelo pessoal","Save as personal template"),false,()->{});
        form.addView(saveModel,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout layout=column();layout.setBackgroundColor(palette.bg);
        LinearLayout headerBox=new LinearLayout(this);headerBox.setGravity(Gravity.CENTER_VERTICAL);headerBox.setPadding(dp(16),dp(10),dp(12),dp(10));headerBox.setBackgroundColor(palette.panel);
        headerBox.addView(icon(resourceId("drawable","ff_tasks"),24,palette.accent));
        TextView headerTitle=text(old==null?updateText("Nova tarefa","New task"):updateText("Editar tarefa","Edit task"),22,palette.text,true);headerTitle.setPadding(dp(10),0,dp(8),0);
        headerBox.addView(headerTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView close=action("×",false,()->{});close.setTextSize(22);close.setContentDescription(tr("Fechar"));headerBox.addView(close,new LinearLayout.LayoutParams(dp(48),-2));layout.addView(headerBox);
        LinearLayout modeRow=new LinearLayout(this);modeRow.setPadding(dp(16),dp(8),dp(16),dp(8));
        TextView formMode=action(updateText("Formulário","Form"),false,()->{});
        TextView modelMode=action(updateText("Usar modelo","Use template"),false,()->{});
        modeRow.addView(formMode,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams modelLp=new LinearLayout.LayoutParams(0,-2,1);modelLp.setMarginStart(dp(8));modeRow.addView(modelMode,modelLp);layout.addView(modeRow);
        ScrollView body=dialogScroll(form);body.setFillViewport(true);layout.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout modelHost=column();modelHost.setVisibility(View.GONE);layout.addView(modelHost,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=column();footer.setPadding(dp(16),dp(10),dp(16),dp(12));footer.setBackgroundColor(palette.panel);
        TextView error=text("",13,light?0xffad2828:0xffff8585,true);error.setVisibility(View.GONE);footer.addView(error);
        LinearLayout buttons=new LinearLayout(this);TextView cancel=action(tr("Cancelar"),false,()->{});
        TextView save=action(updateText("Salvar tarefa","Save task"),true,()->{});
        buttons.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams saveLp=new LinearLayout.LayoutParams(0,-2,2);saveLp.setMarginStart(dp(8));buttons.addView(save,saveLp);footer.addView(buttons);layout.addView(footer);
        Runnable capture=()->{
            draft.title=name.getText().toString();draft.description=desc.getText().toString();
            int categoryIndex=cat.getSelectedItemPosition(),goalIndex=goalChoice.getSelectedItemPosition();
            if(categoryIndex>=0&&categoryIndex<known.size())draft.category=known.get(categoryIndex);
            if(goalIndex>=0&&goalIndex<goalIds.size())draft.goal=goalIds.get(goalIndex);
        };
        boolean[] browsing={false};
        Runnable showForm=()->{
            android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(keyboard!=null&&modelHost.getWindowToken()!=null)keyboard.hideSoftInputFromWindow(modelHost.getWindowToken(),0);
            browsing[0]=false;modelHost.setVisibility(View.GONE);modelHost.removeAllViews();body.setVisibility(View.VISIBLE);footer.setVisibility(View.VISIBLE);
            editorMode(formMode,true);editorMode(modelMode,false);
        };
        java.util.function.Consumer<MobileTemplates.Template> useModel=t->{
            capture.run();
            Runnable apply=()->{
                draft.applyTemplate(t,isEnglishUi(),categoryCatalog()::resolve);
                if(!known.contains(draft.category)){known.add(draft.category);((android.widget.ArrayAdapter<?>)cat.getAdapter()).notifyDataSetChanged();}
                cat.setSelection(known.indexOf(draft.category));name.setText(draft.title);desc.setText(draft.description);refreshPriority.run();
                name.setError(null);desc.setError(null);error.setVisibility(View.GONE);
                showForm.run();form.requestFocus();body.post(()->body.smoothScrollTo(0,0));
            };
            if(!draft.title.trim().isEmpty()||!draft.description.trim().isEmpty())
                new AlertDialog.Builder(this).setTitle(updateText("Aplicar modelo?","Apply template?")).setMessage(updateText("O título, a descrição, a categoria e a prioridade serão substituídos. O prazo e o objetivo serão mantidos.","Title, description, category and priority will be replaced. Due date and goal will be kept."))
                    .setNegativeButton(tr("Cancelar"),null).setPositiveButton(updateText("Aplicar","Apply"),(d,w)->apply.run()).show();
            else apply.run();
        };
        formMode.setOnClickListener(v->showForm.run());
        modelMode.setOnClickListener(v->{
            if(browsing[0])return;
            capture.run();
            android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(keyboard!=null&&name.getWindowToken()!=null)keyboard.hideSoftInputFromWindow(name.getWindowToken(),0);
            browsing[0]=true;body.setVisibility(View.GONE);footer.setVisibility(View.GONE);modelHost.setVisibility(View.VISIBLE);
            editorMode(formMode,false);editorMode(modelMode,true);
            modelHost.removeAllViews();modelHost.addView(templateBrowser(false,useModel),new LinearLayout.LayoutParams(-1,-1));
        });
        saveModel.setOnClickListener(v->{
            capture.run();
            try{
                boolean added=taskTemplates().add(draft.title,categoryCatalog().resolve(draft.category),draft.description,draft.priority);
                Toast.makeText(this,added?updateText("Modelo pessoal salvo. Nenhuma tarefa foi criada.","Personal template saved. No task was created."):updateText("Esse modelo já existe.","This template already exists."),Toast.LENGTH_LONG).show();
            }catch(IllegalArgumentException ex){
                Toast.makeText(this,updateText("Informe um título de até 120 caracteres e uma descrição de até 2000.","Enter a title of up to 120 characters and a description of up to 2000."),Toast.LENGTH_LONG).show();
            }catch(java.io.IOException ex){
                Toast.makeText(this,updateText("Não foi possível salvar o modelo. Os modelos existentes foram preservados.","Could not save the template. Existing templates were preserved."),Toast.LENGTH_LONG).show();
            }
        });
        editorMode(formMode,true);editorMode(modelMode,false);
        final Runnable[] quit={null};
        android.app.Dialog dialog=new android.app.Dialog(this,light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar){
            @Override public void onBackPressed(){if(quit[0]!=null)quit[0].run();else super.onBackPressed();}
        };
        quit[0]=()->{
            if(browsing[0]){showForm.run();return;}
            capture.run();
            if(!draft.changed()){dialog.dismiss();return;}
            new AlertDialog.Builder(dialog.getContext()).setTitle(updateText("Descartar alterações?","Discard changes?"))
                .setMessage(updateText("As alterações que ainda não foram salvas serão perdidas.","Unsaved changes will be lost."))
                .setNegativeButton(updateText("Continuar editando","Keep editing"),null)
                .setPositiveButton(updateText("Descartar","Discard"),(d,w)->dialog.dismiss()).show();
        };
        close.setOnClickListener(v->quit[0].run());cancel.setOnClickListener(v->quit[0].run());
        save.setOnClickListener(v->{
            capture.run();error.setVisibility(View.GONE);name.setError(null);desc.setError(null);
            if(!draft.validTitle()){name.setError(updateText("Informe um título de até 120 caracteres.","Enter a title of up to 120 characters."));name.requestFocus();body.post(()->body.smoothScrollTo(0,0));return;}
            if(!draft.validDescription()){desc.setError(updateText("A descrição pode ter até 2000 caracteres.","Description can contain up to 2000 characters."));desc.requestFocus();return;}
            Map<String,String> fields;
            try{fields=draft.fields();}catch(RuntimeException ex){error.setText(updateText("Confira os campos da tarefa.","Check the task fields."));error.setVisibility(View.VISIBLE);return;}
            save.setEnabled(false);
            try{
                if(old==null)database.create(MobileData.TASK,fields);else database.write(old.type,old.id,old.version,fields);
            }catch(RuntimeException ex){
                error.setText(updateText("Não foi possível salvar. Se a tarefa mudou no PC, copie o texto e reabra o editor.","Could not save. If the task changed on the PC, copy your text and reopen the editor."));
                error.setVisibility(View.VISIBLE);save.setEnabled(true);return;
            }
            android.view.inputmethod.InputMethodManager ime=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(ime!=null)ime.hideSoftInputFromWindow(name.getWindowToken(),0);
            dialog.dismiss();
            if(old==null&&page==MobilePage.TASKS&&goalDetailId==null){resetUnifiedPlanningFilters();compactSections.expand(draft.goal.isEmpty()?"plan:loose":"plan:"+draft.goal);showGoals=false;if(draft.due!=null)calendarMonth=java.time.YearMonth.from(draft.due);}
            refreshKeepScroll();kickSync();
        });
        dialog.setContentView(layout);dialog.setCanceledOnTouchOutside(false);dialog.show();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            window.setLayout(-1,-1);window.setStatusBarColor(palette.panel);window.setNavigationBarColor(palette.panel);
            window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            if(Build.VERSION.SDK_INT>=30){
                window.setDecorFitsSystemWindows(false);window.setStatusBarColor(Color.TRANSPARENT);window.setNavigationBarColor(Color.TRANSPARENT);
                layout.setOnApplyWindowInsetsListener((view,insets)->{
                    android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                    android.graphics.Insets keyboard=insets.getInsets(WindowInsets.Type.ime());
                    view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard.bottom));return insets;
                });
                layout.requestApplyInsets();
                if(window.getInsetsController()!=null){
                    int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    window.getInsetsController().setSystemBarsAppearance(light?mask:0,mask);
                }
            }
            if(Build.VERSION.SDK_INT>=33)window.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->quit[0].run());
        }
        form.requestFocus();if(startTemplates)modelMode.performClick();
    }
    private MobileTemplates taskTemplates(){
        return templates(false);
    }
    private MobileTemplates templates(boolean goals){
        return new MobileTemplates(new java.io.File(getFilesDir(),goals?"goal-models.properties":"task-models.properties").toPath(),goals);
    }
    private void editorMode(TextView button,boolean selected){
        button.setSelected(selected);button.setTextColor(selected?palette.accent:palette.text);
        button.setBackground(ripple(selected?palette.selected:palette.bg,12,selected?palette.accent:palette.border));
    }
    private LinearLayout templateBrowser(boolean goals,java.util.function.Consumer<MobileTemplates.Template> useModel){
        LinearLayout panel=column();panel.setPadding(dp(16),0,dp(16),dp(10));panel.setFocusableInTouchMode(true);
        List<MobileTemplates.Template> personal=new ArrayList<>();
        TextView warning=text("",13,light?0xffad2828:0xffff8585,true);warning.setVisibility(View.GONE);
        try{personal.addAll(templates(goals).load());}catch(java.io.IOException ex){warning.setText(updateText("Não foi possível ler os modelos pessoais; os modelos prontos continuam disponíveis.","Personal templates could not be read; built-in templates are still available."));warning.setVisibility(View.VISIBLE);}
        panel.addView(warning);
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(palette.text);search.setHintTextColor(palette.muted);
        search.setHint(updateText("Buscar modelos...","Search templates..."));search.setContentDescription(updateText("Buscar modelos","Search templates"));
        search.setBackground(shape(palette.panel,12,palette.border));search.setPadding(dp(12),dp(10),dp(12),dp(10));search.setMinimumHeight(dp(48));search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(160)});
        panel.addView(search,new LinearLayout.LayoutParams(-1,-2));spacer(panel,8);
        boolean[] onlyPersonal={false};int[] limit={20};
        LinearLayout sourceRow=new LinearLayout(this);
        TextView all=action(updateText("Todos os modelos","All templates"),false,()->{}),mine=action(updateText("Meus modelos","My templates"),false,()->{});
        sourceRow.addView(all,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);mp.setMarginStart(dp(8));sourceRow.addView(mine,mp);panel.addView(sourceRow);spacer(panel,10);
        List<String> categories=new ArrayList<>();categories.add("Todas as categorias");
        java.util.Set<String> ids=new java.util.LinkedHashSet<>();
        for(MobileTemplates.Template t:MobileTemplates.builtins(goals))ids.add(categoryCatalog().resolve(t.category));
        for(MobileTemplates.Template t:personal)ids.add(categoryCatalog().resolve(t.category));
        List<String> sorted=new ArrayList<>(ids);sorted.sort(java.util.Comparator.comparing(id->MobilePlanning.normalize(categoryLabel(id))));categories.addAll(sorted);
        android.widget.Spinner cat=categoryDropdown(panel,"Categoria",categories,0);
        TextView count=text("",14,palette.muted,true);panel.addView(count);spacer(panel,8);
        LinearLayout rows=column();ScrollView result=dialogScroll(rows);result.setFillViewport(true);panel.addView(result,new LinearLayout.LayoutParams(-1,0,1));
        final Runnable[] render={null};
        render[0]=()->{
            int position=cat.getSelectedItemPosition();String category=position<=0?"":categories.get(position);
            List<MobileTemplates.Template> found=MobileTemplates.search(personal,onlyPersonal[0],category,search.getText().toString(),categoryCatalog()::resolve,this::categoryLabel,goals);
            editorMode(all,!onlyPersonal[0]);editorMode(mine,onlyPersonal[0]);
            count.setText(found.size()+updateText(found.size()==1?" modelo encontrado":" modelos encontrados",found.size()==1?" template found":" templates found"));
            rows.removeAllViews();
            if(found.isEmpty()){rows.addView(text(updateText("Nenhum modelo encontrado. Altere os filtros ou salve um modelo no formulário.","No templates found. Change filters or save a template from the form."),14,palette.muted,false));return;}
            int shown=Math.min(found.size(),limit[0]);
            for(int i=0;i<shown;i++){
                MobileTemplates.Template t=found.get(i);
                LinearLayout c=card();c.addView(categoryRow(t.category,categoryLabel(t.category)+(t.personal?updateText(" · Pessoal"," · Personal"):""),13));spacer(c,8);
                c.addView(text(t.title(isEnglishUi()),17,palette.text,true));spacer(c,4);if(goals){c.addView(text(t.target+updateText(" pomodoros · "," pomodoros · ")+tr(MobilePlanning.periodLabel(t.period)),13,palette.accent,true));spacer(c,5);}
                if(!t.description(isEnglishUi()).isEmpty()){TextView description=text(t.description(isEnglishUi()),14,palette.muted,false);description.setMaxLines(3);description.setEllipsize(android.text.TextUtils.TruncateAt.END);c.addView(description);spacer(c,8);}
                LinearLayout actions=new LinearLayout(this);TextView use=action(updateText("Usar modelo","Use template"),true,()->useModel.accept(t));actions.addView(use,new LinearLayout.LayoutParams(0,-2,2));
                if(t.personal){
                    TextView delete=action(tr("Excluir"),false,()->new AlertDialog.Builder(this).setTitle(updateText("Excluir modelo pessoal?","Delete personal template?")).setMessage(t.title)
                        .setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Excluir"),(d,w)->{
                            try{templates(goals).remove(t.id);personal.removeIf(x->x.id.equals(t.id));render[0].run();}
                            catch(java.io.IOException ex){Toast.makeText(this,updateText("Não foi possível excluir o modelo.","Could not delete template."),Toast.LENGTH_LONG).show();}
                        }).show());
                    LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(0,-2,1);dp.setMarginStart(dp(8));actions.addView(delete,dp);
                }
                c.addView(actions);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);rows.addView(c,lp);
            }
            if(shown<found.size())rows.addView(action(updateText("Mostrar mais modelos","Show more templates"),false,()->{int y=result.getScrollY();limit[0]+=20;render[0].run();result.post(()->result.scrollTo(0,y));}));
        };
        Runnable reset=()->{limit[0]=20;render[0].run();result.scrollTo(0,0);};
        all.setOnClickListener(v->{onlyPersonal[0]=false;reset.run();});mine.setOnClickListener(v->{onlyPersonal[0]=true;reset.run();});
        cat.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
            public void onItemSelected(android.widget.AdapterView<?> parent,View v,int position,long id){reset.run();}
        });
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){reset.run();}
            public void afterTextChanged(android.text.Editable t){}
        });
        render[0].run();panel.requestFocus();return panel;
    }
    private LinearLayout taskEditorSection(LinearLayout form,String title){
        LinearLayout section=card();section.addView(text(title,16,palette.text,true));spacer(section,12);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);form.addView(section,lp);return section;
    }
    private EditText taskEditorField(LinearLayout parent,String label,String hint,String value,int limit,boolean multiline){
        parent.addView(text(label,13,palette.muted,true));spacer(parent,6);
        EditText input=new EditText(this);input.setTextSize(15);input.setTextColor(palette.text);input.setHintTextColor(palette.muted);
        input.setSingleLine(!multiline);input.setInputType(InputType.TYPE_CLASS_TEXT|(multiline?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0)|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setGravity(multiline?Gravity.TOP|Gravity.START:Gravity.CENTER_VERTICAL|Gravity.START);
        if(multiline){input.setMinLines(3);input.setMaxLines(6);}
        input.setMinimumHeight(dp(48));input.setPadding(dp(12),dp(10),dp(12),dp(10));
        input.setBackground(shape(palette.bg,12,palette.border));
        input.setOnFocusChangeListener((v,focused)->input.setBackground(shape(palette.bg,12,focused?palette.accent:palette.border)));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});input.setHint(hint);input.setText(value);
        input.setContentDescription(label);parent.addView(input,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return input;
    }
    private void setPreparedLink(String goal,String task){
        preparedGoal=goal;preparedTask=task;prefs.edit().putString("focus.prepared.goal",goal).putString("focus.prepared.task",task).apply();
    }
    private int plannedMinutes(boolean rest){return MobileFocusPlan.effectiveMinutes(rest,rest?restOverride:focusOverride,duration(rest));}
    private void setPlannedMinutes(boolean rest,int value){if(rest)restOverride=value;else focusOverride=value;}
    private MobileFocusPlan.Display focusDisplay(){boolean rest=prepareRest();return new MobileFocusPlan.Display(activeFocus,rest,activeFocus==null?plannedMinutes(rest):activeFocus.minutes,MobileTime.now(this));}
    private String focusStatus(MobileFocusPlan.Display d){
        switch(d.state){
            case READY:return updateText("PRONTO","READY");
            case WAITING:return updateText("AGUARDANDO CONCLUSÃO","WAITING FOR COMPLETION");
            case PAUSED:return updateText("PAUSADO","PAUSED");
            default:return d.rest?updateText("DESCANSANDO","ON BREAK"):updateText("EM FOCO","FOCUSING");
        }
    }
    private void updateDashboardFocus(){
        if(dashboardLive==null)return;if(activeFocus==null&&freeFocus!=null){dashboardLive.setText(MobileFreeFocus.display(freeFocus.elapsedAt(Instant.now())));return;}if(activeFocus==null)return;
        MobileFocusPlan.Display d=focusDisplay();dashboardLive.setText(MobileFocus.display(d.remaining));dashboardLive.setContentDescription(focusStatus(d)+", "+MobileFocus.display(d.remaining));
    }
    private void updateDial(){
        if(focusDial==null)return;
        if(activeFocus==null&&(prepareFree()||freeFocus!=null)){long ms=freeFocus==null?0:freeFocus.elapsedAt(Instant.now());focusDial.updateFree(ms,freeFocus==null?updateText("PRONTO","READY"):freeFocus.running?updateText("EM FOCO","FOCUSING"):updateText("PAUSADO","PAUSED"),freeFocus!=null&&freeFocus.running);if(focusToggle!=null)focusToggle.setText(freeFocus.running?updateText("Pausar","Pause"):updateText("Continuar","Resume"));return;}
        MobileFocusPlan.Display d=focusDisplay();focusDial.update(d.remaining,d.total,focusStatus(d));
        if(focusToggle!=null){
            focusToggle.setText(d.state==MobileFocusPlan.State.WAITING?updateText("Aguardando conclusão","Waiting for completion"):d.state==MobileFocusPlan.State.PAUSED?updateText("Continuar","Resume"):updateText("Pausar","Pause"));
            for(TextView control:new TextView[]{focusToggle,focusReset,focusCancel})if(control!=null){control.setEnabled(d.controlsEnabled());control.setAlpha(d.controlsEnabled()?1f:.45f);}
        }
    }
    /** Ask only within Foco, once per successfully completed linked interval. */
    private MobileTaskCompletion.Offer pendingTaskCompletion(){
        if(!storageOk||activeFocus!=null||freeFocus!=null||localMaintenance||SNAPSHOT_BUSY.get())return null;
        try{
            MobileTaskCompletion.Offer offer=database.focusTaskOffer();
            return offer!=null&&!offer.sessionId.equals(prefs.getString("focus.task.answer",""))?offer:null;
        }catch(RuntimeException error){android.util.Log.e("FocusFlow","Task completion unavailable",error);return null;}
    }
    private LinearLayout focusTaskQuestion(MobileTaskCompletion.Offer offer){
        LinearLayout question=card();question.addView(text(updateText("Pomodoro concluído","Pomodoro completed"),13,palette.accent,true));spacer(question,6);
        question.addView(text(updateText("Terminou a tarefa?","Did you finish the task?"),20,palette.text,true));spacer(question,5);
        question.addView(text(offer.title,15,palette.muted,false));spacer(question,12);
        question.addView(action(updateText("Concluir tarefa","Complete task"),true,()->answerFocusTask(offer,true)));spacer(question,8);
        question.addView(action(updateText("Mais pomodoros","More pomodoros"),false,()->answerFocusTask(offer,false)));return question;
    }
    private void answerFocusTask(MobileTaskCompletion.Offer expected,boolean complete){
        if(page!=MobilePage.FOCUS||activeFocus!=null||localMaintenance||SNAPSHOT_BUSY.get())return;
        MobileTaskCompletion.Offer current=pendingTaskCompletion();
        if(current==null||!current.matches(expected.sessionId,expected.taskId)){refreshKeepScroll();return;}
        try{
            if(complete){
                if(!database.completeFocusTask(expected.sessionId,expected.taskId)){refreshKeepScroll();return;}
                if(preparedTask.equals(expected.taskId))setPreparedLink(preparedGoal,"");
                Toast.makeText(this,updateText("Tarefa concluída","Task completed"),Toast.LENGTH_SHORT).show();kickSync();
            }else{
                for(MobileData.Entity task:records)if(MobileData.TASK.equals(task.type)&&expected.taskId.equals(task.id)&&MobilePlanningCalendar.focusEligible(task,records)){
                    setPreparedLink(task.field("goal"),task.id);break;
                }
            }
            prefs.edit().putString("focus.task.answer",expected.sessionId).apply();
            refreshKeepScroll();
        }catch(RuntimeException ex){saveError();}
    }
    private void focus(){
        if(!storageOk){storageError();return;}
        MobileTaskCompletion.Offer completion=pendingTaskCompletion();
        boolean rest=activeFocus==null?prepareRest():activeFocus.rest();boolean free=activeFocus==null&&(freeFocus!=null||prepareFree());if(free)rest=false;
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        if(activeFocus==null&&freeFocus==null){
            LinearLayout modes=ui.segments(new String[]{updateText("Foco","Focus"),updateText("Livre","Free"),updateText("Descanso","Break")},free?1:rest?2:0,isEnglishUi(),index->{
                if(activeFocus==null&&freeFocus==null){prefs.edit().putBoolean("focus.free.mode",index==1).putBoolean("next_rest",index==2).apply();refreshKeepScroll();}
            });
            top.addView(modes,new LinearLayout.LayoutParams(0,-2,1));
        }else{
            top.addView(text(free?updateText("Livre","Free"):rest?updateText("Descanso","Break"):updateText("Foco","Focus"),16,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        }
        ImageView gear=icon(resourceId("drawable","ff_focus_gear"),24,palette.text);
        gear.setPadding(dp(12),dp(12),dp(12),dp(12));gear.setBackground(ripple(palette.bar,MobileDesign.CONTROL_RADIUS,0));
        gear.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);gear.setContentDescription(updateText("Ajustar duração do temporizador","Adjust timer duration"));
        gear.setFocusable(true);gear.setOnClickListener(v->focusDurations());
        LinearLayout.LayoutParams gearLp=new LinearLayout.LayoutParams(dp(48),dp(48));gearLp.setMarginStart(dp(8));if(!free)top.addView(gear,gearLp);

        focusDial=new FocusDial(this,palette);
        LinearLayout lower=column();
        MobileFocusPlan plan=new MobileFocusPlan(records,preparedGoal,preparedTask);
        if(freeFocus!=null&&activeFocus==null){
            MobileFreeFocus f=freeFocus;focusToggle=ui.button("",true,()->changeFree(f.id,false,false));lower.addView(focusToggle);spacer(lower,8);
            lower.addView(ui.button(updateText("Finalizar","Finish"),true,()->changeFree(f.id,true,true)));spacer(lower,8);
            lower.addView(ui.button(updateText("Descartar","Discard"),false,()->new AlertDialog.Builder(this).setTitle(updateText("Descartar sessão livre?","Discard free session?")).setNegativeButton(tr("Voltar"),null).setPositiveButton(updateText("Descartar","Discard"),(d,w)->changeFree(f.id,true,false)).show()));
        }else if(activeFocus==null){
            if(completion!=null){lower.addView(focusTaskQuestion(completion));spacer(lower,12);}
            final boolean startRest=rest;TextView start=ui.button(free?updateText("Iniciar sessão livre","Start free session"):rest?updateText("Iniciar descanso","Start break"):updateText("Iniciar foco","Start focus"),true,()->{if(free)startFree();else startPreparedFocus(startRest);});
            boolean allowed=rest||(plan.valid()&&completion==null);start.setEnabled(allowed);start.setAlpha(allowed?1f:.5f);lower.addView(start,new LinearLayout.LayoutParams(-1,-2));
        }else{
            MobileFocus f=activeFocus;
            focusToggle=ui.button("",true,()->toggleActiveFocus(f.interval));lower.addView(focusToggle,new LinearLayout.LayoutParams(-1,-2));spacer(lower,8);
            LinearLayout controls=new LinearLayout(this);
            focusReset=ui.button(updateText("Reiniciar","Reset"),false,()->endFocusDialog(f.interval,true));controls.addView(focusReset,new LinearLayout.LayoutParams(0,-2,1));
            focusCancel=ui.button(updateText("Cancelar","Cancel"),false,()->endFocusDialog(f.interval,false));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(8));controls.addView(focusCancel,lp);lower.addView(controls);
        }
        if(activeFocus!=null&&freeFocus!=null){spacer(lower,8);lower.addView(text(updateText("Sessão livre pausada enquanto há outro intervalo ativo.","Free session paused while another interval is active."),12,palette.muted,false));}
        if(!rest){spacer(lower,12);lower.addView(focusLinkRow(plan),new LinearLayout.LayoutParams(-1,-2));}
        // Let the viewport expand the workspace and center the ring itself whenever
        // the header and all required controls fit. Shorter screens can scroll.
        MobileFocusWorkspace workspace=new MobileFocusWorkspace(this,top,focusDial,lower);
        content.addView(workspace,new LinearLayout.LayoutParams(-1,-2,1));
        updateDial();companion();
    }
    private LinearLayout focusLinkRow(MobileFocusPlan plan){
        boolean editable=activeFocus==null&&freeFocus==null;
        String task=editable?(plan.task==null?"":plan.task.field("title")):activeFocus!=null?activeFocus.taskName:freeFocus.taskName;
        String goal=editable?(plan.goal==null?"":plan.goal.field("name")):activeFocus!=null?activeFocus.goalName:freeFocus.goalName;
        boolean invalid=editable&&!plan.valid();
        boolean selected=!task.isEmpty()||!goal.isEmpty();
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(56));
        row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setBackground(editable?ripple(palette.panel,MobileDesign.CONTROL_RADIUS,invalid?palette.accent:palette.border):shape(palette.panel,MobileDesign.CONTROL_RADIUS,0));
        LinearLayout glyph=column();glyph.setGravity(Gravity.CENTER);glyph.setBackground(shape(palette.bar,12,0));glyph.addView(icon(resourceId("drawable",!task.isEmpty()?"ff_tasks":selected?"ff_goal":"ff_focus"),21,editable?palette.accent:palette.muted),new LinearLayout.LayoutParams(dp(21),dp(21)));row.addView(glyph,new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout words=column();LinearLayout.LayoutParams wordLp=new LinearLayout.LayoutParams(0,-2,1);wordLp.setMarginStart(dp(10));row.addView(words,wordLp);
        String name=invalid?updateText("Escolher novamente","Choose again"):!task.isEmpty()?task:!goal.isEmpty()?goal:editable?updateText("Selecionar tarefa ou objetivo","Select task or goal"):updateText("Sem tarefa ou objetivo","No task or goal");
        words.addView(text(name,15,palette.text,true));
        if(invalid)words.addView(text(updateText("Seleção indisponível","Selection unavailable"),12,palette.muted,false));
        else if(!task.isEmpty()&&!goal.isEmpty())words.addView(text(goal,12,palette.muted,false));
        else if(selected)words.addView(text(task.isEmpty()?updateText("Objetivo","Goal"):updateText("Tarefa","Task"),12,palette.muted,false));
        if(editable){
            TextView arrow=text("▾",20,palette.muted,false);arrow.setGravity(Gravity.CENTER);row.addView(arrow,new LinearLayout.LayoutParams(dp(24),-2));
            row.setFocusable(true);row.setContentDescription(name+(!task.isEmpty()&&!goal.isEmpty()?", "+goal:"")+", "+updateText("Alterar seleção","Change selection"));
            row.setOnClickListener(v->focusChooseLink());
        }
        return row;
    }
    /** An independent themed modal: scrollable content, fixed footer and no stock radio list. */
    private android.app.Dialog focusModal(String title,LinearLayout body,String first,Runnable firstAction,String second,Runnable secondAction){
        android.app.Dialog dialog=new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout shell=column();shell.setPadding(dp(18),dp(18),dp(18),dp(14));
        shell.setBackground(shape(palette.panel,24,0));
        shell.setFocusableInTouchMode(true);
        TextView heading=text(title,20,palette.text,true);shell.addView(heading);spacer(shell,14);
        ScrollView scroller=new ScrollView(this){
            @Override protected void onMeasure(int w,int h){
                int screen=getResources().getDisplayMetrics().heightPixels;
                int cap=Math.max(dp(100),Math.min(dp(440),screen-dp(210)));
                int mode=View.MeasureSpec.getMode(h);if(mode!=View.MeasureSpec.UNSPECIFIED)cap=Math.min(cap,View.MeasureSpec.getSize(h));
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));
            }
        };
        scroller.setFillViewport(false);scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(body,new ScrollView.LayoutParams(-1,-2));shell.addView(scroller,new LinearLayout.LayoutParams(-1,-2));spacer(shell,16);
        LinearLayout footer=new LinearLayout(this);
        TextView close=ui.button(first,false,()->{if(firstAction!=null)firstAction.run();else dialog.dismiss();});
        footer.addView(close,new LinearLayout.LayoutParams(0,-2,1));
        if(second!=null&&secondAction!=null){
            TextView apply=ui.button(second,true,secondAction);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginStart(dp(8));footer.addView(apply,lp);
        }
        shell.addView(footer);
        dialog.setContentView(shell);dialog.setCanceledOnTouchOutside(true);dialog.show();
        android.view.Window window=dialog.getWindow();if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int width=Math.min(dp(440),getResources().getDisplayMetrics().widthPixels-dp(32));
            window.setLayout(Math.max(dp(180),width),android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        shell.requestFocus();return dialog;
    }
    private EditText focusInput(String hint,String value,int limit,boolean number){
        EditText input=new EditText(this);
        input.setSingleLine(true);input.setTextColor(palette.text);input.setHintTextColor(palette.muted);
        input.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});input.setText(value);input.setHint(hint);
        input.setTextSize(number?34:15);input.setGravity(number?Gravity.CENTER:Gravity.CENTER_VERTICAL|Gravity.START);
        input.setMinimumHeight(dp(number?68:48));input.setPadding(dp(10),dp(8),dp(10),dp(8));
        input.setTypeface(Typeface.create(number?"sans-serif-medium":"sans-serif",number?Typeface.BOLD:Typeface.NORMAL));
        input.setBackground(shape(palette.bg,MobileDesign.CONTROL_RADIUS,palette.border));
        input.setOnFocusChangeListener((v,focused)->input.setBackground(shape(palette.bg,MobileDesign.CONTROL_RADIUS,focused?palette.accent:palette.border)));
        if(number){input.setSelectAllOnFocus(true);input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);}
        return input;
    }
    private LinearLayout focusOption(String name,String subtitle,String drawable,boolean selected,Runnable choose){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(60));
        row.setPadding(dp(10),dp(9),dp(10),dp(9));row.setBackground(ripple(selected?palette.selected:palette.bar,MobileDesign.CONTROL_RADIUS,selected?palette.accent:0));
        LinearLayout glyph=column();glyph.setGravity(Gravity.CENTER);glyph.setBackground(shape(selected?palette.panel:palette.bg,12,0));
        glyph.addView(icon(resourceId("drawable",drawable),21,selected?palette.accent:palette.muted),new LinearLayout.LayoutParams(dp(21),dp(21)));
        row.addView(glyph,new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout words=column();words.addView(text(name,15,palette.text,true));
        if(subtitle!=null&&!subtitle.isEmpty()){spacer(words,2);words.addView(text(subtitle,12,palette.muted,false));}
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.setMarginStart(dp(10));row.addView(words,wp);
        if(selected){TextView mark=text("✓",21,palette.accent,true);mark.setGravity(Gravity.CENTER);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(mark,new LinearLayout.LayoutParams(dp(25),-2));}
        row.setSelected(selected);row.setFocusable(true);row.setContentDescription(name+(subtitle==null||subtitle.isEmpty()?"":", "+subtitle)+(selected?updateText(", selecionado",", selected"):""));
        row.setOnClickListener(v->choose.run());return row;
    }
    private void focusChooseLink(){
        if(activeFocus!=null||freeFocus!=null||!storageOk)return;
        MobileFocusPlan plan=new MobileFocusPlan(records,preparedGoal,preparedTask);
        List<MobileData.Entity> tasks=MobileFocusPlan.selectableTasks(records);
        final android.app.Dialog[] dialog={null};
        LinearLayout body=column();
        String selectedId=preparedTask.isEmpty()?preparedGoal:preparedTask;
        java.util.function.Consumer<MobileData.Entity> choose=chosen->{
            if(dialog[0]!=null)dialog[0].dismiss();
            if(!canEditFocus())return;
            try{
                if(chosen==null)setPreparedLink("","");
                else if(MobileData.TASK.equals(chosen.type)){
                    MobileFocusPlan latest=MobileFocusPlan.forTask(database.snapshot(),chosen.id);
                    setPreparedLink(latest.task.field("goal"),latest.task.id);
                }else{
                    MobileFocusPlan latest=new MobileFocusPlan(database.snapshot(),chosen.id,"");
                    if(!latest.valid()||latest.goal==null)throw new IllegalStateException("Goal unavailable");
                    setPreparedLink(latest.goal.id,"");
                }
                refreshKeepScroll();
            }catch(RuntimeException ex){Toast.makeText(this,updateText("Seleção indisponível. Escolha novamente.","Selection unavailable. Choose again."),Toast.LENGTH_SHORT).show();refreshKeepScroll();}
        };
        body.addView(focusOption(updateText("Sem vínculo","No link"),"", "ff_focus",selectedId.isEmpty(),()->choose.accept(null)));
        spacer(body,12);
        EditText search=tasks.size()+plan.goals.size()>6?focusInput(updateText("Buscar tarefa ou objetivo","Search tasks or goals"),"",120,false):null;
        if(search!=null){body.addView(search);spacer(body,12);}
        LinearLayout options=column();body.addView(options);
        Runnable rebuild=()->{
            options.removeAllViews();
            String query=search==null?"":search.getText().toString();
            int found=0;
            for(int kind=0;kind<2;kind++){
                List<MobileData.Entity> source=kind==0?tasks:plan.goals;
                boolean sectionAdded=false;
                for(MobileData.Entity item:source){
                    boolean task=MobileData.TASK.equals(item.type);
                    String name=item.field(task?"title":"name");
                    MobileData.Entity goal=task?MobileFocusPlan.find(plan.goals,item.field("goal")):null;
                    String secondary=task?(goal==null?"":goal.field("name")):categoryLabel(item.field("category"));
                    String due=task&& !item.field("due").isEmpty()?goalDate(LocalDate.parse(item.field("due"))):"";
                    String detail=secondary+(due.isEmpty()?"":(secondary.isEmpty()?"":" · ")+due);
                    if(!MobileFocusChoices.matches(query,name,detail))continue;
                    if(!sectionAdded){
                        if(found>0)spacer(options,12);
                        options.addView(text(task?updateText("Tarefas","Tasks"):updateText("Objetivos","Goals"),13,palette.muted,true));spacer(options,6);sectionAdded=true;
                    }else spacer(options,6);
                    options.addView(focusOption(name,detail,task?"ff_tasks":"ff_goal",selectedId.equals(item.id),()->choose.accept(item)));found++;
                }
            }
            if(found==0)options.addView(text(query.trim().isEmpty()?updateText("Nenhuma tarefa ou objetivo disponível","No available task or goal"):updateText("Nenhum resultado","No results"),13,palette.muted,false));
        };
        if(search!=null)search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){rebuild.run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        rebuild.run();
        dialog[0]=focusModal(updateText("Tarefa ou objetivo","Task or goal"),body,tr("Fechar"),null,null,null);
    }
    private boolean canEditFocus(){return storageOk&&activeFocus==null&&freeFocus==null&&!localMaintenance&&!SNAPSHOT_BUSY.get();}
    private LinearLayout focusDurationTile(int minutes,boolean selected,boolean configured,Runnable click){
        LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setMinimumHeight(dp(78));tile.setPadding(dp(2),dp(10),dp(2),dp(10));
        tile.setBackground(ripple(selected?palette.selected:palette.bar,MobileDesign.CONTROL_RADIUS,selected?palette.accent:0));
        TextView amount=metricValue(Integer.toString(minutes),27);amount.setTextColor(selected?palette.accent:palette.text);amount.setGravity(Gravity.CENTER);tile.addView(amount,new LinearLayout.LayoutParams(-1,-2));
        TextView unit=text(configured?updateText("min · padrão","min · default"):"min",11,palette.muted,false);unit.setGravity(Gravity.CENTER);tile.addView(unit,new LinearLayout.LayoutParams(-1,-2));
        tile.setSelected(selected);tile.setFocusable(true);tile.setContentDescription(minutes+" min"+(configured?updateText(", padrão",", default"):"")+(selected?updateText(", selecionado",", selected"):""));tile.setOnClickListener(v->click.run());return tile;
    }
    private void focusDurations(){
        if(!storageOk||isFinishing()||isDestroyed()||freeFocus!=null||prepareFree()&&activeFocus==null)return;
        boolean rest=activeFocus==null?prepareRest():activeFocus.rest();
        LinearLayout body=column();
        if(activeFocus!=null){
            TextView value=metricValue(activeFocus.minutes+" min",36);value.setGravity(Gravity.CENTER);body.addView(value);
            focusModal(updateText("Duração do temporizador","Timer duration"),body,tr("Fechar"),null,null,null);return;
        }
        int configured=duration(rest),selected=plannedMinutes(rest);
        int[] values=MobileFocusChoices.presets(rest,configured,selected);
        final android.app.Dialog[] dialog={null};
        int columns=values.length==3?3:2;
        for(int begin=0;begin<values.length;begin+=columns){
            LinearLayout row=new LinearLayout(this);
            for(int j=begin;j<Math.min(begin+columns,values.length);j++){
                final int value=values[j];
                LinearLayout tile=focusDurationTile(value,value==selected,value==configured,()->{
                    dialog[0].dismiss();if(canEditFocus()){setPlannedMinutes(rest,value==configured?0:value);refreshKeepScroll();}
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(j>begin)lp.setMarginStart(dp(8));row.addView(tile,lp);
            }
            // Keep the last singleton aligned to the same column width.
            if(row.getChildCount()<columns){View empty=new View(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,1,1);lp.setMarginStart(dp(8));row.addView(empty,lp);}
            if(begin>0)spacer(body,8);body.addView(row);
        }
        dialog[0]=focusModal(updateText("Duração do temporizador","Timer duration"),body,tr("Fechar"),null,updateText("Personalizar","Custom"),()->{dialog[0].dismiss();if(canEditFocus())focusCustomDuration(rest);});
    }
    private EditText focusMinuteInput(LinearLayout body,String label,int value,boolean rest){
        if(label!=null&&!label.isEmpty()){body.addView(text(label,14,palette.text,true));spacer(body,6);}
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        EditText input=focusInput("",Integer.toString(value),3,true);input.setContentDescription((label==null||label.isEmpty()?updateText("Minutos","Minutes"):label)+" · min");
        TextView minus=ui.button("−",false,()->input.setText(Integer.toString(MobileFocusChoices.step(rest,input.getText().toString(),value,-5))));
        minus.setTextSize(26);minus.setContentDescription(updateText("Diminuir 5 minutos","Decrease 5 minutes"));
        TextView plus=ui.button("+",false,()->input.setText(Integer.toString(MobileFocusChoices.step(rest,input.getText().toString(),value,5))));
        plus.setTextSize(26);plus.setContentDescription(updateText("Aumentar 5 minutos","Increase 5 minutes"));
        row.addView(minus,new LinearLayout.LayoutParams(dp(52),dp(56)));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);ip.setMargins(dp(8),0,dp(8),0);row.addView(input,ip);
        row.addView(plus,new LinearLayout.LayoutParams(dp(52),dp(56)));body.addView(row);
        spacer(body,6);TextView unit=text(rest?"1–60 min":"1–180 min",12,palette.muted,false);unit.setGravity(Gravity.CENTER);body.addView(unit);return input;
    }
    private Integer focusMinuteValue(EditText input,boolean rest){
        try{int value=Integer.parseInt(input.getText().toString().trim());if(!MobileFocusPlan.validMinutes(rest,value))throw new IllegalArgumentException();return value;}
        catch(RuntimeException ex){input.setError(updateText("Informe ","Enter ")+(rest?"1–60":"1–180")+" min");input.requestFocus();return null;}
    }
    private void focusCustomDuration(boolean rest){
        if(!canEditFocus())return;
        LinearLayout body=column();EditText field=focusMinuteInput(body,null,plannedMinutes(rest),rest);
        final android.app.Dialog[] dialog={null};
        Runnable apply=()->{if(!canEditFocus()){dialog[0].dismiss();return;}Integer n=focusMinuteValue(field,rest);if(n==null)return;setPlannedMinutes(rest,n==duration(rest)?0:n);dialog[0].dismiss();refreshKeepScroll();};
        dialog[0]=focusModal(updateText("Personalizar duração","Custom duration"),body,tr("Fechar"),null,tr("Aplicar"),apply);
        field.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){apply.run();return true;}return false;});
    }
    private boolean sharedFocusDuration(){return pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false);}
    private void durationDialog(){
        if(!storageOk)return;
        LinearLayout body=column();
        if(sharedFocusDuration()){
            body.addView(text(updateText("Durações padrão definidas no PC.","Default durations are set on the PC."),14,palette.muted,false));
            focusModal(updateText("Durações padrão","Default durations"),body,tr("Fechar"),null,null,null);return;
        }
        if(!canEditFocus())return;
        EditText focus=focusMinuteInput(body,updateText("Foco","Focus"),duration(false),false);spacer(body,14);
        EditText rest=focusMinuteInput(body,updateText("Descanso","Break"),duration(true),true);
        final android.app.Dialog[] dialog={null};
        Runnable save=()->{
            if(!canEditFocus()){dialog[0].dismiss();return;}
            if(sharedFocusDuration()){dialog[0].dismiss();durationDialog();return;}
            Integer f=focusMinuteValue(focus,false);if(f==null)return;Integer r=focusMinuteValue(rest,true);if(r==null)return;
            prefs.edit().putInt("focus_minutes",f).putInt("rest_minutes",r).apply();dialog[0].dismiss();refreshKeepScroll();
        };
        dialog[0]=focusModal(updateText("Durações padrão","Default durations"),body,tr("Fechar"),null,tr("Salvar"),save);
        rest.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){save.run();return true;}return false;});
    }
    private void playPlannedTask(String id){
        if(activeFocus!=null||freeFocus!=null||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        try{
            MobileFocusPlan selected=MobileFocusPlan.forTask(database.snapshot(),id);
            setPreparedLink(selected.task.field("goal"),selected.task.id);
            prefs.edit().putBoolean("next_rest",false).apply();
            go(MobilePage.FOCUS);
            // Navigation reloads the current focus head. The existing start path
            // revalidates the selection and completion question, then journals
            // exactly one START using the configured focus duration.
            if(activeFocus==null&&freeFocus==null&&preparedTask.equals(id)){if(prepareFree())startFree();else startPreparedFocus(false);}
        }catch(RuntimeException ex){Toast.makeText(this,updateText("Tarefa indisponível para foco.","Task unavailable for focus."),Toast.LENGTH_SHORT).show();refreshKeepScroll();}
    }
    private void startFree(){
        if(activeFocus!=null||freeFocus!=null||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        if(pendingTaskCompletion()!=null){refreshKeepScroll();return;}
        try{MobileFocusPlan plan=new MobileFocusPlan(database.snapshot(),preparedGoal,preparedTask);database.freeStart(MobileFreeFocus.start(Instant.now(),plan));prefs.edit().putBoolean("focus.free.mode",true).apply();refreshKeepScroll();}catch(RuntimeException e){saveError();refreshKeepScroll();}
    }
    private void changeFree(String id,boolean finish,boolean save){
        if(freeFocus==null||!freeFocus.id.equals(id)||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        try{MobileFreeFocus finished=freeFocus;Instant now=Instant.now();if(finish){if(save&&freeFocus.elapsedAt(now)<=0){Toast.makeText(this,updateText("Aguarde um instante.","Wait a moment."),Toast.LENGTH_SHORT).show();return;}database.freeEnd(id,now,save);}else database.freeToggle(id,now);
            refreshKeepScroll();if(finish&&save){Toast.makeText(this,updateText("Sessão livre registrada","Free session saved"),Toast.LENGTH_SHORT).show();kickSync();askFreeTask(finished);}
        }catch(RuntimeException e){saveError();refreshKeepScroll();}
    }
    private void askFreeTask(MobileFreeFocus f){
        if(!storageOk||records==null||f.task.isEmpty())return;
        MobileData.Entity task=null;for(MobileData.Entity e:records)if(MobileData.TASK.equals(e.type)&&f.task.equals(e.id)&&!MobilePlanning.done(e)){task=e;break;}
        if(task==null)return;final String id=task.id;
        new AlertDialog.Builder(this).setTitle(updateText("Terminou a tarefa?","Did you finish the task?")).setMessage(task.field("title"))
            .setNegativeButton(updateText("Continuar depois","Continue later"),null)
            .setPositiveButton(updateText("Concluir tarefa","Complete task"),(d,w)->{
                try{for(MobileData.Entity current:database.snapshot())if(MobileData.TASK.equals(current.type)&&id.equals(current.id)&&!MobilePlanning.done(current)){
                    Map<String,String> fields=new TreeMap<>(current.fields);fields.put("done","true");database.write(MobileData.TASK,id,current.version,fields);
                    if(preparedTask.equals(id))setPreparedLink(preparedGoal,"");refreshKeepScroll();kickSync();break;}}
                catch(RuntimeException e){saveError();}
            }).show();
    }
    private void startPreparedFocus(boolean rest){
        if(activeFocus!=null||freeFocus!=null||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        if(!rest&&pendingTaskCompletion()!=null){refreshKeepScroll();return;}
        try{
            MobileFocusPlan plan=new MobileFocusPlan(database.snapshot(),preparedGoal,preparedTask);
            Instant now=MobileTime.now(this);MobileFocus f=MobileFocusPlan.start(rest,plannedMinutes(rest),now,plan);
            database.focusChange(focusVersion(),f,now);setPlannedMinutes(rest,0);prefs.edit().putBoolean("next_rest",rest).apply();refreshKeepScroll();kickSync();
        }catch(RuntimeException e){new AlertDialog.Builder(this).setTitle(updateText("Não foi possível iniciar","Could not start")).setMessage(updateText("Os dados podem ter mudado. Confira a seleção e tente novamente.","Data may have changed. Check the selection and try again.")).setPositiveButton("OK",null).show();refreshKeepScroll();}
    }
    private void toggleActiveFocus(String expected){
        if(activeFocus==null||!expected.equals(activeFocus.interval)||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        try{MobileFocus f=activeFocus;Instant now=MobileTime.now(this);
            if(f.remainingAt(now)==0){if(!finishCurrentFocus(f,now))return;}else database.focusChange(focusVersion(),f.toggle(now),now);
            refreshKeepScroll();kickSync();
        }catch(RuntimeException e){refreshKeepScroll();saveError();}
    }
    private boolean finishCurrentFocus(MobileFocus f,Instant now){
        if(!database.mayFinishFocus(focusVersion())){Toast.makeText(this,updateText("Aguardando conclusão no dispositivo de origem.","Waiting for completion on the originating device."),Toast.LENGTH_SHORT).show();updateDial();return false;}
        database.focusEnd(focusVersion(),true,now);prefs.edit().putBoolean("next_rest",!f.rest()).apply();MobileTimerAlerts.completed(this,f);return true;
    }
    private void endFocusDialog(String expected,boolean reset){
        new AlertDialog.Builder(this).setTitle(reset?updateText("Reiniciar intervalo?","Reset interval?"):updateText("Cancelar sessão?","Cancel session?"))
            .setMessage(reset?updateText("O intervalo incompleto será descartado. O temporizador voltará ao início, sem registrar pomodoro.","The incomplete interval will be discarded. The timer returns to ready without recording a pomodoro."):updateText("A sessão incompleta não será contabilizada.","The incomplete session will not be counted."))
            .setNegativeButton(tr("Voltar"),null).setPositiveButton(reset?updateText("Reiniciar","Reset"):updateText("Cancelar sessão","Cancel session"),(d,w)->{
                if(activeFocus==null||!expected.equals(activeFocus.interval)||!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
                try{MobileFocus f=activeFocus;Instant now=MobileTime.now(this);
                    if(f.running()&&f.remainingAt(now)==0){if(!finishCurrentFocus(f,now))return;}
                    else{database.focusEnd(focusVersion(),false,now);prefs.edit().putBoolean("next_rest",f.rest()).apply();if(reset){setPlannedMinutes(f.rest(),f.minutes);if(!f.rest())setPreparedLink(f.goal,f.task);}}
                    refreshKeepScroll();kickSync();
                }catch(RuntimeException e){refreshKeepScroll();saveError();}
            }).show();
    }

    private String historyRangeLabel(MobileHistoryBrowser.Range range){
        switch(range){
            case ALL:return updateText("Todos os períodos","All periods");
            case DAY:return updateText("Dia","Day");
            case YESTERDAY:return updateText("Ontem","Yesterday");
            case WEEK:return updateText("Semana","Week");
            case MONTH:return updateText("Mês","Month");
            case YEAR:return updateText("Ano","Year");
            case LAST_7:return updateText("Últimos 7 dias","Last 7 days");
            case LAST_30:return updateText("Últimos 30 dias","Last 30 days");
            default:return updateText("Personalizado","Custom range");
        }
    }
    private void clearHistoryFilters(){historyRange=MobileHistoryBrowser.Range.ALL;historyAnchor=null;historyFrom=null;historyTo=null;historyGoal=null;historyCategory=null;historyQuery="";historyPage=0;}
    private void history(){
        historyListHeader=null;
        if(!storageOk){storageError();return;}
        ZoneId zone=ZoneId.systemDefault();LocalDate today=stats.today;
        if(historyCategory!=null)historyCategory=categoryCatalog().resolve(historyCategory);
        MobileHistoryBrowser view=new MobileHistoryBrowser(records,historyRange,historyAnchor,historyFrom,historyTo,today,zone,historyQuery,historyGoal,historyCategory,categoryCatalog()::resolve,this::categoryLabel,historyPage,historyPageSize);
        historyPage=view.page;historyPageSize=view.size;
        MobileUnifiedProgress overview=new MobileUnifiedProgress(view,today);
        LinearLayout summary=historyControls(view,today,zone);
        summary.setPadding(dp(12),dp(8),dp(12),dp(10));
        spacer(summary,6);analyticsDivider(summary);spacer(summary,8);
        LinearLayout timeRow=new LinearLayout(this);timeRow.setGravity(Gravity.CENTER_VERTICAL);
        timeRow.addView(text(updateText("Tempo investido","Time invested"),13,palette.muted,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView time=metricValue(summaryDuration(view.total.totalMillis),26);time.setTextColor(palette.accent);timeRow.addView(time);summary.addView(timeRow);spacer(summary,8);
        LinearLayout statsRow=new LinearLayout(this);
        compactMetric(statsRow,Long.toString(view.total.pomodoros),updateText("Pomodoros","Pomodoros"),palette.text);
        compactMetric(statsRow,Long.toString(view.total.freeCount),updateText("Sessões livres","Free sessions"),palette.text);
        compactMetric(statsRow,Integer.toString(view.total.dates.size()),updateText("Dias ativos","Active days"),palette.text);summary.addView(statsRow);addCompactCard(summary);
        addCompactCard(compactSection("progress:calendar",updateText("Consistência","Consistency"),view.total.dates.size()+updateText(" dias ativos"," active days"),"ff_calendar",null,body->progressCalendar(body,overview)));
        LinearLayout sessions=compactSection("progress:sessions",updateText("Sessões","Sessions"),view.entries.size()+updateText(" registros"," records"),"ff_history",null,body->progressSessionRows(body,view,today,zone));
        historyListHeader=sessions;addCompactCard(sessions);
        addCompactCard(compactSection("progress:goals",updateText("Tempo por objetivo","Time by goal"),overview.goals.size()+updateText(" grupos"," groups"),"ff_goal",null,body->progressGoalRows(body,overview,5)));
        addCompactCard(compactSection("progress:details",updateText("Estatísticas detalhadas","Detailed statistics"),updateText("Médias e distribuição","Averages and breakdown"),"ff_chart",null,body->progressDetails(body,overview)));
    }
    private void progressSessionRows(LinearLayout body,MobileHistoryBrowser view,LocalDate today,ZoneId zone){
        if(view.entries.isEmpty()){spacer(body,8);body.addView(text(updateText("Nenhuma sessão encontrada","No sessions found"),14,palette.muted,false));return;}
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(view.first+1+"–"+view.last+updateText(" de "," of ")+view.entries.size(),12,palette.muted,false),new LinearLayout.LayoutParams(0,-2,1));
        TextView size=action(view.size+updateText(" por pág. ▾"," per page ▾"),false,this::historySizePicker);size.setContentDescription(updateText("Registros por página: ","Records per page: ")+view.size);heading.addView(size);body.addView(heading);
        if(view.pages>1)historyPagination(body,view);
        for(MobileHistoryBrowser.DayGroup group:view.pageDays(view.page)){
            LinearLayout day=historyTimelineDay(group,today,zone,true,false);day.setBackground(null);day.setPadding(dp(3),dp(6),dp(3),dp(6));body.addView(day);analyticsDivider(body);
        }
        if(view.pages>1)historyPagination(body,view);
    }
    private LinearLayout historyControls(MobileHistoryBrowser view,LocalDate today,ZoneId zone){
        LinearLayout filters=card();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout labels=column();
        labels.addView(text(historyRangeLabel(historyRange),16,palette.text,true));
        if(historyRange.period==null&&view.window.valid&&view.window.from!=null)labels.addView(text(analyticsDates(view.window.from,view.window.until),12,palette.muted,false));
        header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView filter=action(updateText("Filtrar","Filter"),false,()->historyFilter(view.all,today,zone));
        LinearLayout.LayoutParams filterLp=new LinearLayout.LayoutParams(-2,-2);filterLp.setMarginStart(dp(8));header.addView(filter,filterLp);
        filters.addView(header);
        if(historyRange.period!=null){
            spacer(filters,8);LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);
            TextView back=analyticsArrow("‹",()->{historyAnchor=historyRange.period.move(view.window.anchor,-1);historyPage=0;refreshHistoryTop();});
            back.setContentDescription(updateText("Período anterior","Previous period"));nav.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
            TextView current=text(analyticsDates(view.window.from,view.window.until),13,palette.muted,true);current.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams middle=new LinearLayout.LayoutParams(0,-2,1);middle.setMargins(dp(8),0,dp(8),0);nav.addView(current,middle);
            if(view.window.canNext(today)){current.setBackground(ripple(palette.bar,10,0));current.setPadding(dp(4),dp(10),dp(4),dp(10));current.setFocusable(true);current.setContentDescription(analyticsDates(view.window.from,view.window.until)+updateText(" · Voltar ao período atual"," · Return to current period"));current.setOnClickListener(v->{historyAnchor=null;historyPage=0;refreshHistoryTop();});}
            TextView next=analyticsArrow("›",()->{LocalDate n=historyRange.period.move(view.window.anchor,1);historyAnchor=n.isAfter(today)?null:n;historyPage=0;refreshHistoryTop();});
            next.setContentDescription(updateText("Próximo período","Next period"));next.setEnabled(view.window.canNext(today));next.setAlpha(next.isEnabled()?1f:.4f);nav.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));
            filters.addView(nav);
        }
        // Only applied filters use screen space; all choices remain in the filter dialog.
        if(historyGoal!=null||historyCategory!=null||!historyQuery.isEmpty()){
            spacer(filters,8);
            if(historyGoal!=null)filters.addView(text(updateText("Objetivo: ","Goal: ")+(historyGoal.isEmpty()?updateText("Sem objetivo","No goal"):historyGoalLabel(view.all,historyGoal)),13,palette.muted,false));
            if(historyCategory!=null)filters.addView(text(updateText("Categoria: ","Category: ")+categoryLabel(historyCategory),13,palette.muted,false));
            if(!historyQuery.isEmpty())filters.addView(text(updateText("Busca: ","Search: ")+historyQuery,13,palette.muted,false));
        }
        return filters;
    }
    private void progressCalendar(LinearLayout c,MobileUnifiedProgress overview){
        if(overview.calendarTruncated||overview.browser.window.from==null){spacer(c,4);c.addView(text(analyticsDates(overview.calendarFrom,overview.until),12,palette.muted,false));}
        spacer(c,10);
        List<LocalDate> cells=overview.calendarCells();
        if(overview.calendarDays()>42){
            android.widget.HorizontalScrollView horizontal=new android.widget.HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(true);
            LinearLayout grid=column();int size=dp(22),gap=dp(3);
            LinearLayout months=new LinearLayout(this);
            for(int i=0;i<cells.size();i+=7){
                LocalDate date=null;for(int j=i;j<i+7;j++){LocalDate d=cells.get(j);if(d!=null&&(date==null||d.getDayOfMonth()==1))date=d;}
                String label=date!=null&&(i==0||date.getDayOfMonth()==1)?date.format(DateTimeFormatter.ofPattern("MMM",uiLocale())):"";
                TextView m=text(label,9,palette.muted,false);m.setSingleLine(true);months.addView(m,new LinearLayout.LayoutParams(size+gap,dp(18)));
            }grid.addView(months);
            for(int weekday=0;weekday<7;weekday++){
                LinearLayout row=new LinearLayout(this);
                for(int i=weekday;i<cells.size();i+=7){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(size,size);lp.setMargins(0,0,gap,gap);row.addView(progressDayCell(cells.get(i),overview,false),lp);}grid.addView(row);
            }
            horizontal.addView(grid,new android.widget.FrameLayout.LayoutParams(-2,-2));c.addView(horizontal);
            horizontal.post(()->horizontal.scrollTo(Math.max(0,grid.getWidth()-horizontal.getWidth()),0));
        }else{
            String[] weekdays=isEnglishUi()?new String[]{"M","T","W","T","F","S","S"}:new String[]{"S","T","Q","Q","S","S","D"};
            LinearLayout names=new LinearLayout(this);
            for(String name:weekdays){TextView t=text(name,11,palette.muted,false);t.setGravity(Gravity.CENTER);names.addView(t,new LinearLayout.LayoutParams(0,-2,1));}c.addView(names);spacer(c,5);
            for(int i=0;i<cells.size();i+=7){LinearLayout row=new LinearLayout(this);for(int j=i;j<i+7;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(34),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(progressDayCell(cells.get(j),overview,true),lp);}c.addView(row);}
        }
        spacer(c,8);LinearLayout legend=new LinearLayout(this);legend.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);legend.addView(text(updateText("Menos","Less"),11,palette.muted,false));
        for(int i=0;i<=4;i++){View cell=new View(this);cell.setBackground(shape(heatColor(i),3,0));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(13),dp(13));lp.setMarginStart(dp(4));legend.addView(cell,lp);}
        TextView more=text(updateText("Mais","More"),11,palette.muted,false);more.setPadding(dp(5),0,0,0);legend.addView(more);c.addView(legend);
    }
    private View progressDayCell(LocalDate day,MobileUnifiedProgress overview,boolean showNumber){
        if(day==null)return new View(this);
        long millis=overview.millis(day);int color=heatColor(MobileProgressSummary.heat(millis));boolean today=day.equals(stats.today);
        TextView cell=text(showNumber?Integer.toString(day.getDayOfMonth()):"",12,summaryHeatText(color),today);
        cell.setGravity(Gravity.CENTER);cell.setBackground(ripple(color,7,today?palette.accent:0));
        cell.setContentDescription(goalDate(day)+" · "+summaryDuration(millis)+updateText(" · Ver sessões"," · View sessions"));cell.setFocusable(true);
        cell.setOnClickListener(v->showSessionWindow(day,day.plusDays(1),historyGoal,historyCategory,historyQuery));return cell;
    }
    private void progressDetails(LinearLayout body,MobileUnifiedProgress overview){
        spacer(body,8);LinearLayout pair=new LinearLayout(this);
        summaryMetric(pair,summaryDuration(overview.averageActiveMillis),updateText("Média por dia ativo","Avg. per active day"));
        summaryMetric(pair,summaryDuration(overview.averageSessionMillis),updateText("Média por sessão","Avg. per session"));body.addView(pair);spacer(body,12);
        summaryModeRow(body,"Pomodoros",overview.browser.total.pomodoros,overview.pomodoroMillis(),palette.accent);
        spacer(body,8);summaryModeRow(body,updateText("Sessões livres","Free sessions"),overview.browser.total.freeCount,overview.browser.total.freeMillis,heatColor(2));
    }
    private void progressGoalRows(LinearLayout body,MobileUnifiedProgress overview,int limit){
        if(overview.goals.isEmpty()){spacer(body,8);body.addView(text(updateText("Nenhum registro neste período","No records in this period"),14,palette.muted,false));return;}
        int shown=Math.min(limit,overview.goals.size());
        for(int i=0;i<shown;i++){
            MobileUnifiedProgress.GoalTime g=overview.goals.get(i);spacer(body,8);LinearLayout row=column();row.setPadding(0,dp(4),0,dp(4));row.setBackground(ripple(Color.TRANSPARENT,8,0));row.setFocusable(true);
            String name=g.id.isEmpty()?updateText("Sem objetivo","No goal"):historyGoalLabel(overview.browser.all,g.id);
            LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);title.addView(text(name,14,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));title.addView(text(summaryDuration(g.millis),13,palette.muted,true));row.addView(title);spacer(row,5);progressBar(row,g.millis,overview.browser.total.totalMillis);
            row.setContentDescription(name+" · "+summaryDuration(g.millis));row.setOnClickListener(v->showSessionWindow(overview.from,overview.until,g.id,historyCategory,historyQuery));body.addView(row);
        }
        if(shown<overview.goals.size())body.addView(action(updateText("Ver todos os objetivos","View all goals")+" ("+overview.goals.size()+")",false,()->{
            LinearLayout all=column();progressGoalRows(all,overview,overview.goals.size());focusModal(updateText("Tempo por objetivo","Time by goal"),all,tr("Fechar"),null,null,null);
        }));
    }
    private void refreshHistoryTop(){render();scroll.post(()->{if(page==MobilePage.HISTORY)scroll.scrollTo(0,0);});updateOutsideTimer();}
    private void historySizePicker(){
        LinearLayout form=dialogFields();final AlertDialog[] dialog={null};
        for(int size:MobileHistoryBrowser.SIZES){
            TextView option=action((size==historyPageSize?"✓  ":"")+size+updateText(" sessões"," sessions"),false,()->{historyPageSize=size;historyPage=0;dialog[0].dismiss();refreshHistoryList();});
            option.setTextColor(size==historyPageSize?palette.accent:palette.text);option.setBackground(ripple(size==historyPageSize?palette.selected:palette.panel,8,0));form.addView(option);spacer(form,4);
        }
        dialog[0]=analyticsDialog(updateText("Registros por página","Records per page"),form);
    }
    private void refreshHistoryList(){
        render();View header=historyListHeader;
        if(header!=null)scroll.post(()->{if(page==MobilePage.HISTORY&&historyListHeader==header)scroll.scrollTo(0,header.getTop());});
    }
    private void historyPagination(LinearLayout parent,MobileHistoryBrowser view){
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev=action("‹",false,()->{historyPage=view.page-1;refreshHistoryList();});prev.setContentDescription(updateText("Página anterior","Previous page"));prev.setEnabled(view.page>0);prev.setAlpha(prev.isEnabled()?1f:.4f);nav.addView(prev,new LinearLayout.LayoutParams(dp(48),-2));
        TextView info=text((view.page+1)+" / "+view.pages+" · "+(view.first+1)+"–"+view.last+updateText(" de "," of ")+view.entries.size(),13,palette.text,true);info.setGravity(Gravity.CENTER);nav.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView next=action("›",false,()->{historyPage=view.page+1;refreshHistoryList();});next.setContentDescription(updateText("Próxima página","Next page"));next.setEnabled(view.page+1<view.pages);next.setAlpha(next.isEnabled()?1f:.4f);nav.addView(next,new LinearLayout.LayoutParams(dp(48),-2));parent.addView(nav);
    }
    private String historyGoalLabel(List<MobileData.Entity> sessions,String id){
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type)&&e.id.equals(id))return e.field("name")+(MobilePlanning.archived(e)?updateText(" (arquivado)"," (archived)"):"");
        for(MobileData.Entity e:sessions)if(id.equals(e.field("goal")))return (e.field("goalName").isEmpty()?updateText("Objetivo","Goal"):e.field("goalName"))+updateText(" (histórico)"," (historical)");
        return updateText("Objetivo indisponível","Unavailable goal");
    }
    private TextView historyFilterChip(String label,boolean selected,Runnable choose){
        TextView chip=ui.button(label,false,choose);chip.setTextSize(13);chip.setPadding(dp(3),dp(8),dp(3),dp(8));
        chip.setBackground(ripple(selected?palette.selected:palette.bar,12,selected?palette.accent:0));chip.setTextColor(selected?palette.accent:palette.text);
        chip.setSelected(selected);chip.setContentDescription(label+(selected?updateText(", selecionado",", selected"):""));return chip;
    }
    private LinearLayout historyPickerField(String label,TextView value,Runnable choose){
        LinearLayout row=column();row.setPadding(dp(12),dp(9),dp(12),dp(9));row.setMinimumHeight(dp(58));row.setBackground(ripple(palette.bar,14,0));
        row.addView(text(label,12,palette.muted,false));spacer(row,3);
        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.addView(value,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text("›",20,palette.muted,false);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);line.addView(arrow);row.addView(line);
        row.setFocusable(true);row.setOnClickListener(v->choose.run());return row;
    }
    private void historyPickOption(String title,List<String> names,int current,String drawable,java.util.function.IntConsumer chosen){
        LinearLayout body=column(),list=column();
        EditText search=names.size()>7?focusInput(updateText("Buscar","Search"),"",120,false):null;
        if(search!=null){body.addView(search);spacer(body,10);}body.addView(list);
        final android.app.Dialog[] dlg={null};
        Runnable rebuild=()->{
            list.removeAllViews();String query=search==null?"":search.getText().toString();
            for(int i=0;i<names.size();i++){
                final int index=i;String name=names.get(i);if(!MobileFocusChoices.matches(query,name,""))continue;
                if(list.getChildCount()>0)spacer(list,6);
                list.addView(focusOption(name,"",drawable,index==current,()->{dlg[0].dismiss();chosen.accept(index);}));
            }
            if(list.getChildCount()==0)list.addView(text(updateText("Nenhum resultado","No results"),13,palette.muted,false));
        };
        if(search!=null)search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){rebuild.run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        rebuild.run();dlg[0]=focusModal(title,body,tr("Fechar"),null,null,null);
    }
    private String historyFilterPeriodName(MobileHistoryBrowser.Range range){
        if(range==MobileHistoryBrowser.Range.ALL)return updateText("Todos","All");
        if(range==MobileHistoryBrowser.Range.CUSTOM)return updateText("Datas","Dates");
        if(range==MobileHistoryBrowser.Range.LAST_7)return updateText("7 dias","7 days");
        if(range==MobileHistoryBrowser.Range.LAST_30)return updateText("30 dias","30 days");
        return historyRangeLabel(range);
    }
    private void historyFilter(List<MobileData.Entity> all,LocalDate today,ZoneId zone){
        LinearLayout body=column();
        MobileHistoryBrowser.Range[] range={historyRange};boolean[] reset={false};
        LocalDate[] dates={historyFrom==null?today.minusDays(29):historyFrom,historyTo==null?today:historyTo};
        List<String> ids=new ArrayList<>(),names=new ArrayList<>();ids.add(null);names.add(updateText("Todos os objetivos","All goals"));ids.add("");names.add(updateText("Sem objetivo","No goal"));
        java.util.Set<String> distinct=new java.util.LinkedHashSet<>();
        for(MobileData.Entity e:records)if(!e.deleted()&&MobileData.GOAL.equals(e.type))distinct.add(e.id);
        for(MobileData.Entity e:all)if(!e.field("goal").isEmpty())distinct.add(e.field("goal"));
        if(historyGoal!=null&&!historyGoal.isEmpty())distinct.add(historyGoal);
        List<String> sorted=new ArrayList<>(distinct);sorted.sort(java.util.Comparator.comparing(id->MobilePlanning.normalize(historyGoalLabel(all,id))));
        for(String id:sorted){ids.add(id);names.add(historyGoalLabel(all,id));}
        List<String> cats=new ArrayList<>(),catNames=new ArrayList<>();cats.add(null);catNames.add(updateText("Todas as categorias","All categories"));cats.addAll(categoryIds());
        if(historyCategory!=null&&!cats.contains(historyCategory))cats.add(historyCategory);
        for(int i=1;i<cats.size();i++)catNames.add(categoryLabel(cats.get(i)));
        int[] goalIndex={Math.max(0,ids.indexOf(historyGoal))},catIndex={Math.max(0,cats.indexOf(historyCategory))};
        EditText search=focusInput(updateText("Buscar tarefa, objetivo ou categoria","Search task, goal or category"),historyQuery,160,false);
        body.addView(search);spacer(body,14);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(updateText("Período","Period"),14,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView clear=text(updateText("Limpar","Clear"),13,palette.accent,true);clear.setGravity(Gravity.CENTER);clear.setPadding(dp(8),dp(8),dp(8),dp(8));clear.setMinimumHeight(dp(40));clear.setFocusable(true);clear.setBackground(ripple(Color.TRANSPARENT,8,0));heading.addView(clear);body.addView(heading);spacer(body,4);
        LinearLayout chips=column();body.addView(chips);
        LinearLayout custom=column();spacer(custom,10);
        TextView start=text(goalDate(dates[0]),14,palette.text,true),end=text(goalDate(dates[1]),14,palette.text,true);
        custom.addView(historyPickerField(updateText("De","From"),start,()->historyPickDate(dates[0],today,zone,d->{dates[0]=d;start.setText(goalDate(d));})));
        spacer(custom,6);custom.addView(historyPickerField(updateText("Até","Until"),end,()->historyPickDate(dates[1],today,zone,d->{dates[1]=d;end.setText(goalDate(d));})));body.addView(custom);
        Runnable[] rebuild={null};rebuild[0]=()->{
            chips.removeAllViews();MobileHistoryBrowser.Range[] values=MobileHistoryBrowser.Range.values();
            for(int i=0;i<values.length;i+=3){LinearLayout row=new LinearLayout(this);
                for(int j=i;j<Math.min(i+3,values.length);j++){
                    final MobileHistoryBrowser.Range r=values[j];
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(j>i)lp.setMarginStart(dp(6));
                    row.addView(historyFilterChip(historyFilterPeriodName(r),r==range[0],()->{range[0]=r;rebuild[0].run();}),lp);
                }
                if(i>0)spacer(chips,6);chips.addView(row);
            }custom.setVisibility(range[0]==MobileHistoryBrowser.Range.CUSTOM?View.VISIBLE:View.GONE);
        };
        rebuild[0].run();spacer(body,14);
        TextView goal=text(names.get(goalIndex[0]),15,palette.text,true),cat=text(catNames.get(catIndex[0]),15,palette.text,true);
        body.addView(historyPickerField(updateText("Objetivo","Goal"),goal,()->historyPickOption(updateText("Objetivo","Goal"),names,goalIndex[0],"ff_goal",index->{goalIndex[0]=index;goal.setText(names.get(index));})));
        spacer(body,8);body.addView(historyPickerField(updateText("Categoria","Category"),cat,()->historyPickOption(updateText("Categoria","Category"),catNames,catIndex[0],"ff_palette",index->{catIndex[0]=index;cat.setText(catNames.get(index));})));
        TextView error=text("",13,light?0xffad2828:0xffff8585,true);error.setVisibility(View.GONE);body.addView(error);
        clear.setOnClickListener(v->{reset[0]=true;range[0]=MobileHistoryBrowser.Range.ALL;dates[0]=today.minusDays(29);dates[1]=today;start.setText(goalDate(dates[0]));end.setText(goalDate(dates[1]));search.setText("");goalIndex[0]=0;catIndex[0]=0;goal.setText(names.get(0));cat.setText(catNames.get(0));error.setVisibility(View.GONE);rebuild[0].run();});
        final android.app.Dialog[] dlg={null};
        dlg[0]=focusModal(updateText("Filtrar sessões","Filter sessions"),body,tr("Fechar"),null,tr("Aplicar"),()->{
            if(range[0]==MobileHistoryBrowser.Range.CUSTOM&&!new MobileHistoryBrowser.Window(range[0],null,dates[0],dates[1],today).valid){error.setVisibility(View.VISIBLE);error.setText(updateText("Confira as datas do intervalo.","Check the date range."));return;}
            if(reset[0]||range[0]!=historyRange)historyAnchor=null;
            historyRange=range[0];historyFrom=dates[0];historyTo=dates[1];historyQuery=search.getText().toString().trim();historyGoal=ids.get(goalIndex[0]);historyCategory=cats.get(catIndex[0]);historyPage=0;dlg[0].dismiss();refreshHistoryTop();
        });
    }
    private void historyPickDate(LocalDate initial,LocalDate today,ZoneId zone,java.util.function.Consumer<LocalDate> apply){
        LocalDate d=initial.isAfter(today)?today:initial;
        android.app.DatePickerDialog picker=new android.app.DatePickerDialog(this,(v,y,m,day)->apply.accept(LocalDate.of(y,m+1,day)),d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());
        picker.getDatePicker().setMaxDate(today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1);picker.show();
    }
    private String historyDayTitle(LocalDate day,LocalDate today){
        return (day.equals(today)?updateText("Hoje","Today")+" · ":day.equals(today.minusDays(1))?updateText("Ontem","Yesterday")+" · ":"")+goalDate(day);
    }
    /** One surface per day. The totals are for the filtered day, even when a page splits it. */
    private LinearLayout historyTimelineDay(MobileHistoryBrowser.DayGroup group,LocalDate today,ZoneId zone,boolean showDate,boolean inDialog){
        LinearLayout day=card();
        if(inDialog){day.setBackground(shape(palette.bg,MobileDesign.CONTROL_RADIUS,0));day.setPadding(dp(10),dp(8),dp(10),dp(8));}
        if(showDate){
            day.addView(text(historyDayTitle(group.day,today),16,palette.text,true));spacer(day,3);
            day.addView(text(group.total.count+updateText(group.total.count==1?" sessão · ":" sessões · ",group.total.count==1?" session · ":" sessions · ")+duration(group.total.minutes),13,palette.muted,false));
        }
        if(group.partial()){
            if(showDate)spacer(day,3);
            day.addView(text(group.visible.size()+updateText(" de "," of ")+group.total.count+updateText(" sessões deste dia nesta página"," sessions from this day on this page"),12,palette.muted,false));
        }
        if(showDate||group.partial())spacer(day,8);
        for(int i=0;i<group.visible.size();i++)day.addView(historyTimelineRow(group.visible.get(i),zone,i!=0,i+1<group.visible.size()));
        return day;
    }
    private LinearLayout historyTimelineRow(MobileHistoryBrowser.Entry entry,ZoneId zone,boolean connectAbove,boolean connectBelow){
        MobileData.Entity e=entry.session;String task=e.field("taskName"),goal=e.field("goalName");
        String name=task.isEmpty()?goal:task;if(name.isEmpty())name=updateText("Sessão de foco","Focus session");
        java.time.ZonedDateTime end=Instant.parse(e.field("end")).atZone(zone);
        DateTimeFormatter time=DateTimeFormatter.ofPattern(isEnglishUi()?"h:mm a":"HH:mm",uiLocale());
        String ended=end.format(time),amount=MobileFreeFocus.isFree(e)?MobileFreeFocus.display(MobileFreeFocus.millis(e)):duration(Long.parseLong(e.field("minutes")));
        LinearLayout row=new LinearLayout(this);row.setMinimumHeight(dp(48));row.setGravity(Gravity.TOP);row.setBackground(ripple(Color.TRANSPARENT,10,0));
        row.addView(new MobileTimelineRail(this,palette.border,palette.accent,connectAbove,connectBelow),new LinearLayout.LayoutParams(dp(20),-1));
        LinearLayout words=column();words.setPadding(dp(4),dp(10),0,dp(10));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout meta=new LinearLayout(this);meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.addView(text(ended,13,palette.muted,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView value=metricValue(amount,17);value.setTextColor(palette.accent);value.setGravity(Gravity.END);
        LinearLayout.LayoutParams amountParams=new LinearLayout.LayoutParams(0,-2,1);amountParams.setMarginStart(dp(4));meta.addView(value,amountParams);
        TextView arrow=text("›",20,palette.muted,false);arrow.setGravity(Gravity.END);meta.addView(arrow,new LinearLayout.LayoutParams(dp(18),-2));
        words.addView(meta);spacer(words,3);
        words.addView(text(name,15,palette.text,true));if(MobileFreeFocus.isFree(e))words.addView(text(updateText("Sessão livre","Free session"),12,palette.accent,true));
        if(!task.isEmpty()&&!goal.isEmpty()){spacer(words,2);words.addView(text(goal,13,palette.muted,false));}
        spacer(words,4);words.addView(categoryRow(entry.category,categoryLabel(entry.category),12));
        row.setFocusable(true);row.setContentDescription(ended+", "+name+(!task.isEmpty()&&!goal.isEmpty()?", "+goal:"")+", "+amount+", "+categoryLabel(entry.category)+updateText(". Ver detalhes.",". View details."));
        row.setOnClickListener(v->historySessionDetails(entry,zone));return row;
    }
    private void historySessionDetails(MobileHistoryBrowser.Entry entry,ZoneId zone){
        MobileData.Entity e=entry.session;String task=e.field("taskName"),goal=e.field("goalName");
        java.time.ZonedDateTime start=Instant.parse(e.field("start")).atZone(zone),end=Instant.parse(e.field("end")).atZone(zone);
        DateTimeFormatter time=DateTimeFormatter.ofPattern(isEnglishUi()?"h:mm a":"HH:mm",uiLocale());
        LinearLayout form=dialogFields();
        form.addView(text(updateText("Tempo de foco","Focus time"),13,palette.muted,true));
        form.addView(metricValue(MobileFreeFocus.isFree(e)?MobileFreeFocus.display(MobileFreeFocus.millis(e)):duration(Long.parseLong(e.field("minutes"))),32),new LinearLayout.LayoutParams(-1,-2));
        spacer(form,12);analyticsDivider(form);spacer(form,12);
        historyDetailField(form,updateText("Tarefa","Task"),task.isEmpty()?updateText("Sem tarefa","No task"):task);
        historyDetailField(form,updateText("Objetivo","Goal"),goal.isEmpty()?updateText("Sem objetivo","No goal"):goal);
        form.addView(text(updateText("Categoria","Category"),13,palette.muted,true));spacer(form,3);form.addView(categoryRow(entry.category,categoryLabel(entry.category),15));spacer(form,12);
        historyDetailField(form,updateText("Início","Start"),goalDate(start.toLocalDate())+" · "+start.format(time));
        historyDetailField(form,updateText("Conclusão","Completed"),goalDate(end.toLocalDate())+" · "+end.format(time));
        analyticsDialog(MobileFreeFocus.isFree(e)?updateText("Sessão livre","Free session"):updateText("Sessão de foco","Focus session"),form);
    }
    private void historyDetailField(LinearLayout form,String label,String value){
        form.addView(text(label,13,palette.muted,true));spacer(form,3);form.addView(text(value,15,palette.text,false));spacer(form,12);
    }

    private void progressBar(LinearLayout parent,long value,long max){LinearLayout track=new LinearLayout(this);track.setBackground(shape(palette.bg,4,palette.border));float ratio=max<=0?0f:(float)Math.max(0,Math.min(1,(double)value/max));if(ratio>0){View fill=new View(this);fill.setBackground(shape(palette.accent,4,0));track.addView(fill,new LinearLayout.LayoutParams(0,-1,ratio));}if(ratio<1)track.addView(new View(this),new LinearLayout.LayoutParams(0,-1,1-ratio));parent.addView(track,new LinearLayout.LayoutParams(-1,dp(9)));}
    private int heatColor(int level){
        // Same five heatmap levels as the corresponding Desktop themes.
        String[] colors;
        switch(element){
            case COSMIC: colors=light?new String[]{"#eae8f5","#c9c0ed","#a291df","#7657c5","#523390"}:new String[]{"#29283f","#49406c","#6854a7","#a18ae6","#e1d1ff"};break;
            case SNOW: colors=light?new String[]{"#e1edf3","#c1e1ef","#83c3e0","#3c92b8","#176785"}:new String[]{"#24384a","#315a74","#427fa1","#75b8db","#c8efff"};break;
            case FIRE: colors=light?new String[]{"#fff0e5","#fecba1","#fb923c","#ea580c","#9a3412"}:new String[]{"#3a261f","#6c3520","#a04413","#ea580c","#ffd3a8"};break;
            default: colors=light?new String[]{"#eee9fc","#d6c4f9","#ad89ef","#8654ed","#6733c7"}:new String[]{"#303545","#534277","#7654b4","#9871e8","#c4a4ff"};break;
        }
        return Color.parseColor(colors[level]);
    }
    private boolean pixelMotion(){return prefs.getBoolean("pixel_motion",true);}
    private boolean pixelPet(){return prefs.getBoolean("pixel_pet",false);}
    private boolean pixelEffects(){return prefs.getBoolean("pixel_effects",true)&&element!=MobilePalette.Element.CLASSIC;}
    private void companion(){
        if(!pixelPet()&&!pixelEffects())return;
        LinearLayout c=card();c.setPadding(dp(12),dp(9),dp(12),dp(8));
        if(pixelPet())c.addView(text(tr("Seu companheiro"),14,palette.text,true));
        MobilePixelView stage=new MobilePixelView(this,element,palette,false,pixelPet(),pixelEffects(),pixelMotion());
        c.addView(stage,new LinearLayout.LayoutParams(-1,dp(pixelPet()?84:34)));
        if(pixelPet()&&pixelMotion())c.addView(text("Toque para brincar · arraste para mover",11,palette.muted,false));
        addCard(c);
    }
    private void pixelSettings(){
        LinearLayout c=card();c.addView(text(tr("Animações e mascote"),18,palette.text,true));spacer(c,8);
        pixelToggle(c,"Slime Pet","pixel_pet",false);
        pixelToggle(c,"Efeitos elementais","pixel_effects",true);
        pixelToggle(c,"Animações da interface","pixel_motion",true);
        spacer(c,4);c.addView(text(tr("O mascote fica em uma área reservada no Início e no Focus. As animações respeitam a preferência de movimento do Android."),12,palette.muted,false));addCard(c);
    }
    private void pixelToggle(LinearLayout c,String title,String key,boolean fallback){
        android.widget.Switch sw=new android.widget.Switch(this);sw.setText(title);sw.setTextSize(14);sw.setTextColor(palette.text);sw.setMinHeight(dp(48));sw.setChecked(prefs.getBoolean(key,fallback));sw.setOnCheckedChangeListener((b,v)->{prefs.edit().putBoolean(key,v).apply();refreshKeepScroll();});c.addView(sw,new LinearLayout.LayoutParams(-1,-2));
    }
    private void askTimerPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("timer_permission_asked",false)){prefs.edit().putBoolean("timer_permission_asked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},410);}}
    private void updateOutsideTimer(){if(localMaintenance||!syncVisible||!storageOk)return;if(activeFocus!=null||freeFocus!=null){FocusForeground.ensure(this);askTimerPermission();}else if(FocusForeground.started)stopService(new android.content.Intent(this,FocusForeground.class));}
    private void timerPreference(LinearLayout parent,String label,String key,boolean fallback){
        android.widget.Switch sw=new android.widget.Switch(this);sw.setText(label);sw.setTextColor(palette.text);sw.setMinimumHeight(dp(48));sw.setChecked(prefs.getBoolean(key,fallback));sw.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(key,on).apply());parent.addView(sw);
    }
    private void notificationSettings(){
        LinearLayout alerts=card();alerts.addView(text(updateText("Notificações de foco","Focus notifications"),18,palette.text,true));spacer(alerts,6);
        android.app.NotificationManager nm=getSystemService(android.app.NotificationManager.class);
        alerts.addView(text(nm.areNotificationsEnabled()?updateText("Notificações permitidas no Android.","Notifications allowed in Android."):updateText("Notificações bloqueadas no Android.","Notifications blocked in Android."),13,palette.muted,false));
        timerPreference(alerts,updateText("Avisar ao concluir o foco","Notify when focus completes"),"timer.alert.focus",true);
        timerPreference(alerts,updateText("Avisar ao concluir o descanso","Notify when break completes"),"timer.alert.rest",true);
        timerPreference(alerts,updateText("Som de conclusão","Completion sound"),"timer.alert.sound",true);
        alerts.addView(action(updateText("Permissões e canais do Android","Android permissions and channels"),false,()->{
            MobileTimerAlerts.channels(this);
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("timer.permission.manual",false)){prefs.edit().putBoolean("timer.permission.manual",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},410);}
            else startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
        }));spacer(alerts,6);alerts.addView(text(updateText("O volume e o modo Não perturbe seguem as configurações do Android.","Volume and Do Not Disturb follow Android settings."),12,palette.muted,false));addCard(alerts);
    }
    private void settingsMenu(boolean clearSearch){
        settingsSection=null;if(clearSearch)settingsQuery="";
        if(page==MobilePage.SETTINGS){render();scroll.scrollTo(0,0);}else go(MobilePage.SETTINGS);
    }
    private void openSettingsSection(MobileSettingsIndex.Section section){
        View focused=getCurrentFocus();
        if(focused!=null){android.view.inputmethod.InputMethodManager im=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(im!=null)im.hideSoftInputFromWindow(focused.getWindowToken(),0);focused.clearFocus();}
        if(section==MobileSettingsIndex.Section.SYNC){settingsSection=null;go(MobilePage.SYNC);return;}settingsSection=section;if(page==MobilePage.SETTINGS){render();scroll.scrollTo(0,0);}else go(MobilePage.SETTINGS);
    }
    private void settings(){
        if(settingsSection==null){
            LinearLayout searchCard=card();searchCard.setPadding(dp(12),dp(8),dp(12),dp(8));
            LinearLayout searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);
            EditText search=new EditText(this);search.setSingleLine(true);search.setInputType(InputType.TYPE_CLASS_TEXT);search.setTextSize(15);search.setTextColor(palette.text);search.setHintTextColor(palette.muted);search.setBackgroundColor(Color.TRANSPARENT);
            search.setHint(updateText("Buscar nas configurações…","Search settings…"));search.setText(settingsQuery);search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});search.setContentDescription(updateText("Buscar nas configurações","Search settings"));search.setMinimumHeight(dp(48));search.setPadding(dp(4),dp(4),dp(4),dp(4));
            searchRow.addView(icon(android.R.drawable.ic_menu_search,22,palette.muted));searchRow.addView(search,new LinearLayout.LayoutParams(0,-2,1));
            TextView clear=action("×",false,()->search.setText(""));clear.setContentDescription(updateText("Limpar busca","Clear search"));searchRow.addView(clear,new LinearLayout.LayoutParams(dp(48),dp(48)));searchCard.addView(searchRow);addCard(searchCard);
            LinearLayout results=column();content.addView(results,new LinearLayout.LayoutParams(-1,-2));
            Runnable show=()->{clear.setVisibility(settingsQuery.isEmpty()?View.INVISIBLE:View.VISIBLE);settingsResults(results);};
            search.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){settingsQuery=s.toString();show.run();}
                public void afterTextChanged(android.text.Editable s){}
            });show.run();
            return;
        }
        content.addView(action(updateText("‹ Todas as configurações","‹ All settings"),false,()->settingsMenu(false)));spacer(content,12);
        switch(settingsSection){
            case GENERAL:settingsGeneral();break;
            case APPEARANCE:settingsAppearance();break;
            case FOCUS:settingsFocus();break;
            case NOTIFICATIONS:notificationSettings();break;
            case SYNC:settingsSync();break;
            case DATA:settingsData();break;
            case ABOUT:settingsAbout();break;
        }
    }
    private String settingsStatus(MobileSettingsIndex.Section section){
        switch(section){
            case GENERAL:return isEnglishUi()?"English (US)":"Português (Brasil)";
            case APPEARANCE:return themeName(element)+" · "+updateText(light?"Claro":"Escuro",light?"Light":"Dark");
            case FOCUS:return duration(false)+" / "+duration(true)+" min";
            case NOTIFICATIONS:return getSystemService(android.app.NotificationManager.class).areNotificationsEnabled()?updateText("Permitidas","Allowed"):updateText("Bloqueadas","Blocked");
            case SYNC:return prefs.getBoolean("auto_sync",false)?updateText("Automática","Automatic"):updateText("Modo local / pausada","Local / paused");
            case ABOUT:return "v"+GitHubUpdates.version(this);
            default:return "";
        }
    }
    private void settingsResults(LinearLayout results){
        results.removeAllViews();List<MobileSettingsIndex.Section> matches=MobileSettingsIndex.search(settingsQuery);
        if(matches.isEmpty()){
            LinearLayout empty=card();empty.addView(text(updateText("Nenhum resultado","No results"),17,palette.text,true));spacer(empty,6);empty.addView(text(updateText("Tente outro termo, como tema, backup ou som.","Try another term, such as theme, backup or sound."),14,palette.muted,false));results.addView(empty);return;
        }
        for(MobileSettingsIndex.Section section:matches){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(12),dp(12),dp(12));row.setMinimumHeight(dp(80));row.setBackground(ripple(palette.panel,14,palette.border));row.setFocusable(true);
            LinearLayout mark=column();mark.setGravity(Gravity.CENTER);mark.setBackground(shape(palette.selected,12,0));mark.addView(icon(resourceId("drawable",section.icon),23,palette.accent));
            row.addView(mark,new LinearLayout.LayoutParams(dp(44),dp(44)));
            LinearLayout words=column();words.setPadding(dp(12),0,dp(5),0);words.addView(text(section.title(isEnglishUi()),16,palette.text,true));words.addView(text(section.detail(isEnglishUi()),12,palette.muted,false));
            String status=settingsStatus(section);if(!status.isEmpty()){spacer(words,3);words.addView(text(status,12,palette.accent,true));}
            row.addView(words,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("›",25,palette.muted,false);row.addView(arrow);row.setContentDescription(section.title(isEnglishUi())+", "+section.detail(isEnglishUi())+(status.isEmpty()?"":", "+status));
            row.setOnClickListener(v->openSettingsSection(section));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);results.addView(row,lp);
        }
    }
    private void settingsGeneral(){
        LinearLayout language=card();language.addView(text(updateText("Idioma","Language"),18,palette.text,true));spacer(language,8);LinearLayout langs=new LinearLayout(this);boolean en=isEnglishUi();
        choice(langs,"Português (Brasil)",!en,()->{prefs.edit().putString("ui.language","pt").apply();refreshKeepScroll();});
        choice(langs,"English (US)",en,()->{prefs.edit().putString("ui.language","en").apply();refreshKeepScroll();});language.addView(langs);addCard(language);
        LinearLayout cats=card();cats.addView(text(updateText("Categorias","Categories"),18,palette.text,true));spacer(cats,6);cats.addView(text(updateText("Gerencie nomes, cores e ícones das categorias de tarefas e objetivos.","Manage names, colors and icons for task and goal categories."),13,palette.muted,false));spacer(cats,10);
        TextView manage=action(updateText("Gerenciar categorias","Manage categories"),false,this::manageCategories);manage.setEnabled(storageOk);manage.setAlpha(storageOk?1f:.45f);cats.addView(manage);addCard(cats);
        if(!storageOk)storageError();
    }
    private String themeName(MobilePalette.Element theme){
        switch(theme){case SNOW:return updateText("Neve","Snow");case FIRE:return updateText("Fogo","Fire");case COSMIC:return updateText("Cósmico","Cosmic");default:return updateText("Clássico","Classic");}
    }
    private void settingsAppearance(){
        LinearLayout appearance=card();appearance.addView(text(updateText("Modo de exibição","Display mode"),18,palette.text,true));spacer(appearance,8);
        LinearLayout modes=new LinearLayout(this);choice(modes,updateText("Escuro","Dark"),!light,()->changeAppearance(element,false));choice(modes,updateText("Claro","Light"),light,()->changeAppearance(element,true));appearance.addView(modes);spacer(appearance,16);
        appearance.addView(text(updateText("Temas elementais","Elemental themes"),16,palette.text,true));spacer(appearance,8);
        MobilePalette.Element[] es=MobilePalette.Element.values();
        for(int i=0;i<es.length;i+=2){
            LinearLayout row=new LinearLayout(this);
            for(int j=i;j<Math.min(es.length,i+2);j++){
                MobilePalette.Element e=es[j];MobilePalette sample=MobilePalette.of(e,light);boolean selected=element==e;
                LinearLayout tile=column();tile.setPadding(dp(10),dp(10),dp(10),dp(10));tile.setBackground(ripple(sample.panel,12,selected?sample.accent:sample.border));tile.setFocusable(true);tile.setSelected(selected);
                LinearLayout preview=new LinearLayout(this);preview.setGravity(Gravity.CENTER_VERTICAL);preview.setPadding(dp(6),dp(6),dp(6),dp(6));preview.setBackground(shape(sample.bg,8,sample.border));
                View dot=new View(this);dot.setBackground(shape(sample.accent,12,0));preview.addView(dot,new LinearLayout.LayoutParams(dp(18),dp(18)));LinearLayout lines=column();lines.setPadding(dp(6),0,0,0);View line=new View(this);line.setBackground(shape(sample.text,4,0));lines.addView(line,new LinearLayout.LayoutParams(-1,dp(5)));spacer(lines,4);View line2=new View(this);line2.setBackground(shape(sample.muted,3,0));lines.addView(line2,new LinearLayout.LayoutParams(dp(30),dp(4)));preview.addView(lines,new LinearLayout.LayoutParams(0,-2,1));tile.addView(preview);spacer(tile,8);
                tile.addView(text((selected?"✓  ":"")+themeName(e),14,sample.text,true));tile.setContentDescription(themeName(e)+(selected?updateText(", selecionado",", selected"):""));
                tile.setOnClickListener(v->changeAppearance(e,light));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(j>i)lp.setMarginStart(dp(8));row.addView(tile,lp);
            }appearance.addView(row);spacer(appearance,8);
        }
        addCard(appearance);pixelSettings();
    }
    private void settingsFocus(){
        LinearLayout c=card();c.addView(text(updateText("Durações padrão","Default durations"),18,palette.text,true));spacer(c,12);
        LinearLayout row=new LinearLayout(this);metric(row,updateText("Foco","Focus"),resourceId("drawable","ff_focus"),duration(false)+" min");metric(row,updateText("Descanso","Break"),resourceId("drawable","ff_calendar"),duration(true)+" min");c.addView(row);spacer(c,10);
        if(sharedFocusDuration()){c.addView(text(updateText("Definidas no PC","Set on the PC"),13,palette.muted,false));}
        else{TextView edit=ui.button(updateText("Personalizar","Custom"),false,this::durationDialog);edit.setEnabled(canEditFocus());edit.setAlpha(edit.isEnabled()?1f:.45f);c.addView(edit);}
        addCard(c);
    }
    private void settingsSync(){
        LinearLayout c=card();c.addView(text(updateText("Dispositivos e sincronização","Devices and sync"),18,palette.text,true));spacer(c,6);
        boolean paired=pairState!=null&&pairState.paired&&!pairReadError,enabled=prefs.getBoolean("auto_sync",false);
        c.addView(text(paired?updateText("Computador pareado","Computer paired"):updateText("Nenhum computador pareado","No computer paired"),16,palette.accent,true));spacer(c,5);
        c.addView(text(enabled?updateText("Sincronização automática ativada.","Automatic sync enabled."):updateText("Sincronização automática desativada.","Automatic sync disabled."),13,palette.muted,false));spacer(c,10);
        c.addView(action(updateText("Abrir central de sincronização","Open sync center"),true,()->go(MobilePage.SYNC)));addCard(c);
    }
    private void settingsData(){
        if(!storageOk){storageError();return;}
        backupSettings();spacer(content,6);section(updateText("Gerenciamento de dados","Data management"));resetSettings();
    }
    private void settingsAbout(){
        boolean dev=ApkUpdates.isDev(this);
        LinearLayout c=card();c.addView(text("FocusFlow Mobile",22,palette.text,true));spacer(c,4);c.addView(text(updateText("Versão instalada: ","Installed version: ")+GitHubUpdates.version(this)+(dev?" · DEV 079":""),14,palette.accent,true));spacer(c,6);
        c.addView(text(dev?updateText("Canal de desenvolvimento · atualizações pelo BAT.","Development channel · updates via BAT."):updateText("Canal oficial · GitHub Releases.","Official channel · GitHub Releases."),13,palette.muted,false));spacer(c,10);
        c.addView(action(updateText("Verificar atualizações","Check for updates"),true,()->checkPublicRelease(true)));spacer(c,6);
        c.addView(text(dev?updateText("As atualizações de desenvolvimento não substituem uma release oficial.","Development updates do not replace an official release."):updateText("Verificação automática a cada 30 minutos enquanto o app está aberto.","Automatic checks every 30 minutes while the app is open."),12,palette.muted,false));addCard(c);
        LinearLayout repo=card();repo.addView(text(updateText("Código aberto","Open source"),18,palette.text,true));spacer(repo,8);repo.addView(text("GitHub · "+GitHubUpdates.REPO,13,palette.muted,false));spacer(repo,8);
        repo.addView(action(updateText("Repositório GitHub","GitHub repository"),false,()->settingsOpenUrl("https://github.com/"+GitHubUpdates.REPO)));spacer(repo,8);
        repo.addView(action(updateText("Licença MIT","MIT license"),false,()->settingsOpenUrl("https://github.com/"+GitHubUpdates.REPO+"/blob/main/LICENSE")));addCard(repo);
    }
    private void settingsOpenUrl(String url){
        try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,updateText("Navegador indisponível.","Browser unavailable."),Toast.LENGTH_SHORT).show();}
    }

    private static final String LAN_PERMISSION="android.permission.ACCESS_LOCAL_NETWORK";
    private void resetSettings(){
        if(!storageOk)return;
        MobileSyncWire.Event pending=database.pendingReset();
        if(pending!=null)infoCard(tr("Atualização completa pendente"),"Há uma nova cópia do computador.",resourceId("drawable","ff_sync"),"Atualizar dados",()->confirmReset(pending));
        infoCard(tr("Limpeza de dados"),"Apague os dados deste celular e comece do zero, mesmo sem PC.",resourceId("drawable","ff_sync"),"Limpar dados",this::requestReset);
    }
    private void confirmReset(MobileSyncWire.Event e){
        if(replacementPromptOpen)return;
        replacementPromptOpen=true;
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("Usar a nova cópia do PC?")).setMessage("Os dados ativos do celular serão substituídos, inclusive uma sessão ativa e alterações locais ainda não enviadas. O diário anterior será preservado. A substituição só ocorre após validar o arquivo completo.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Atualizar"),(d,w)->startSnapshot(e.id)).create();
        dialog.setOnDismissListener(d->replacementPromptOpen=false);dialog.show();
    }
    private void requestReset(){
        readPairing();boolean paired=pairState!=null&&pairState.paired&&!pairReadError;
        if(paired){new AlertDialog.Builder(this).setTitle(tr("Limpar dados")).setItems(new String[]{"Somente neste celular","Solicitar limpeza em todos os dispositivos"},(d,w)->{if(w==0)confirmLocalReset();else requestGlobalReset();}).setNegativeButton(tr("Cancelar"),null).show();}
        else confirmLocalReset();
    }
    private void requestGlobalReset(){new AlertDialog.Builder(this).setTitle(tr("Solicitar limpeza geral?")).setMessage("A limpeza de todos os dispositivos precisa ser autorizada no computador. Os dados não serão apagados até essa confirmação.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Solicitar"),(d,w)->{
        if(!PAIR_BUSY.compareAndSet(false,true)){Toast.makeText(this,"Sincronização em andamento. Tente novamente.",Toast.LENGTH_SHORT).show();return;}
        try{database.requestReset(deviceId);syncMessage="Limpeza solicitada. Confirme no PC.";prefs.edit().putBoolean("auto_sync",true).apply();refreshKeepScroll();}catch(RuntimeException ex){saveError();}finally{PAIR_BUSY.set(false);}kickSync();
    }).show();}
    private void confirmLocalReset(){new AlertDialog.Builder(this).setTitle(tr("Limpar somente este celular?")).setMessage("Tarefas, objetivos, histórico, cronômetro e registros de sincronização locais serão apagados definitivamente. O computador não será alterado. O vínculo será removido para que os dados antigos não voltem automaticamente. Temas e preferências locais serão preservados.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Limpar"),(d,w)->beginLocalReset()).show();}
    private boolean localMaintenance;
    private long connectionEpoch;
    private void beginLocalReset(){beginLocalMaintenance(true);}
    private void clearConnectionStatus(){
        verifiedData=0;dataExchangeHealthy=false;lastDataExchange=0;syncProblem=false;syncDelay=100;
        addingDevice=false;nearbyPeers=new ArrayList<>();nearbyScanning=false;
        snapshotAttempted=false;nextReplacementAttempt=0;lastReplacementPrompt=null;
    }
    private void beginLocalMaintenance(boolean erase){
        if(localMaintenance)return;
        localMaintenance=true;connectionEpoch++;
        // Stop scheduling new exchanges before cancelling the current socket.
        prefs.edit().putBoolean("auto_sync",false).apply();clearConnectionStatus();stopNearby();MobileSyncJob.disconnect();
        if(directOfferDialog!=null)directOfferDialog.dismiss();if(directCodeDialog!=null)directCodeDialog.cancel();
        if(erase)stopService(new android.content.Intent(this,FocusForeground.class));
        android.app.ProgressDialog progress=new android.app.ProgressDialog(this);progress.setMessage(erase?"Limpando dados locais…":"Desconectando computador…");progress.setCancelable(false);progress.show();
        finishLocalMaintenance(erase,progress,android.os.SystemClock.elapsedRealtime()+30000);
    }
    private void finishLocalMaintenance(boolean erase,android.app.ProgressDialog progress,long deadline){
        if(isDestroyed()||isFinishing()){progress.dismiss();localMaintenance=false;return;}
        if(!PAIR_BUSY.compareAndSet(false,true)){
            if(android.os.SystemClock.elapsedRealtime()<deadline){timerHandler.postDelayed(()->finishLocalMaintenance(erase,progress,deadline),150);return;}
            localMaintenance=false;progress.dismiss();refreshKeepScroll();Toast.makeText(this,"Sincronização pausada. Tente novamente.",Toast.LENGTH_LONG).show();return;
        }
        final android.content.Context app=getApplicationContext();final String owner=deviceId;
        PAIR_WORK.execute(()->{
            String next=owner;Exception failure=null;
            try{
                // The previous sync job has released PAIR_BUSY. No network is needed.
                MobileSyncJob.disconnect();PairingVault.clear(app);MobileTime.clear(app);
                if(!erase){try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}}
                if(erase){try(MobileDatabase db=new MobileDatabase(app)){next=db.clearLocal(owner);}
                    app.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("device_id",next).putBoolean("next_rest",false).putBoolean("auto_sync",false).apply();}
            }catch(Exception ex){failure=ex;android.util.Log.e("FocusFlow",erase?"Falha na limpeza local":"Falha ao esquecer computador",ex);}
            final String identity=next;final Exception error=failure;
            runOnUiThread(()->{
                PAIR_BUSY.set(false);localMaintenance=false;
                if(isDestroyed()||isFinishing())return;
                progress.dismiss();deviceId=identity;readPairing();clearConnectionStatus();
                syncMessage=error==null?(erase?"Dados locais limpos":"Computador desconectado"):"Operação não concluída";
                pairMessage="";
                if(erase&&error==null){prefs.edit().remove(OVERDUE_DISMISSED).remove(REVIEW_WEEK).remove(REVIEW_MASK).apply();compactSections.clear();showConflicts=false;conflictOffset=0;goalQuery="";goalCategory="";goalDetailId=null;taskStatus=1;taskListLimit=60;taskQuery="";taskCategory="";taskPriority="";selectedDate=null;clearHistoryFilters();setPreparedLink("","");focusOverride=0;restOverride=0;}
                refreshKeepScroll();
                if(error==null)Toast.makeText(this,erase?"Dados locais limpos. Celular desconectado.":"Computador desconectado. Dados locais preservados.",Toast.LENGTH_LONG).show();
                else new AlertDialog.Builder(this).setTitle(erase?"Não foi possível limpar":"Não foi possível desconectar").setMessage("A sincronização foi pausada. Confira seus dados e tente novamente.\n"+error.getClass().getSimpleName()).setPositiveButton("OK",null).show();
            });
        });
    }
    private volatile boolean syncVisible;
    private NearbyDevices.Responder nearbyResponder;
    private long nextNearbyAttempt,nearbyEpoch;
    private boolean nearbyStarting;
    private static final java.util.concurrent.ExecutorService NEARBY_WORK=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"FocusFlow-nearby-control");t.setDaemon(true);return t;});
    private void startNearby(){
        if(nearbyResponder!=null||nearbyStarting||localMaintenance||!storageOk||!syncVisible||!lanAllowed()||!prefs.getBoolean("auto_sync",false))return;
        long now=android.os.SystemClock.elapsedRealtime();if(now<nextNearbyAttempt)return;nextNearbyAttempt=now+5000;
        final long epoch=++nearbyEpoch;final UUID owner=UUID.fromString(deviceId);nearbyStarting=true;
        NEARBY_WORK.execute(()->{NearbyDevices.Responder created=null;try{created=new NearbyDevices.Responder(owner,Build.MANUFACTURER+" "+Build.MODEL,NearbyDevices.MOBILE,(pc,address)->runOnUiThread(()->{if(epoch==nearbyEpoch)incomingDirect(pc,address);}));}catch(Exception e){android.util.Log.w("FocusFlow","Descoberta indisponível",e);}
            final NearbyDevices.Responder result=created;runOnUiThread(()->{if(epoch!=nearbyEpoch||!syncVisible||isDestroyed()||isFinishing()||!prefs.getBoolean("auto_sync",false)){if(result!=null)NEARBY_WORK.execute(result::close);return;}nearbyStarting=false;nearbyResponder=result;});});
    }
    private void stopNearby(){nextNearbyAttempt=0;nearbyEpoch++;nearbyStarting=false;NearbyDevices.Responder old=nearbyResponder;nearbyResponder=null;if(old!=null)NEARBY_WORK.execute(old::close);}
    private boolean syncDetailsExpanded=false,addingDevice=false,showConflicts=false;
    private java.util.List<NearbyDevices.Peer> nearbyPeers=new java.util.ArrayList<>();
    private boolean nearbyScanning=false;
    private void scanNearby(){if(nearbyScanning)return;nearbyScanning=true;final long epoch=connectionEpoch;refreshKeepScroll();new Thread(()->{try{var peers=NearbyDevices.scan(NearbyDevices.PC);runOnUiThread(()->{if(epoch!=connectionEpoch)return;nearbyScanning=false;if(isFinishing()||isDestroyed())return;nearbyPeers=peers;if(page==MobilePage.SYNC)refreshKeepScroll();});}catch(Exception e){runOnUiThread(()->{if(epoch!=connectionEpoch)return;nearbyScanning=false;if(!isDestroyed()&&!isFinishing()){if(page==MobilePage.SYNC)refreshKeepScroll();Toast.makeText(this,"Busca indisponível",Toast.LENGTH_SHORT).show();}});}},"FocusFlow-nearby-scan").start();}
    private boolean directOfferOpen;private long lastDirectOffer;private AlertDialog directOfferDialog,directCodeDialog;
    private void incomingDirect(UUID pc,java.net.InetAddress address){
        if(!syncVisible||isDestroyed()||isFinishing()||nearbyResponder==null||directOfferOpen||PAIR_BUSY.get()||android.os.SystemClock.elapsedRealtime()-lastDirectOffer<5000&&lastDirectOffer!=0)return;
        readPairing();if(pairReadError||pairState!=null&&pairState.paired)return;
        lastDirectOffer=android.os.SystemClock.elapsedRealtime();directOfferOpen=true;
        String name="Computador próximo";for(var p:nearbyPeers)if(p.id.equals(pc)){name=p.name;break;}
        final String display=name;
        AlertDialog d=new AlertDialog.Builder(this).setTitle(tr("Pedido de conexão")).setMessage(display+" deseja se conectar. Aceite apenas se você iniciou o pedido no PC.").setNegativeButton(tr("Recusar"),null).setPositiveButton(tr("Aceitar"),(a,b)->beginDirect(pc,address,display)).create();directOfferDialog=d;d.setOnDismissListener(a->{directOfferOpen=false;directOfferDialog=null;});d.show();
    }
    private void connectNearby(NearbyDevices.Peer peer){beginDirect(peer.id,peer.address,peer.name);}
    private void beginDirect(UUID pc,java.net.InetAddress address,String name){
        readPairing();if(pairReadError||pairState!=null&&(pairState.paired||pc!=null&&!pairState.desktop.equals(pc))){Toast.makeText(this,updateText("Confira ou remova o vínculo anterior antes de conectar outro.","Check or remove the previous pairing before connecting another PC."),Toast.LENGTH_LONG).show();return;}
        if(!storageOk||!syncVisible||!PAIR_BUSY.compareAndSet(false,true)){Toast.makeText(this,tr("Aguarde a sincronização"),Toast.LENGTH_SHORT).show();return;}
        pairMessage=updateText("Solicitando conexão…","Requesting connection…");if(page==MobilePage.SYNC)refreshKeepScroll();
        final android.content.Context app=getApplicationContext();final UUID owner=UUID.fromString(deviceId);
        PAIR_WORK.execute(()->{DirectPairClient attempt=null;try{
            attempt=pc==null?DirectPairClient.atAddress(owner,address):new DirectPairClient(pc,owner,address);
            PairingVault.State old=PairingVault.read(app);
            if(old!=null){if(!old.owner.equals(owner)||!old.desktop.equals(attempt.pc)||old.paired)throw new java.io.IOException("Vínculo anterior diferente");if(attempt.pin!=null&&!java.security.MessageDigest.isEqual(attempt.pin,old.pin))throw new java.io.IOException("Identidade mudou");attempt.pin=old.pin.clone();}
            attempt.begin();DirectPairClient ready=attempt;runOnUiThread(()->{if(!syncVisible||isDestroyed()||isFinishing()){cancelDirect(ready);return;}showDirectCode(ready,name);});
        }catch(Exception ex){if(attempt!=null)attempt.cancel();runOnUiThread(()->finishDirect(updateText("Não foi possível conectar. Confira o IP exibido no PC, a rede local e o firewall.","Could not connect. Check the IP shown on the PC, local network and firewall.")));}});
    }
    private void beginDiscovery(){
        if(!storageOk||PAIR_BUSY.get())return;
        withLan(()->{prefs.edit().putBoolean("auto_sync",true).apply();addingDevice=true;pairMessage="";startNearby();scanNearby();refreshKeepScroll();});
    }
    private boolean manualAddressBusy;
    private void manualAddress(){
        readPairing();boolean paired=pairedComputer();
        LinearLayout body=column();body.addView(text(updateText("Digite o endereço IPv4 exibido em Sincronização no FocusFlow Desktop.","Enter the IPv4 address shown in Sync on FocusFlow Desktop."),14,palette.muted,false));spacer(body,10);
        EditText ip=focusInput("192.168.1.10",paired?pairState.host:"",15,false);ip.setInputType(InputType.TYPE_CLASS_PHONE);body.addView(ip);
        TextView error=text("",13,light?0xffad2828:0xffff8585,true);body.addView(error);error.setVisibility(View.GONE);
        final android.app.Dialog[] dlg={null};dlg[0]=focusModal(paired?updateText("Atualizar endereço do PC","Update PC address"):updateText("Conectar por endereço IP","Connect by IP address"),body,tr("Fechar"),null,tr("Conectar"),()->{
            java.net.InetAddress address;try{address=MobilePairing.ipv4(ip.getText().toString().trim());if(!address.isSiteLocalAddress())throw new IllegalArgumentException();}catch(Exception ex){error.setText(updateText("Informe um IPv4 privado válido.","Enter a valid private IPv4 address."));error.setVisibility(View.VISIBLE);return;}
            dlg[0].dismiss();withLan(()->{if(paired)repairAddress(address);else{prefs.edit().putBoolean("auto_sync",true).apply();startNearby();beginDirect(null,address,address.getHostAddress());}});
        });
    }
    private void repairAddress(java.net.InetAddress address){
        if(manualAddressBusy||localMaintenance||SNAPSHOT_BUSY.get())return;manualAddressBusy=true;MobileSyncJob.disconnect();
        pairMessage=updateText("Testando o endereço…","Testing address…");refreshKeepScroll();waitAddress(address,android.os.SystemClock.elapsedRealtime()+10000);
    }
    private void waitAddress(java.net.InetAddress address,long deadline){
        if(isDestroyed()||isFinishing()||localMaintenance){manualAddressBusy=false;return;}
        if(!PAIR_BUSY.compareAndSet(false,true)){
            if(android.os.SystemClock.elapsedRealtime()<deadline){timerHandler.postDelayed(()->waitAddress(address,deadline),200);return;}
            manualAddressBusy=false;pairMessage=updateText("Aguarde a troca de dados e tente novamente.","Please wait for data exchange and try again.");refreshKeepScroll();return;
        }
        final android.content.Context app=getApplicationContext();final UUID owner=UUID.fromString(deviceId);
        PAIR_WORK.execute(()->{boolean ok=false;try{
            PairingVault.State old=PairingVault.read(app);if(old==null||!old.paired||!old.owner.equals(owner))throw new java.io.IOException("Vínculo indisponível");
            java.net.InetSocketAddress endpoint=new java.net.InetSocketAddress(address,43988);
            MobilePairing.ping(endpoint,owner,old.desktop,old.pin,old.token);PairingVault.save(app,old.confirmed(endpoint));ok=true;
        }catch(Exception ignored){}final boolean connected=ok;PAIR_BUSY.set(false);runOnUiThread(()->{
            manualAddressBusy=false;if(isDestroyed()||isFinishing())return;readPairing();
            pairMessage=connected?updateText("Endereço atualizado. Vínculo preservado.","Address updated. Pairing preserved."):updateText("Não foi possível autenticar nesse endereço. O vínculo anterior foi preservado.","Could not authenticate at that address. Previous pairing preserved.");
            if(connected){prefs.edit().putBoolean("auto_sync",true).apply();dataExchangeHealthy=false;syncDelay=100;kickSync();}
            refreshKeepScroll();Toast.makeText(this,pairMessage,Toast.LENGTH_LONG).show();
        });});
    }
    private void showDirectCode(DirectPairClient attempt,String name){
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("Confirmar conexão")).setMessage(name+"\n\n"+attempt.code+"\n\nConfira se o código é igual no PC. Aceite nos dois aparelhos para compartilhar seus dados.").setNegativeButton(tr("Recusar"),(d,w)->cancelDirect(attempt)).setPositiveButton(tr("Aceitar"),(d,w)->waitDirect(attempt)).create();dialog.setOnCancelListener(d->cancelDirect(attempt));directCodeDialog=dialog;dialog.setOnDismissListener(d->{if(directCodeDialog==dialog)directCodeDialog=null;});dialog.show();timerHandler.postDelayed(()->{if(directCodeDialog==dialog&&dialog.isShowing())dialog.cancel();},110000);
    }
    private void cancelDirect(DirectPairClient attempt){PAIR_WORK.execute(()->{attempt.cancel();runOnUiThread(()->finishDirect("Pedido cancelado."));});}
    private void finishDirect(String message){PAIR_BUSY.set(false);if(isDestroyed()||isFinishing())return;pairMessage=message;if(page==MobilePage.SYNC)refreshKeepScroll();Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void waitDirect(DirectPairClient attempt){
        pairMessage="Aguardando autorização do PC…";if(page==MobilePage.SYNC)refreshKeepScroll();
        PAIR_WORK.execute(()->{try{long deadline=android.os.SystemClock.elapsedRealtime()+110000;while(syncVisible&&android.os.SystemClock.elapsedRealtime()<deadline){MobilePairing.Ticket ticket=attempt.poll();if(ticket!=null){runOnUiThread(()->{if(!syncVisible||isDestroyed()||isFinishing()){cancelDirect(attempt);return;}PAIR_BUSY.set(false);runPairing(ticket);});return;}Thread.sleep(800);}attempt.cancel();runOnUiThread(()->finishDirect("Pedido expirado ou interrompido."));}catch(Exception e){attempt.cancel();runOnUiThread(()->finishDirect("Pedido recusado, expirado ou conexão interrompida."));}});
    }
    private String syncMessage="Aguardando sincronização";
    private long syncDelay=100;
    private long lastDataExchange=0;
    private boolean dataExchangeHealthy=false;
    private int verifiedData=0;
    private final Runnable syncTick=new Runnable(){public void run(){if(!syncVisible||isDestroyed())return;if(snapshotDialog!=null&&!SNAPSHOT_BUSY.get()){closeSnapshotProgress();refreshKeepScroll();}if(prefs.getBoolean("auto_sync",false)&&nearbyResponder==null&&lanAllowed())startNearby();if(prefs.getBoolean("auto_sync",false)&&storageOk&&pairState!=null&&pairState.paired&&!pairReadError&&lanAllowed())startSync();timerHandler.removeCallbacks(this);timerHandler.postDelayed(this,categoryBusy?500:syncDelay);}};
    private boolean lanAllowed(){return Build.VERSION.SDK_INT<37||getApplicationInfo().targetSdkVersion<37||checkSelfPermission(LAN_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
    private void kickSync(){verifiedData=0;if(syncVisible&&prefs.getBoolean("auto_sync",false)&&lanAllowed()){timerHandler.removeCallbacks(syncTick);timerHandler.post(syncTick);}}
    private android.app.ProgressDialog snapshotDialog;
    private boolean snapshotAttempted;
    private long nextReplacementAttempt;
    private String lastReplacementPrompt;
    private boolean replacementPromptOpen;
    private static final java.util.concurrent.atomic.AtomicBoolean SNAPSHOT_BUSY=new java.util.concurrent.atomic.AtomicBoolean();
    private void showSnapshotProgress(){if(isFinishing()||isDestroyed()||snapshotDialog!=null)return;snapshotDialog=new android.app.ProgressDialog(this);snapshotDialog.setTitle(tr("Sincronizando seus dados"));snapshotDialog.setMessage("Transferindo e verificando arquivo completo…");snapshotDialog.setIndeterminate(true);snapshotDialog.setCancelable(false);snapshotDialog.show();}
    private void closeSnapshotProgress(){if(snapshotDialog!=null){snapshotDialog.dismiss();snapshotDialog=null;}}
    private boolean dataChoiceOpen;
    private void confirmSnapshot(){showDataChoice(false);}
    private void showDataChoice(boolean initial){
        if(dataChoiceOpen||localMaintenance||SNAPSHOT_BUSY.get())return;
        if(initial&&!database.hasLocalRecords()){startSnapshot(null,MobileMerge.EMPTY);return;}
        dataChoiceOpen=true;
        prefs.edit().putBoolean("auto_sync",false).apply();MobileSyncJob.disconnect();
        // Use our own layout rather than Android's flat single-line selection list.
        android.app.Dialog dialog=new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout panel=column();
        panel.setPadding(dp(16),dp(22),dp(16),dp(16));
        panel.setBackground(shape(palette.panel,20,palette.border));
        ImageView syncIcon=icon(resourceId("drawable","ff_sync"),32,palette.accent);
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(32),dp(32));
        iconParams.gravity=Gravity.CENTER_HORIZONTAL;
        panel.addView(syncIcon,iconParams);
        spacer(panel,14);
        TextView title=text("Como deseja sincronizar?",18,palette.text,true);
        title.setGravity(Gravity.CENTER);
        panel.addView(title,new LinearLayout.LayoutParams(-1,-2));
        spacer(panel,10);
        TextView description=text(database.hasLocalRecords()?"Encontramos registros neste celular.":"Escolha como incorporar os dados do computador.",14,palette.muted,false);
        description.setGravity(Gravity.CENTER);
        panel.addView(description,new LinearLayout.LayoutParams(-1,-2));
        spacer(panel,20);
        panel.addView(syncChoiceCard("Mesclar","Manter os registros feitos no celular e acrescentar os dados do computador.","ff_merge",palette.accent,palette.accent,()->{
            dialog.dismiss();
            waitForSnapshotChoice(MobileMerge.MERGE,android.os.SystemClock.elapsedRealtime()+30000);
        }),new LinearLayout.LayoutParams(-1,-2));
        spacer(panel,10);
        panel.addView(syncChoiceCard("Sobrescrever","Apagar os registros ativos do celular e puxar os dados do computador.","ff_replace",light?0xffa16207:0xfffbbf24,0,()->{
            dialog.dismiss();
            new AlertDialog.Builder(this).setTitle("Sobrescrever dados do celular?").setMessage("Os registros locais ativos serão substituídos pelos do computador. Recomenda-se gerar um Dump antes. Os dados já enviados anteriormente ao PC não serão apagados de lá.").setNegativeButton(tr("Cancelar"),(a,b)->refreshKeepScroll()).setPositiveButton("Sobrescrever",(a,b)->waitForSnapshotChoice(MobileMerge.REPLACE,android.os.SystemClock.elapsedRealtime()+30000)).show();
        }),new LinearLayout.LayoutParams(-1,-2));
        spacer(panel,12);
        TextView cancel=action(tr("Cancelar"),false,dialog::cancel);
        cancel.setBackground(ripple(palette.panel,10,palette.border));
        panel.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
        // Scroll on small screens, in landscape, or with large accessibility fonts.
        ScrollView viewport=new ScrollView(this);
        viewport.setFillViewport(false);
        viewport.setVerticalScrollBarEnabled(false);
        viewport.addView(panel,new ScrollView.LayoutParams(-1,-2));
        dialog.setContentView(viewport);
        dialog.setOnDismissListener(d->{dataChoiceOpen=false;if(!isFinishing()&&!isDestroyed())refreshKeepScroll();});
        dialog.show();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.66f);
            int width=Math.min(dp(520),Math.max(dp(1),getResources().getDisplayMetrics().widthPixels-dp(32)));
            window.setLayout(width,android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
    private LinearLayout syncChoiceCard(String title,String description,String iconName,int iconColor,int border,Runnable click){
        LinearLayout card=column();
        card.setPadding(dp(14),dp(14),dp(14),dp(14));
        card.setBackground(ripple(palette.bar,13,border));
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(icon(resourceId("drawable",iconName),25,iconColor));
        TextView label=text(title,16,palette.text,true);
        label.setPadding(dp(9),0,0,0);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        card.addView(row,new LinearLayout.LayoutParams(-1,-2));
        spacer(card,9);
        TextView detail=text(description,14,palette.text,false);
        card.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        card.setMinimumHeight(dp(88));
        card.setFocusable(true);
        card.setClickable(true);
        card.setContentDescription(title+". "+description);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        detail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        card.setOnClickListener(v->click.run());
        return card;
    }
    private void waitForSnapshotChoice(int mode,long deadline){
        if(isFinishing()||isDestroyed()||localMaintenance)return;
        if(PAIR_BUSY.get()){if(android.os.SystemClock.elapsedRealtime()<deadline)timerHandler.postDelayed(()->waitForSnapshotChoice(mode,deadline),150);else Toast.makeText(this,"Sincronização pausada. Tente novamente.",Toast.LENGTH_LONG).show();return;}
        startSnapshot(null,mode);
    }
    private void startSnapshot(){startSnapshot(null);}
    private void startSnapshot(String confirmedMarker){startSnapshot(confirmedMarker,MobileMerge.NORMAL);}
    private void startSnapshot(String confirmedMarker,int mode){
        if(!syncVisible||!storageOk||pairState==null||!pairState.paired||pairReadError||!lanAllowed()||!PAIR_BUSY.compareAndSet(false,true)){Toast.makeText(this,"Aguarde a sincronização atual ou conecte o PC.",Toast.LENGTH_SHORT).show();return;}
        snapshotAttempted=true;SNAPSHOT_BUSY.set(true);showSnapshotProgress();final android.content.Context app=getApplicationContext();final UUID owner=UUID.fromString(deviceId);final long epoch=connectionEpoch;
        PAIR_WORK.execute(()->{MobileSyncJob.Result result=null;String issue="";try{result=MobileSyncJob.full(app,owner,confirmedMarker,mode);}catch(Exception e){issue=MobileSyncJob.describe(e);}final MobileSyncJob.Result done=result;final String error=issue;SNAPSHOT_BUSY.set(false);PAIR_BUSY.set(false);
            runOnUiThread(()->{if(isDestroyed()||isFinishing()||epoch!=connectionEpoch||localMaintenance||!owner.toString().equals(deviceId))return;closeSnapshotProgress();syncMessage=done==null?error:"Cópia completa incorporada: "+done.applied+" registros";syncProblem=done==null;verifiedData=0;dataExchangeHealthy=done!=null;if(done!=null){lastDataExchange=android.os.SystemClock.elapsedRealtime();prefs.edit().putBoolean("next_rest",false).putBoolean("auto_sync",true).apply();}else if(mode!=MobileMerge.NORMAL){prefs.edit().putBoolean("auto_sync",false).apply();Toast.makeText(this,error,Toast.LENGTH_LONG).show();}refreshKeepScroll();if(done==null){snapshotAttempted=false;syncDelay=5000;nextReplacementAttempt=android.os.SystemClock.elapsedRealtime()+15000;refreshKeepScroll();}else kickSync();});});
    }
    private void startSync(){
        if(categoryBusy||manualAddressBusy)return;
        if(localMaintenance||dataChoiceOpen)return;
        if(syncVisible&&storageOk&&pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false)&&!PAIR_BUSY.get()&&database.needsPairChoice(pairState.desktop.toString())){
            if(android.os.SystemClock.elapsedRealtime()>=nextReplacementAttempt)showDataChoice(true);return;
        }
        if(syncVisible&&storageOk&&pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false)&&!PAIR_BUSY.get()&&database.pendingReset()!=null){
            if(!database.replacementNeedsConsent(deviceId)){
                if(android.os.SystemClock.elapsedRealtime()>=nextReplacementAttempt)startSnapshot();return;
            }
            var pending=database.pendingReset();
            if(replacementPromptOpen)return;
            if(pending!=null&&!pending.id.equals(lastReplacementPrompt)) {lastReplacementPrompt=pending.id;confirmReset(pending);return;}
            // Still poll for a newer replacement. MobileSyncJob blocks application and upload while pending.
        }
        if(!snapshotAttempted&&syncVisible&&storageOk&&pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false)&&database.initialSnapshot()&&!PAIR_BUSY.get()){if(android.os.SystemClock.elapsedRealtime()>=nextReplacementAttempt)startSnapshot();return;}
        if(!syncVisible||!storageOk||!prefs.getBoolean("auto_sync",false)||pairState==null||!pairState.paired||pairReadError||!PAIR_BUSY.compareAndSet(false,true))return;
        final android.content.Context app=getApplicationContext();final UUID owner=UUID.fromString(deviceId);final long epoch=connectionEpoch;syncMessage="Sincronizando…";
        PAIR_WORK.execute(()->{MobileSyncJob.Result result=null;String message;try{result=MobileSyncJob.run(app,owner);message="Troca de dados: "+java.time.LocalTime.now().withNano(0)+" · Enviados: "+result.sent+" · Recebidos: "+result.received+" · Aplicados: "+result.applied+(result.drained?" · Leitura completa":" · Mais páginas pendentes")+(result.issue.isEmpty()?"":" · "+result.issue)+(result.verification==1?" · Registros e versões conferidos":result.verification==2?" · Dados divergentes: revise conflitos ou baixe uma cópia do PC":" · Verificação pendente");}catch(Exception e){message="Sincronização pendente: "+MobileSyncJob.describe(e)+". Nenhum cursor será avançado sem confirmação.";}
            final MobileSyncJob.Result finished=result;final String status=message;PAIR_BUSY.set(false);runOnUiThread(()->{if(isDestroyed()||isFinishing()||epoch!=connectionEpoch||localMaintenance||!prefs.getBoolean("auto_sync",false)||!owner.toString().equals(deviceId))return;syncMessage=status;if(syncStatusText!=null&&page==MobilePage.SYNC)syncStatusText.setText(status);syncProblem=finished==null||!finished.issue.isEmpty();verifiedData=finished==null?0:finished.verification;dataExchangeHealthy=finished!=null&&finished.issue.isEmpty()&&finished.drained;if(dataExchangeHealthy)lastDataExchange=android.os.SystemClock.elapsedRealtime();if(page==MobilePage.SYNC&&android.os.SystemClock.elapsedRealtime()-lastOverviewRefresh>=1000)updateSyncOverview();syncDelay=MobileSyncRetry.next(syncDelay,finished!=null&&finished.issue.isEmpty(),100);if(syncVisible){if(finished!=null&&(finished.applied>0||finished.received>0)||page==MobilePage.SYNC&&finished!=null&&finished.sent>0)refreshKeepScroll();timerHandler.removeCallbacks(syncTick);timerHandler.postDelayed(syncTick,syncDelay);}});});
    }
    private static final java.util.concurrent.ExecutorService PAIR_WORK=java.util.concurrent.Executors.newSingleThreadExecutor();
    static final java.util.concurrent.atomic.AtomicBoolean PAIR_BUSY=new java.util.concurrent.atomic.AtomicBoolean();
    private PairingVault.State pairState;
    private boolean pairReadError;
    private String pairMessage="";
    private Runnable afterLanPermission;
    private final Runnable pairingPoll=new Runnable(){public void run(){if(isDestroyed()||isFinishing())return;if(PAIR_BUSY.get())timerHandler.postDelayed(this,500);else{readPairing();refreshKeepScroll();}}};
    private void readPairing(){try{pairState=PairingVault.read(this);pairReadError=pairState!=null&&!pairState.owner.toString().equals(deviceId);}catch(Exception e){pairState=null;pairReadError=true;}}
    private void withLan(Runnable work){if(Build.VERSION.SDK_INT>=37&&getApplicationInfo().targetSdkVersion>=37&&checkSelfPermission(LAN_PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED){afterLanPermission=work;requestPermissions(new String[]{LAN_PERMISSION},LAN_REQUEST);}else work.run();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==LAN_REQUEST){Runnable work=afterLanPermission;afterLanPermission=null;if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED&&work!=null)work.run();else {Toast.makeText(this,"Permita o acesso à rede local para conectar ao PC.",Toast.LENGTH_LONG).show();if(root!=null&&page==MobilePage.SYNC)refreshKeepScroll();}}}
    private static final int DUMP_REQUEST=2701, RESTORE_DUMP_REQUEST=2801;
    private void backupSettings(){LinearLayout c=card();c.addView(text(tr("Backup local"),18,palette.text,true));spacer(c,5);c.addView(text(tr("Salve ou restaure seus dados sem precisar do computador."),13,palette.muted,false));spacer(c,6);c.addView(text(updateText("O ZIP não é criptografado. Guarde-o em local privado. A restauração exige confirmação após a validação.","The ZIP is not encrypted. Keep it private. Restore requires confirmation after validation."),12,palette.muted,false));spacer(c,12);c.addView(action(tr("Gerar Dump"),true,this::requestDump));spacer(c,8);c.addView(action(tr("Restaurar Dump"),false,this::requestRestoreDump));addCard(c);}
    private void requestRestoreDump(){
        if(!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);i.addCategory(android.content.Intent.CATEGORY_OPENABLE);i.setType("application/zip");
        try{startActivityForResult(i,RESTORE_DUMP_REQUEST);}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Gerenciador de arquivos indisponível.",Toast.LENGTH_LONG).show();}
    }
    private boolean dumpPreviewBusy;
    private void confirmRestoreDump(android.net.Uri uri){
        if(dumpPreviewBusy||localMaintenance||SNAPSHOT_BUSY.get()||!storageOk)return;
        dumpPreviewBusy=true;
        final String owner=deviceId;
        final android.content.Context app=getApplicationContext();
        final android.app.ProgressDialog preview=new android.app.ProgressDialog(this);
        preview.setMessage(updateText("Validando o backup…","Validating backup…"));preview.setCancelable(false);preview.show();
        new Thread(()->{
            List<MobileData.Entity> rows=null;String issue=null;
            try{rows=MobileDump.read(app,uri);}catch(Exception ex){issue=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();}
            final List<MobileData.Entity> checked=rows;final String error=issue;
            runOnUiThread(()->{
                dumpPreviewBusy=false;if(isFinishing()||isDestroyed())return;preview.dismiss();
                if(error!=null||checked==null){
                    new AlertDialog.Builder(this).setTitle(updateText("Backup inválido","Invalid backup"))
                        .setMessage(updateText("O backup não foi restaurado. Os registros e a configuração de sincronização não foram alterados.","Backup was not restored. Records and sync settings were not changed.")+"\n"+(error==null?"":error)).setPositiveButton("OK",null).show();return;
                }
                if(localMaintenance||SNAPSHOT_BUSY.get()||!owner.equals(deviceId)||!storageOk){Toast.makeText(this,updateText("Os dados mudaram. Selecione o backup novamente.","Data changed. Select the backup again."),Toast.LENGTH_LONG).show();return;}
                long tasks=0,goals=0,sessions=0;boolean focus=false;
                for(var e:checked){if(MobileData.TASK.equals(e.type))tasks++;else if(MobileData.GOAL.equals(e.type))goals++;else if(MobileData.SESSION.equals(e.type))sessions++;else if(MobileFocus.TYPE.equals(e.type))focus=true;}
                String counts=updateText("Tarefas: ","Tasks: ")+tasks+"\n"+updateText("Objetivos: ","Goals: ")+goals+"\n"+updateText("Sessões concluídas: ","Completed sessions: ")+sessions;
                if(focus)counts+="\n"+updateText("Foco em andamento no arquivo (não será retomado).","Active focus in file (will not be resumed).");
                String warning=updateText("Isso substituirá os registros atuais deste celular e desconectará a sincronização. Um foco ativo será interrompido. Gere um backup dos dados atuais antes, se precisar preservá-los. O computador não será alterado.","This replaces current records on this phone and disconnects sync. Any active focus will be interrupted. Export a backup of current data first if you need to keep it. The computer will not be changed.");
                new AlertDialog.Builder(this).setTitle(updateText("Backup validado","Backup validated")).setMessage(counts+"\n\n"+warning)
                    .setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Restaurar"),(d,w)->{if(owner.equals(deviceId))beginRestoreDump(checked);else Toast.makeText(this,updateText("Selecione o backup novamente.","Select the backup again."),Toast.LENGTH_SHORT).show();}).show();
            });
        },"FocusFlow-dump-preview").start();
    }
    private void beginRestoreDump(List<MobileData.Entity> rows){
        if(localMaintenance||SNAPSHOT_BUSY.get()||!storageOk)return;
        localMaintenance=true;connectionEpoch++;prefs.edit().putBoolean("auto_sync",false).apply();clearConnectionStatus();stopNearby();MobileSyncJob.disconnect();
        stopService(new android.content.Intent(this,FocusForeground.class));
        android.app.ProgressDialog progress=new android.app.ProgressDialog(this);progress.setTitle("Restaurando Dump");progress.setMessage("Incorporando o backup validado…");progress.setCancelable(false);progress.show();
        waitRestoreDump(rows,progress,android.os.SystemClock.elapsedRealtime()+30000);
    }
    private void waitRestoreDump(List<MobileData.Entity> rows,android.app.ProgressDialog progress,long deadline){
        if(isFinishing()||isDestroyed()){localMaintenance=false;progress.dismiss();return;}
        if(!PAIR_BUSY.compareAndSet(false,true)){if(android.os.SystemClock.elapsedRealtime()<deadline){timerHandler.postDelayed(()->waitRestoreDump(rows,progress,deadline),150);return;}localMaintenance=false;progress.dismiss();Toast.makeText(this,"Sincronização pausada. Tente restaurar novamente.",Toast.LENGTH_LONG).show();return;}
        final android.content.Context app=getApplicationContext();final String owner=deviceId;
        PAIR_WORK.execute(()->{String next=owner;String issue=null;int restored=0;boolean disconnected=true;
            try{
                restored=MobileDump.restorable(rows).size();try(MobileDatabase db=new MobileDatabase(app)){next=db.restoreDump(owner,rows);}
                app.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("device_id",next).putBoolean("next_rest",false).putBoolean("auto_sync",false).apply();
                try{PairingVault.clear(app);MobileTime.clear(app);}catch(Exception ex){disconnected=false;}
            }catch(Exception e){issue=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
            final String identity=next,error=issue;final int count=restored;final boolean cleared=disconnected;
            runOnUiThread(()->{PAIR_BUSY.set(false);localMaintenance=false;if(isFinishing()||isDestroyed())return;progress.dismiss();deviceId=identity;readPairing();clearConnectionStatus();refreshKeepScroll();
                new AlertDialog.Builder(this).setTitle(error==null?"Dump restaurado!":"Não foi possível restaurar").setMessage(error==null?count+" registros recuperados. Modo local."+(cleared?"":" Remova a credencial antiga em Sincronização."):"Dados anteriores preservados. Sincronização pausada.\n"+error).setPositiveButton("OK",null).show();});
        });
    }
    private void requestDump(){if(!storageOk)return;String name=MobileDump.fileName();if(Build.VERSION.SDK_INT>=29){writeDump(null,name);return;}android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);i.addCategory(android.content.Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(android.content.Intent.EXTRA_TITLE,name);try{startActivityForResult(i,DUMP_REQUEST);}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Gerenciador de arquivos indisponível.",Toast.LENGTH_LONG).show();}}
    private void writeDump(android.net.Uri destination,String name){
        if(localMaintenance||SNAPSHOT_BUSY.get()){Toast.makeText(this,"Aguarde a atualização completa.",Toast.LENGTH_SHORT).show();return;}
        android.app.ProgressDialog progress=new android.app.ProgressDialog(this);progress.setMessage("Gerando Dump…");progress.setCancelable(false);progress.show();
        final android.content.Context app=getApplicationContext();PAIR_WORK.execute(()->{String error=null;try(MobileDatabase db=new MobileDatabase(app)){MobileDump.save(app,destination,name,db.dumpRecords());}catch(Exception ex){error=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();}final String issue=error;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setTitle(issue==null?updateText("Backup gerado e verificado!","Backup created and verified!"):updateText("Falha ao gerar Dump","Backup creation failed")).setMessage(issue==null?(destination==null?"Arquivo salvo em Downloads:\n"+name:"Arquivo salvo no local escolhido."):issue).setPositiveButton("OK",null).show();});});
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){super.onActivityResult(request,result,data);if(request==UPDATE_PERMISSION_REQUEST){if(pendingUpdate!=null&&getPackageManager().canRequestPackageInstalls())requestApkInstall();else clearPendingUpdate();return;}if(request==DUMP_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null)writeDump(data.getData(),MobileDump.fileName());else if(request==RESTORE_DUMP_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null)confirmRestoreDump(data.getData());}
    private void runPairing(MobilePairing.Ticket ticket){
        if(!storageOk||!PAIR_BUSY.compareAndSet(false,true))return;
        final android.content.Context app=getApplicationContext();final UUID local=UUID.fromString(deviceId);pairMessage="Conectando…";refreshKeepScroll();
        PAIR_WORK.execute(()->{String result;
            try{
                PairingVault.State s=PairingVault.read(app);if(s!=null&&!s.owner.equals(local))throw new IllegalStateException("Credencial pertence a outra identidade local. Revogue no PC antes de esquecer.");
                if(ticket!=null){if(s!=null&&(!s.desktop.equals(ticket.desktop)||!java.security.MessageDigest.isEqual(s.pin,ticket.pin)))throw new IllegalStateException("Já existe outro PC ou identidade cadastrada. Revogue e esqueça antes de trocar.");try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}byte[] token=s==null?MobilePairing.newToken():s.token;s=new PairingVault.State(local,ticket.desktop,ticket.host,ticket.port,ticket.pin,token,ticket.invite,ticket.expiry,false);PairingVault.save(app,s);}
                if(s==null)throw new IllegalStateException("Conecte um computador primeiro.");
                java.net.InetSocketAddress original=new java.net.InetSocketAddress(MobilePairing.ipv4(s.host),s.port), found=null;long offset=0;
                // Recover a lost pairing acknowledgement by authenticating with the SAME stored token.
                java.util.LinkedHashSet<java.net.InetSocketAddress> candidates=new java.util.LinkedHashSet<>();if(ticket==null||s.paired){candidates.add(new java.net.InetSocketAddress(MobilePairing.ipv4(s.host),MobileSyncJob.DATA_PORT));try{candidates.addAll(MobilePairing.discover(s.desktop));}catch(java.io.IOException ignored){}}candidates.add(original);
                for(java.net.InetSocketAddress endpoint:candidates){try{offset=MobilePairing.ping(endpoint,local,s.desktop,s.pin,s.token);found=endpoint;break;}catch(Exception ignored){}}
                if(found!=null){if(ticket!=null){try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}}PairingVault.save(app,s.confirmed(found));result="Conexão autenticada (ainda não confirma troca de dados). Diferença estimada do relógio do PC: "+offset+" ms. Use Sincronizar agora para trocar eventos.";}
                else if(!s.paired){MobilePairing.pair(s.ticket(),local,s.token);try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}PairingVault.save(app,s.confirmed(original));result="PC autorizado!";}
                else result="PC indisponível ou acesso revogado. Confira a rede local no Desktop e tente novamente.";
            }catch(MobilePairing.Refused e){result="Autorização recusada ou expirada. Confira a rede no PC e tente conectar novamente.";}
            catch(javax.net.ssl.SSLException e){result="Não foi possível validar a conexão TLS. Confira o endereço e o horário dos dispositivos; não ignore a identidade do certificado.";}
            catch(IllegalStateException e){result=e.getMessage();}
            catch(Exception e){result="Não foi possível confirmar a conexão. Confira o Wi-Fi, firewall e endereço do PC. A credencial pendente é preservada para nova tentativa.";}
            final String message=result;PAIR_BUSY.set(false);runOnUiThread(()->{if(isDestroyed()||isFinishing())return;pairMessage=message;readPairing();if(pairState!=null&&pairState.paired&&!pairReadError&&(message.startsWith("PC autorizado")||message.startsWith("Conexão autenticada"))){prefs.edit().putBoolean("auto_sync",true).apply();addingDevice=false;startNearby();pairMessage="Computador autorizado";if(syncVisible&&database.needsPairChoice(pairState.desktop.toString()))showDataChoice(true);else kickSync();}refreshKeepScroll();Toast.makeText(this,pairMessage,Toast.LENGTH_SHORT).show();});
        });
    }
    private void forgetPairing(){new AlertDialog.Builder(this).setTitle(tr("Esquecer computador?")).setMessage(tr("O celular ficará desconectado e manterá tarefas e histórico. A autorização antiga pode continuar aparecendo no PC até ser removida por lá.")).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Esquecer"),(d,w)->beginLocalMaintenance(false)).show();}
    private void confirmSync(boolean automatic){
        new AlertDialog.Builder(this).setTitle(tr(automatic?"Ativar sincronização automática?":"Sincronizar com o PC?")).setMessage("O histórico de eventos deste celular, inclusive versões anteriores e exclusões, será enviado ao computador autorizado. Tarefas, objetivos e sessões compatíveis poderão ser aplicados automaticamente. Ao confirmar, a sincronização automática será ativada enquanto o app estiver aberto ou houver uma sessão ativa. O banco será vinculado a este PC.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Confirmar"),(d,w)->{prefs.edit().putBoolean("auto_sync",true).apply();if(syncVisible)startSync();else timerHandler.postDelayed(()->{if(syncVisible)startSync();},1000);}).show();
    }
    private int conflictOffset=0;
    private String conflictTime(MobileSyncWire.Event e){if(e==null)return "Sem versão local";return Instant.parse(e.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))+" · v"+e.version+"\nDispositivo: "+e.device;}
    private void chooseConflict(MobileDatabase.Conflict c,boolean remote){
        if(SNAPSHOT_BUSY.get())return;
        new AlertDialog.Builder(this).setTitle(tr("Confirmar resolução?")).setMessage((remote?"Manter versão recebida":"Manter versão atual")+". As duas versões permanecem no histórico de eventos; a escolha será enviada ao PC na próxima sincronização.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Manter"),(d,w)->{try{if(SNAPSHOT_BUSY.get())throw new IllegalStateException("Cópia completa em andamento.");database.resolve(deviceId,c.remote.id,c.local.id,remote);syncMessage="Conflito resolvido localmente.";refreshKeepScroll();kickSync();}catch(RuntimeException ex){new AlertDialog.Builder(this).setTitle(tr("Não foi possível resolver")).setMessage(ex.getMessage()).setPositiveButton("OK",null).show();}}).show();
    }
    private void conflictList(){
        if(!storageOk)return;section(tr("Conflitos"));
        try{List<MobileDatabase.Conflict> rows=database.conflicts(conflictOffset);if(rows.isEmpty()&&conflictOffset>0){conflictOffset=0;rows=database.conflicts(0);}if(rows.isEmpty()){infoCard(tr("Nenhum conflito"),"",resourceId("drawable","ff_sync"),null,null);return;}
            for(MobileDatabase.Conflict c:rows){LinearLayout item=card();item.addView(text((MobileData.TASK.equals(c.remote.type)?"Tarefa":MobileData.GOAL.equals(c.remote.type)?"Objetivo":c.remote.type)+" · "+c.state,16,palette.accent,true));spacer(item,8);item.addView(text(tr("VERSÃO ATUAL"),12,palette.muted,true));item.addView(text(MobileConflict.describe(c.remote.type,c.local==null?null:c.local.after),14,palette.text,false));item.addView(text(conflictTime(c.local),12,palette.muted,false));spacer(item,10);item.addView(text(tr("VERSÃO RECEBIDA"),12,palette.muted,true));item.addView(text(MobileConflict.describe(c.remote.type,c.remote.after),14,palette.text,false));item.addView(text(conflictTime(c.remote),12,palette.muted,false));spacer(item,8);
                if(c.resolvable&&!SNAPSHOT_BUSY.get()){item.addView(action(tr("Manter versão atual"),false,()->chooseConflict(c,false)));spacer(item,8);item.addView(action(tr("Manter versão recebida"),true,()->chooseConflict(c,true)));}else item.addView(text("Protegido: aguarda dependências, término da sincronização ou conciliação avançada.",12,palette.muted,false));addCard(item);}
            LinearLayout nav=new LinearLayout(this);if(conflictOffset>0)choice(nav,tr("‹ Anterior"),false,()->{conflictOffset=Math.max(0,conflictOffset-20);refreshKeepScroll();});if(rows.size()==20)choice(nav,tr("Próxima ›"),false,()->{conflictOffset+=20;refreshKeepScroll();});if(nav.getChildCount()>0)content.addView(nav);
        }catch(RuntimeException ex){infoCard(tr("Lista indisponível"),"Não foi possível carregar os conflitos. Tente novamente após sincronizar.",resourceId("drawable","ff_sync"),null,null);}
    }
    private boolean pairedComputer(){return pairState!=null&&pairState.paired&&!pairReadError;}
    private MobileSyncOverview.Link overviewLink(){
        boolean recent=MobileSyncOverview.recent(dataExchangeHealthy,syncProblem,lastDataExchange,android.os.SystemClock.elapsedRealtime());
        return MobileSyncOverview.link(storageOk,localMaintenance,pairReadError,pairedComputer(),PAIR_BUSY.get(),prefs.getBoolean("auto_sync",false),lanAllowed(),recent);
    }
    private void updateSyncOverview(){
        if(page!=MobilePage.SYNC||pairStatusText==null||syncDataText==null||syncPendingText==null||syncLastText==null)return;
        lastOverviewRefresh=android.os.SystemClock.elapsedRealtime();
        MobileSyncOverview.Link link=overviewLink();
        pairStatusText.setText(link.title(isEnglishUi()));
        pairStatusText.setTextColor(link==MobileSyncOverview.Link.RECENT?palette.accent:palette.text);
        boolean paired=pairedComputer(),choice=false,replacement=false,pending=false;long conflicts=0,outgoing=0,waiting=0,review=0;
        boolean available=storageOk;
        if(available)try{
            choice=paired&&database.needsPairChoice(pairState.desktop.toString());
            replacement=database.pendingReset()!=null;
            pending=paired&&database.hasPendingWrites(deviceId);
            conflicts=database.realConflictCount();
            if(paired){long[] counts=database.syncCounts(deviceId);outgoing=counts[0];waiting=counts[1];review=counts[2];}
        }catch(RuntimeException ex){available=false;}
        MobileSyncOverview.Data data=MobileSyncOverview.data(available,SNAPSHOT_BUSY.get(),paired,choice,replacement,conflicts,pending,verifiedData,link==MobileSyncOverview.Link.RECENT,waiting,review);
        syncDataText.setText(data.title(isEnglishUi()));
        syncDataText.setTextColor(data==MobileSyncOverview.Data.VERIFIED?palette.accent:palette.text);
        if(!available)syncPendingText.setText(updateText("Não foi possível consultar os registros locais.","Could not read local records."));
        else if(!paired)syncPendingText.setText(updateText("O celular funciona sem computador.","The phone works without a computer."));
        else syncPendingText.setText(updateText("Eventos a enviar: ","Events to upload: ")+outgoing+"\n"+updateText("Recebidos aguardando aplicação: ","Received awaiting application: ")+waiting+"\n"+updateText("Conflitos: ","Conflicts: ")+conflicts+(review>conflicts?"\n"+updateText("Outros eventos para análise: ","Other events to review: ")+(review-conflicts):""));
        long age=android.os.SystemClock.elapsedRealtime()-lastDataExchange;
        syncLastText.setText(lastDataExchange<=0||age<0?updateText("Nenhuma troca completa nesta sessão.","No complete exchange in this session."):updateText("Última troca completa: ","Last complete exchange: ")+(age<60000?updateText("há menos de 1 min","less than 1 min ago"):age/60000+updateText(" min atrás"," min ago")));
    }
    private void syncAction(LinearLayout panel,String title,boolean primary,boolean allowed,Runnable click){
        spacer(panel,8);TextView button=action(title,primary,click);button.setEnabled(allowed);button.setAlpha(allowed?1f:.45f);panel.addView(button);
    }
    private void syncNow(){
        if(!storageOk||localMaintenance||!pairedComputer()||SNAPSHOT_BUSY.get())return;
        if(database.needsPairChoice(pairState.desktop.toString()))withLan(()->showDataChoice(true));
        else if(prefs.getBoolean("auto_sync",false))withLan(()->{syncDelay=100;kickSync();updateSyncOverview();});
        else setSyncEnabled(true);
    }
    private void setSyncEnabled(boolean enabled){
        if(localMaintenance)return;
        if(PAIR_BUSY.get()&&(pairState==null||!pairState.paired)){Toast.makeText(this,"Aguarde o pareamento terminar.",Toast.LENGTH_SHORT).show();return;}
        if(enabled){withLan(()->{prefs.edit().putBoolean("auto_sync",true).apply();syncProblem=false;dataExchangeHealthy=false;startNearby();kickSync();refreshKeepScroll();});}
        else{connectionEpoch++;prefs.edit().putBoolean("auto_sync",false).apply();MobileSyncJob.disconnect();stopNearby();clearConnectionStatus();refreshKeepScroll();}
    }
    private void sync(){
        content.addView(action(updateText("‹ Voltar aos ajustes","‹ Back to settings"),false,()->settingsMenu(false)));spacer(content,12);
        readPairing();boolean paired=pairedComputer(),enabled=prefs.getBoolean("auto_sync",false);
        boolean usable=storageOk&&!localMaintenance&&!SNAPSHOT_BUSY.get();
        LinearLayout overview=card();overview.addView(text(updateText("Sincronização","Synchronization"),19,palette.text,true));spacer(overview,6);
        pairStatusText=text(overviewLink().title(isEnglishUi()),16,palette.accent,true);overview.addView(pairStatusText);
        syncLastText=text("",13,palette.muted,false);overview.addView(syncLastText);spacer(overview,8);
        if(pairReadError){syncAction(overview,updateText("Remover vínculo inválido","Remove invalid pairing"),false,usable&&!PAIR_BUSY.get(),this::forgetPairing);}
        else if(paired){
            overview.addView(text(updateText("Meu computador · ","My computer · ")+pairState.host,14,palette.muted,false));spacer(overview,8);
            boolean choice=storageOk&&database.needsPairChoice(pairState.desktop.toString());
            syncAction(overview,choice?updateText("Escolher como sincronizar","Choose how to sync"):updateText("Sincronizar agora","Sync now"),true,usable,this::syncNow);
            android.widget.Switch toggle=new android.widget.Switch(this);toggle.setText(updateText("Sincronização automática","Automatic sync"));toggle.setTextColor(palette.text);toggle.setChecked(enabled);toggle.setEnabled(usable);toggle.setOnCheckedChangeListener((v,on)->setSyncEnabled(on));overview.addView(toggle);
            syncAction(overview,updateText("Alterar endereço do PC","Change PC address"),false,usable&&!manualAddressBusy,this::manualAddress);
            syncAction(overview,updateText("Gerenciar computador","Manage computer"),false,usable,()->new AlertDialog.Builder(this)
                .setTitle(updateText("Meu computador","My computer")).setItems(new String[]{updateText("Baixar cópia completa do PC","Download full PC snapshot"),updateText("Esquecer computador","Forget computer")},(dialog,which)->{if(which==0)withLan(this::confirmSnapshot);else forgetPairing();}).setNegativeButton(tr("Cancelar"),null).show());
        }else{
            overview.addView(text(updateText("Abra Sincronização no FocusFlow Desktop e ative a rede local. Use a mesma rede Wi-Fi ou cabeada.","Open Sync in FocusFlow Desktop and enable the local network. Use the same Wi-Fi or wired network."),14,palette.muted,false));spacer(overview,8);
            syncAction(overview,nearbyScanning?updateText("Buscando…","Searching…"):updateText("Buscar computador","Find computer"),true,usable&&!nearbyScanning&&!PAIR_BUSY.get(),this::beginDiscovery);
            syncAction(overview,updateText("Conectar por IP","Connect by IP"),false,usable&&!PAIR_BUSY.get(),this::manualAddress);
            if(pairState!=null&&!pairState.paired){syncAction(overview,updateText("Retomar autorização","Resume authorization"),false,usable&&!PAIR_BUSY.get(),()->withLan(()->runPairing(null)));syncAction(overview,updateText("Esquecer vínculo pendente","Forget pending pairing"),false,usable&&!PAIR_BUSY.get(),this::forgetPairing);}
            if(!nearbyPeers.isEmpty()){spacer(overview,8);for(var peer:nearbyPeers){if(pairState!=null&&!peer.id.equals(pairState.desktop))continue;analyticsDivider(overview);overview.addView(learningRow(peer.name,peer.address.getHostAddress(),"ff_sync",()->{if(!PAIR_BUSY.get())withLan(()->connectNearby(peer));}));}}
            else if(addingDevice&&!nearbyScanning){spacer(overview,6);overview.addView(text(updateText("Nenhum PC encontrado? Use o IP mostrado na tela de sincronização do Desktop.","No PC found? Use the IP shown on the Desktop sync screen."),13,palette.muted,false));}
        }
        if(enabled&&!lanAllowed())syncAction(overview,updateText("Permitir rede local","Allow local network"),true,usable,()->withLan(()->{startNearby();kickSync();refreshKeepScroll();}));
        if(!pairMessage.isEmpty()){spacer(overview,6);overview.addView(text(pairMessage,13,palette.muted,false));}
        addCard(overview);
        if(!paired&&!pairReadError)return;

        LinearLayout data=card();data.addView(text(updateText("Estado dos dados","Data status"),17,palette.text,true));spacer(data,6);
        syncDataText=text("",19,palette.text,true);data.addView(syncDataText);spacer(data,6);
        syncPendingText=text("",13,palette.muted,false);data.addView(syncPendingText);
        if(storageOk){
            var replacement=database.pendingReset();
            if(replacement!=null)syncAction(data,updateText("Revisar nova cópia do PC","Review new PC snapshot"),true,usable,()->{var current=database.pendingReset();if(current!=null)confirmReset(current);else refreshKeepScroll();});
            long real=database.realConflictCount();
            if(real>0)syncAction(data,showConflicts?updateText("Ocultar conflitos","Hide conflicts"):updateText("Revisar conflitos","Review conflicts")+" ("+real+")",false,usable,()->{showConflicts=!showConflicts;conflictOffset=0;refreshKeepScroll();});
            else showConflicts=false;
        }
        addCard(data);if(showConflicts&&storageOk)conflictList();
        updateSyncOverview();
        LinearLayout technical=card();technical.addView(action(syncDetailsExpanded?updateText("Ocultar detalhes técnicos","Hide technical details"):updateText("Detalhes técnicos","Technical details"),false,()->{syncDetailsExpanded=!syncDetailsExpanded;refreshKeepScroll();}));
        if(syncDetailsExpanded){
            spacer(technical,8);technical.addView(text("ID: "+deviceId,12,palette.muted,false));
            if(pairState!=null)technical.addView(text("PC: "+pairState.desktop+"\n"+updateText("Endereço: ","Address: ")+pairState.host+":"+pairState.port,12,palette.muted,false));
            if(storageOk){technical.addView(text(database.syncBreakdown(),12,palette.muted,false));technical.addView(text(updateText("Notificações protegidas: ","Protected notifications: ")+database.protectedNotifications(),12,palette.muted,false));}
            technical.addView(text(updateText("Diferença de relógio: ","Clock offset: ")+MobileTime.offset(this)+" ms",12,palette.muted,false));
            syncStatusText=text(syncMessage,13,palette.muted,false);technical.addView(syncStatusText);
        }
        addCard(technical);
    }

    private void section(String name){TextView v=text(name,18,palette.text,true);v.setPadding(0,dp(2),0,dp(12));content.addView(v);}
    private void infoCard(String title,String detail,int iconId,String button,Runnable click){LinearLayout c=card();LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.addView(icon(iconId,22,palette.accent));TextView titleView=text(title,17,palette.text,true);titleView.setPadding(dp(10),0,0,0);r.addView(titleView,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);spacer(c,8);c.addView(text(detail,14,palette.muted,false));if(button!=null&&click!=null){spacer(c,12);c.addView(action(button,false,click));}addCard(c);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout card(){if(ui!=null&&MobileDesign.modernScreen(page))return ui.surface();LinearLayout v=column();v.setPadding(dp(16),dp(16),dp(16),dp(16));v.setBackground(shape(palette.panel,16,palette.border));return v;}
    private void addCard(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(MobileDesign.modernScreen(page)?MobileDesign.GAP_LG:14);content.addView(v,p);}
    private void spacer(LinearLayout parent,int height){parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));v.setLineSpacing(dp(2),1f);return v;}
    private void addMetricTop(LinearLayout card,int glyph,int color,String value,int size){
        LinearLayout line=new LinearLayout(this);line.setOrientation(LinearLayout.HORIZONTAL);line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(icon(glyph,22,color));
        LinearLayout.LayoutParams valueParams=new LinearLayout.LayoutParams(0,-2,1);valueParams.setMarginStart(dp(8));
        line.addView(metricValue(value,size),valueParams);
        card.addView(line,new LinearLayout.LayoutParams(-1,-2));
    }
    private TextView metricValue(String value,int size){
        MobileMetricValue v=new MobileMetricValue(this,size);
        v.setText(value);v.setTextColor(palette.text);v.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));v.setLineSpacing(dp(2),1f);
        return v;
    }
    private void choice(LinearLayout row,String title,boolean selected,Runnable click){TextView v=action((selected?"✓  ":"")+title,false,click);v.setBackground(ripple(selected?palette.selected:palette.bg,12,selected?palette.accent:palette.border));v.setTextColor(selected?palette.accent:palette.text);v.setSelected(selected);v.setContentDescription(title+(selected?", selecionado":""));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.setMarginStart(dp(8));row.addView(v,lp);}
    private TextView action(String title,boolean primary,Runnable click){if(ui!=null&&MobileDesign.modernScreen(page))return ui.button(title,primary,click);TextView v=text(title,14,primary?palette.onAccent:palette.text,true);v.setGravity(Gravity.CENTER);v.setMinimumHeight(dp(48));v.setPadding(dp(9),dp(10),dp(9),dp(10));v.setBackground(ripple(primary?palette.accent:palette.bar,12,primary?0:palette.border));v.setFocusable(true);v.setOnClickListener(w->click.run());return v;}
    private ImageView icon(int id,int size,int color){ImageView v=new ImageView(this);v.setImageResource(id);v.setImageTintList(ColorStateList.valueOf(color));v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;}
    private GradientDrawable shape(int color,int radius,int border){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
    private RippleDrawable ripple(int color,int radius,int border){return new RippleDrawable(ColorStateList.valueOf(0x337F7F7F),shape(color,radius,border),shape(Color.WHITE,radius,0));}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}

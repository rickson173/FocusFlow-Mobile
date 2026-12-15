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
    private static final String[] ICON_NAMES={"ff_home","ff_tasks","ff_focus","ff_history","ff_settings"};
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
    private MobilePage page;
    private boolean light;
    private String deviceId;
    private LinearLayout root,header,content,nav;
    private TextView dataStatusLabel,syncStatusText,pairStatusText;
    private boolean syncProblem=false;
    private ScrollView scroll;
    private View navLine;
    private MobileDatabase database;
    private List<MobileData.Entity> records;
    private MobileData.Dashboard stats;
    private long journalCount;
    private boolean storageOk;
    private boolean showGoals,showArchived,calendarOpen=true;
    private int taskStatus;
    private String taskQuery="",taskCategory="",taskPriority="";
    private java.time.YearMonth calendarMonth=java.time.YearMonth.now();
    private LocalDate selectedDate;
    private MobileHistory.Period historyPeriod=MobileHistory.Period.LAST_7;
    private LocalDate historyAnchor;
    private java.time.YearMonth historyMonth=java.time.YearMonth.now();
    private String historyQuery="",historyGoal=null;
    private int historyPage=0;
    private static final int HISTORY_PAGE_SIZE=20;
    private MobileData.Entity focusHead;
    private MobileFocus activeFocus;
    private FocusDial focusDial;
    private final android.os.Handler timerHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable timerTick=new Runnable(){public void run(){
        if(!localMaintenance&&!SNAPSHOT_BUSY.get()&&storageOk&&activeFocus!=null&&activeFocus.running()){
            Instant now=MobileTime.now(MainActivity.this);if(activeFocus.remainingAt(now)==0&&database.mayFinishFocus(focusVersion())){try{database.focusEnd(focusHead.version,true,now);prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();Toast.makeText(MainActivity.this,tr(activeFocus.rest()?"Descanso concluído!":"Pomodoro concluído!"),Toast.LENGTH_LONG).show();refreshKeepScroll();}catch(RuntimeException e){refreshKeepScroll();}}
            else if(focusDial!=null&&page==MobilePage.FOCUS)updateDial();
        }
        timerHandler.postDelayed(this,500);
    }};
    private int duration(boolean rest){if(storageOk&&pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false))return database.desktopDuration(pairState.desktop.toString(),rest);int n=prefs.getInt(rest?"rest_minutes":"focus_minutes",rest?10:50);return Math.max(1,Math.min(rest?60:180,n));}
    private boolean prepareRest(){return prefs.getBoolean("next_rest",false);}
    private long focusVersion(){return focusHead==null?0:focusHead.version;}


    // Public GitHub releases; checks run only while this activity is visible.
    private static final long RELEASE_INTERVAL_MS=30*60*1000L;
    private boolean releaseVisible,releaseBusy;
    private AlertDialog downloadDialog;
    private java.io.File pendingUpdate;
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
        if(!manual&&(prefs.getString("ui.language","").isEmpty()||activeFocus!=null||directOfferDialog!=null||directCodeDialog!=null||localMaintenance||SNAPSHOT_BUSY.get()))return;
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
                if(!manual&&(activeFocus!=null||directOfferDialog!=null||directCodeDialog!=null||localMaintenance||SNAPSHOT_BUSY.get())){lastReleaseCheck=-1;return;}
                if(error!=null){if(manual)releaseMessage(updateText("Não foi possível consultar o GitHub. Confira a conexão e tente novamente.","Could not check GitHub. Check your connection and try again."));return;}
                if(found.status==ReleaseSupport.Status.AVAILABLE){showReleaseOffer(found,installed);return;}
                if(!manual)return;
                String message;
                switch(found.status){
                    case CURRENT: message=updateText("Nenhuma atualização mais recente disponível.","No newer update available.");break;
                    case NO_ASSET: message=updateText("A nova release ainda não contém o APK oficial.","The new release does not yet include the official APK.");break;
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
        element=MobilePalette.Element.parse(prefs.getString("element",null));
        light=prefs.getBoolean("light",false);
        deviceId=prefs.getString("device_id",null);
        try { UUID.fromString(deviceId); } catch (IllegalArgumentException | NullPointerException e) {
            deviceId=UUID.randomUUID().toString();
            prefs.edit().putString("device_id",deviceId).apply();
        }
        database=new MobileDatabase(this);
        page=MobilePage.parse(state==null?null:state.getString("page"));
        setContentView(resourceId("layout","ff_activity_main"));
        root=findViewById(resourceId("id","ff_root"));header=findViewById(resourceId("id","ff_header"));content=findViewById(resourceId("id","ff_content"));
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
        root.requestApplyInsets();render();readPairing();renderHeader();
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

    @Override protected void onResume(){super.onResume();if(SNAPSHOT_BUSY.get())showSnapshotProgress();else closeSnapshotProgress();if(root!=null){readPairing();refreshKeepScroll();if(PAIR_BUSY.get()){timerHandler.removeCallbacks(pairingPoll);timerHandler.postDelayed(pairingPoll,500);}}timerHandler.removeCallbacks(timerTick);timerHandler.post(timerTick);syncVisible=true;if(prefs.getBoolean("auto_sync",false)){startNearby();if(page==MobilePage.SYNC)refreshKeepScroll();}FocusForeground.visible=true;updateOutsideTimer();timerHandler.removeCallbacks(syncTick);timerHandler.post(syncTick);resumeReleaseChecks();}
    @Override protected void onPause(){pauseReleaseChecks();if(activeFocus==null)MobileSyncJob.disconnect();stopNearby();syncVisible=false;if(directOfferDialog!=null)directOfferDialog.dismiss();if(directCodeDialog!=null)directCodeDialog.cancel();FocusForeground.visible=false;timerHandler.removeCallbacks(syncTick);timerHandler.removeCallbacks(pairingPoll);timerHandler.removeCallbacks(timerTick);super.onPause();}
    @Override protected void onDestroy(){pauseReleaseChecks();if(downloadDialog!=null){downloadDialog.dismiss();downloadDialog=null;}clearPendingUpdate();stopNearby();syncVisible=false;timerHandler.removeCallbacks(syncTick);timerHandler.removeCallbacks(pairingPoll);timerHandler.removeCallbacks(timerTick);if(database!=null)database.close();closeSnapshotProgress();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){out.putString("page",page.name());out.putInt("scroll",scroll.getScrollY());super.onSaveInstanceState(out);}
    @Override public void onBackPressed(){if(page==MobilePage.SYNC)go(MobilePage.SETTINGS);else if(page!=MobilePage.DASHBOARD)go(MobilePage.DASHBOARD);else super.onBackPressed();}
    private void go(MobilePage next){if(page==next)return;content.animate().cancel();page=next;if(next==MobilePage.SYNC){addingDevice=false;showConflicts=false;}render();scroll.scrollTo(0,0);if(pixelMotion()&&android.animation.ValueAnimator.areAnimatorsEnabled()){content.setAlpha(0.78f);content.animate().alpha(1f).setDuration(160).start();}else content.setAlpha(1f);}
    private void changeAppearance(MobilePalette.Element next,boolean bright){element=next;light=bright;prefs.edit().putString("element",element.name()).putBoolean("light",light).apply();int y=scroll.getScrollY();render();scroll.post(()->scroll.scrollTo(0,y));}
    private void refreshKeepScroll(){int y=scroll.getScrollY();render();scroll.post(()->scroll.scrollTo(0,y));updateOutsideTimer();}
    private void loadData(){
        MobileFocus previousFocus=activeFocus;
        storageOk=false;records=null;stats=null;focusHead=null;activeFocus=null;
        try{deviceId=database.identity(deviceId);prefs.edit().putString("device_id",deviceId).apply();focusHead=database.focusHead();activeFocus=focusHead==null||focusHead.deleted()?null:MobileFocus.from(focusHead.fields);Instant now=MobileTime.now(this);if(!localMaintenance&&!SNAPSHOT_BUSY.get()&&activeFocus!=null&&activeFocus.running()&&activeFocus.remainingAt(now)==0&&database.mayFinishFocus(focusVersion())){database.focusEnd(focusHead.version,true,now);prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();focusHead=database.focusHead();activeFocus=null;}if(previousFocus!=null&&activeFocus==null&&focusHead!=null&&focusHead.deleted()&&database.focusFinished())prefs.edit().putBoolean("next_rest",!previousFocus.rest()).apply();records=database.snapshot();stats=new MobileData.Dashboard(records,LocalDate.now(),ZoneId.systemDefault());journalCount=database.eventCount();storageOk=true;}catch(RuntimeException e){android.util.Log.e("FocusFlow","Falha ao carregar armazenamento",e);}
    }
    private void storageError(){infoCard(tr("Dados indisponíveis"),"Não foi possível abrir ou validar o banco local. Nenhum dado foi apagado. Tente novamente.",resourceId("drawable","ff_sync"),"Tentar novamente",this::refreshKeepScroll);}
    private void render(){
        loadData();
        palette=MobilePalette.of(element,light);root.setBackgroundColor(palette.bg);header.setBackgroundColor(palette.bar);nav.setBackgroundColor(palette.bar);navLine.setBackgroundColor(palette.border);
        if(Build.VERSION.SDK_INT>=30){WindowInsetsController ctl=getWindow().getInsetsController();if(ctl!=null){int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ctl.setSystemBarsAppearance(light?mask:0,mask);}}
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|(light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0));
        renderHeader();renderNav();focusDial=null;content.removeAllViews();
        switch(page){case DASHBOARD: dashboard();break;case TASKS: tasks();break;case FOCUS: focus();break;case HISTORY: history();break;case SETTINGS: settings();break;case SYNC: sync();break;}
    }
    private void renderHeader(){
        header.removeAllViews();
        MobilePixelView brand=new MobilePixelView(this,element,palette,true,false,false,pixelMotion());header.addView(brand,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout words=column();words.setPadding(dp(11),0,dp(8),0);header.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        words.addView(text("FocusFlow",23,palette.accent,true));words.addView(text("MOBILE  •  037",10,palette.muted,true));
        LinearLayout status=column();status.setGravity(Gravity.CENTER);status.setPadding(dp(8),dp(5),dp(8),dp(5));status.setBackground(ripple(palette.panel,12,palette.border));status.setMinimumHeight(dp(44));
        status.addView(icon(resourceId("drawable","ff_sync"),20,palette.muted));TextView label=text(dataStatus(),11,palette.muted,true);dataStatusLabel=label;label.setGravity(Gravity.CENTER);status.addView(label);status.setContentDescription(tr("Dispositivos e sincronização"));status.setFocusable(true);status.setOnClickListener(v->go(MobilePage.SYNC));header.addView(status,new LinearLayout.LayoutParams(-2,-2));
    }
    private void renderNav(){nav.removeAllViews();for(int i=0;i<tabs.length;i++){final MobilePage target=tabs[i];boolean active=page.tabPage()==target;LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(62));item.setPadding(dp(2),dp(7),dp(2),dp(6));item.setBackground(ripple(active?palette.selected:palette.bar,12,0));item.addView(icon(icons[i],23,active?palette.accent:palette.muted));TextView label=text(tr(target.tab),11,active?palette.accent:palette.muted,active);label.setGravity(Gravity.CENTER);label.setPadding(0,dp(4),0,0);item.addView(label,new LinearLayout.LayoutParams(-1,-2));item.setSelected(active);item.setContentDescription(tr(target.title)+(active?", selecionado":""));item.setFocusable(true);item.setOnClickListener(v->go(target));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(2),0,dp(2),0);nav.addView(item,lp);}}
    private void heading(String title,String subtitle){content.addView(text(title,28,palette.text,true));TextView s=text(subtitle,14,palette.muted,false);s.setPadding(0,dp(4),0,dp(16));content.addView(s);}
    private void dashboard(){
        String today=LocalDate.now().format(DateTimeFormatter.ofPattern(isEnglishUi()?"EEEE, MMMM d":"EEEE, d 'de' MMMM",uiLocale()));heading(tr("Seu dia"),today.substring(0,1).toUpperCase(uiLocale())+today.substring(1));
        if(!storageOk){storageError();return;}
        LinearLayout hero=card();hero.setBackground(shape(palette.selected,18,palette.border));hero.addView(text(tr("ORGANIZE • FOQUE • EVOLUA"),11,palette.accent,true));spacer(hero,10);hero.addView(text(stats.openTasks==0?"Seu tempo, no seu ritmo.":"Você tem "+stats.openTasks+(stats.openTasks==1?" tarefa pendente.":" tarefas pendentes."),24,palette.text,true));spacer(hero,7);hero.addView(text(stats.doneTasks+" tarefas concluídas · "+stats.activeGoals+" objetivos ativos",14,palette.muted,false));spacer(hero,14);hero.addView(action(tr("Planejar meu dia"),true,()->go(MobilePage.TASKS)));addCard(hero);
        companion();
        section(tr("Visão geral"));LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);metric(row,"Foco hoje",resourceId("drawable","ff_focus"),duration(stats.minutes));metric(row,"Pomodoros hoje",resourceId("drawable","ff_chart"),Long.toString(stats.pomodoros));content.addView(row);spacer(content,10);LinearLayout row2=new LinearLayout(this);row2.setOrientation(LinearLayout.HORIZONTAL);metric(row2,"Tarefas pendentes",resourceId("drawable","ff_tasks"),Long.toString(stats.openTasks));metric(row2,"Objetivos ativos",resourceId("drawable","ff_goal"),Long.toString(stats.activeGoals));content.addView(row2);spacer(content,16);
        weeklyChart();
        infoCard(tr("Consistência"),stats.streak+ (stats.streak==1?" dia consecutivo de foco":" dias consecutivos de foco")+" · Calculada pelo histórico concluído.",resourceId("drawable","ff_chart"),"Ver histórico",()->go(MobilePage.HISTORY));
        section(tr("Próximas ações"));int shown=0;for(MobileData.Entity e:records){if(MobileData.TASK.equals(e.type)&&!"true".equals(e.field("done"))&&shown<3){taskCard(e);shown++;}}if(shown==0)infoCard(tr("Tudo organizado"),"Nenhuma tarefa pendente. Crie uma quando quiser.",resourceId("drawable","ff_tasks"),"Nova tarefa",()->createDialog(false));else content.addView(action(tr("Ver planejamento"),false,()->go(MobilePage.TASKS)));spacer(content,14);
        infoCard(tr("Conectar ao computador"),"Gerencie o pareamento, as alterações pendentes e os conflitos na central.",resourceId("drawable","ff_sync"),"Ver dispositivos",()->go(MobilePage.SYNC));
    }
    private String duration(long min){return min<60?min+" min":(min/60)+"h "+String.format(PT,"%02d",min%60)+"m";}
    private void metric(LinearLayout row,String name,int icon,String value){LinearLayout box=card();box.setPadding(dp(12),dp(12),dp(12),dp(12));box.addView(icon(icon,20,palette.accent));spacer(box,8);box.addView(text(value,23,palette.text,true));box.addView(text(name,12,palette.muted,false));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(row.getChildCount()>0)lp.setMarginStart(dp(10));row.addView(box,lp);}
    private void weeklyChart(){LinearLayout c=card();c.addView(text(tr("Últimos 7 dias"),18,palette.text,true));spacer(c,5);long total=0,max=1;for(long m:stats.dailyMinutes){total+=m;max=Math.max(max,m);}c.addView(text(duration(total)+" de foco concluído",13,palette.muted,false));spacer(c,14);LinearLayout bars=new LinearLayout(this);bars.setGravity(Gravity.BOTTOM);for(int i=0;i<7;i++){LinearLayout day=column();day.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);TextView num=text(Long.toString(stats.dailyMinutes[i]),10,palette.muted,false);num.setGravity(Gravity.CENTER);day.addView(num);spacer(day,4);LinearLayout track=column();track.setGravity(Gravity.BOTTOM);track.setBackground(shape(palette.bg,5,0));View fill=new View(this);fill.setBackground(shape(stats.dailyMinutes[i]==0?palette.border:palette.accent,5,0));track.addView(fill,new LinearLayout.LayoutParams(-1,dp(Math.max(3,(int)(68d*stats.dailyMinutes[i]/max)))));day.addView(track,new LinearLayout.LayoutParams(dp(18),dp(72)));spacer(day,6);LocalDate d=stats.today.minusDays(6-i);day.addView(text(d.format(DateTimeFormatter.ofPattern("dd/MM",PT)),10,palette.muted,false));day.setContentDescription(d+": "+stats.dailyMinutes[i]+" minutos de foco");bars.addView(day,new LinearLayout.LayoutParams(0,-2,1));}c.addView(bars);addCard(c);}
    private void tasks(){
        heading(tr("Planejamento"),"Organize tarefas e objetivos neste celular.");if(!storageOk){storageError();return;}
        LinearLayout tabs=new LinearLayout(this);choice(tabs,tr("Tarefas"),!showGoals,()->{showGoals=false;refreshKeepScroll();});choice(tabs,tr("Objetivos"),showGoals,()->{showGoals=true;refreshKeepScroll();});content.addView(tabs);spacer(content,14);
        if(showGoals){
            content.addView(action(tr("+ Novo objetivo"),true,()->createDialog(true)));spacer(content,12);
            LinearLayout filters=new LinearLayout(this);choice(filters,tr("Ativos"),!showArchived,()->{showArchived=false;refreshKeepScroll();});choice(filters,tr("Arquivados"),showArchived,()->{showArchived=true;refreshKeepScroll();});content.addView(filters);spacer(content,12);
            int n=0;for(MobileData.Entity e:records)if(MobileData.GOAL.equals(e.type)&&MobilePlanning.archived(e)==showArchived){goalCard(e);n++;}if(n==0)infoCard(tr("Nenhum objetivo"),showArchived?"Nenhum objetivo arquivado.":"Crie uma meta diária, semanal ou mensal.",resourceId("drawable","ff_goal"),null,null);return;
        }
        content.addView(action(tr("+ Nova tarefa"),true,()->createDialog(false)));spacer(content,12);
        calendar();LinearLayout filter=card();filter.addView(text("Filtros · "+MobilePlanning.STATUSES[taskStatus],16,palette.text,true));spacer(filter,6);
        filter.addView(text((taskQuery.isEmpty()?"Sem busca":taskQuery)+" · "+(taskCategory.isEmpty()?"Todas as categorias":taskCategory)+" · "+(taskPriority.isEmpty()?"Todas as prioridades":MobilePlanning.priorityLabel(taskPriority)),12,palette.muted,false));spacer(filter,8);
        LinearLayout fr=new LinearLayout(this);choice(fr,tr("Filtrar"),false,this::filterDialog);choice(fr,tr("Limpar"),false,()->{taskStatus=0;taskQuery="";taskCategory="";taskPriority="";selectedDate=null;refreshKeepScroll();});filter.addView(fr);addCard(filter);
        List<MobileData.Entity> items=MobilePlanning.tasks(records,taskQuery,taskStatus,taskCategory,taskPriority,selectedDate,LocalDate.now());section(items.size()+" tarefas encontradas");for(MobileData.Entity e:items)taskCard(e);if(items.isEmpty())infoCard(tr("Nenhuma tarefa encontrada"),"Crie uma tarefa ou altere os filtros.",resourceId("drawable","ff_tasks"),null,null);
    }
    private void calendar(){
        LinearLayout c=card();LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(tr("Calendário"),17,palette.text,true);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));top.addView(action(calendarOpen?"Recolher":"Expandir",false,()->{calendarOpen=!calendarOpen;refreshKeepScroll();}));c.addView(top);
        if(calendarOpen){spacer(c,8);LinearLayout months=new LinearLayout(this);months.setGravity(Gravity.CENTER_VERTICAL);months.addView(action("‹",false,()->{calendarMonth=calendarMonth.minusMonths(1);refreshKeepScroll();}),new LinearLayout.LayoutParams(dp(48),-2));TextView month=text(calendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy",uiLocale())),15,palette.text,true);month.setGravity(Gravity.CENTER);months.addView(month,new LinearLayout.LayoutParams(0,-2,1));months.addView(action("›",false,()->{calendarMonth=calendarMonth.plusMonths(1);refreshKeepScroll();}),new LinearLayout.LayoutParams(dp(48),-2));c.addView(months);spacer(c,6);
            LinearLayout labels=new LinearLayout(this);for(String day:new String[]{"D","S","T","Q","Q","S","S"}){TextView l=text(day,12,palette.muted,true);l.setGravity(Gravity.CENTER);labels.addView(l,new LinearLayout.LayoutParams(0,-2,1));}c.addView(labels);
            Map<LocalDate,Integer> counts=MobilePlanning.dueCounts(records,calendarMonth);int offset=MobilePlanning.monthOffset(calendarMonth),days=calendarMonth.lengthOfMonth();
            for(int week=0;week<(offset+days+6)/7;week++){LinearLayout row=new LinearLayout(this);for(int col=0;col<7;col++){int day=week*7+col-offset+1;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(1),dp(1),dp(1),dp(1));if(day<1||day>days){row.addView(new View(this),lp);continue;}LocalDate date=calendarMonth.atDay(day);int n=counts.getOrDefault(date,0);boolean chosen=date.equals(selectedDate),today=date.equals(LocalDate.now());TextView cell=action(day+(n>0?"\n"+n:""),chosen,()->{selectedDate=date.equals(selectedDate)?null:date;refreshKeepScroll();});cell.setPadding(0,0,0,0);cell.setTextSize(12);cell.setBackground(ripple(chosen?palette.accent:palette.bg,8,today&&!chosen?palette.accent:palette.border));cell.setContentDescription(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+", "+n+" tarefas"+(chosen?", selecionado":""));row.addView(cell,lp);}c.addView(row);}
            spacer(c,8);c.addView(text(tr("Números abaixo dos dias indicam tarefas com prazo."),12,palette.muted,false));
        }
        spacer(c,8);LinearLayout controls=new LinearLayout(this);choice(controls,tr("Hoje"),false,()->{calendarMonth=java.time.YearMonth.now();selectedDate=LocalDate.now();refreshKeepScroll();});choice(controls,tr("Todos os dias"),selectedDate==null,()->{selectedDate=null;refreshKeepScroll();});c.addView(controls);if(selectedDate!=null){spacer(c,6);c.addView(text("Prazo selecionado: "+dateLabel(selectedDate.toString()),13,palette.accent,true));}addCard(c);
    }
    private String dateLabel(String date){return date.isEmpty()?"Sem prazo":LocalDate.parse(date).format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT));}
    private void taskCard(MobileData.Entity e){
        LinearLayout c=card();boolean done=MobilePlanning.done(e),late=MobilePlanning.overdue(e,LocalDate.now());int priorityColor="ALTA".equals(e.field("priority"))?(light?0xffad2828:0xffff8585):"BAIXA".equals(e.field("priority"))?(light?0xff197047:0xff80dca6):(light?0xff8b5b00:0xffffce77);
        View line=new View(this);line.setBackground(shape(priorityColor,3,0));c.addView(line,new LinearLayout.LayoutParams(-1,dp(3)));spacer(c,8);TextView title=text(e.field("title"),17,palette.text,true);if(done)title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);c.addView(title);spacer(c,5);c.addView(text((done?"Concluída":late?"Atrasada":"Pendente")+" · "+MobilePlanning.priorityLabel(e.field("priority")),13,priorityColor,true));if(!e.field("description").isEmpty()){spacer(c,6);c.addView(text(e.field("description"),14,palette.text,false));}spacer(c,6);c.addView(text(e.field("category")+" · "+MobilePlanning.goalName(records,e.field("goal"))+"\n"+dateLabel(e.field("due")),13,palette.muted,false));spacer(c,10);
        c.addView(action(done?"Reabrir tarefa":"Concluir tarefa",!done,()->toggleField(e,"done",!done)));spacer(c,6);LinearLayout r=new LinearLayout(this);choice(r,tr("Editar"),false,()->editor(false,e));choice(r,tr("Excluir"),false,()->deleteRecord(e));c.addView(r);addCard(c);
    }
    private void goalCard(MobileData.Entity e){LinearLayout c=card();c.addView(text(e.field("name"),18,palette.text,true));spacer(c,6);c.addView(text(e.field("category")+" · "+MobilePlanning.periodLabel(e.field("period")),13,palette.muted,false));spacer(c,6);c.addView(text("Meta: "+e.field("target")+" pomodoros",16,palette.accent,true));if(!e.field("description").isEmpty()){spacer(c,6);c.addView(text(e.field("description"),14,palette.text,false));}spacer(c,10);c.addView(action(MobilePlanning.archived(e)?"Reativar objetivo":"Arquivar objetivo",false,()->toggleField(e,"archived",!MobilePlanning.archived(e))));spacer(c,6);LinearLayout r=new LinearLayout(this);choice(r,tr("Editar"),false,()->editor(true,e));choice(r,tr("Excluir"),false,()->deleteRecord(e));c.addView(r);addCard(c);}
    private void toggleField(MobileData.Entity e,String key,boolean value){try{Map<String,String> m=new TreeMap<>(e.fields);m.put(key,Boolean.toString(value));database.write(e.type,e.id,e.version,m);refreshKeepScroll();kickSync();}catch(RuntimeException ex){saveError();}}
    private void deleteRecord(MobileData.Entity e){boolean goal=MobileData.GOAL.equals(e.type);if(goal&&MobilePlanning.linked(records,e.id)){new AlertDialog.Builder(this).setTitle(tr("Objetivo vinculado")).setMessage("Este objetivo possui tarefas vinculadas. Arquive-o ou remova os vínculos antes de excluir.").setPositiveButton("OK",null).show();return;}new AlertDialog.Builder(this).setTitle(goal?"Excluir objetivo?":"Excluir tarefa?").setMessage("Excluir \""+e.field(goal?"name":"title")+"\"? O histórico de eventos será preservado.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Excluir"),(d,w)->{try{database.write(e.type,e.id,e.version,null);refreshKeepScroll();kickSync();}catch(RuntimeException ex){saveError();}}).show();}
    private void saveError(){Toast.makeText(this,"Não foi possível salvar. Atualize e tente novamente.",Toast.LENGTH_LONG).show();refreshKeepScroll();}
    private void createDialog(boolean goal){editor(goal,null);}
    private EditText field(LinearLayout parent,String label,String value,int max,boolean multiline){parent.addView(text(label,13,palette.muted,true));EditText e=new EditText(this);e.setTextColor(palette.text);e.setHintTextColor(palette.muted);e.setSingleLine(!multiline);if(multiline){e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMinLines(2);}e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});e.setText(value);parent.addView(e,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return e;}
    private android.widget.ArrayAdapter<String> spinnerAdapter(List<String> items){android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,items){@Override public View getView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getView(p,v,g);t.setTextColor(palette.text);return t;}@Override public View getDropDownView(int p,View v,android.view.ViewGroup g){TextView t=(TextView)super.getDropDownView(p,v,g);t.setTextColor(palette.text);t.setBackgroundColor(palette.panel);return t;}};adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return adapter;}
    private android.widget.Spinner dropdown(LinearLayout parent,String label,List<String> items,int selected){parent.addView(text(label,13,palette.muted,true));android.widget.Spinner s=new android.widget.Spinner(this);s.setAdapter(spinnerAdapter(items));s.setSelection(Math.max(0,selected));s.setMinimumHeight(dp(48));parent.addView(s,new LinearLayout.LayoutParams(-1,-2));spacer(parent,10);return s;}

    private LinearLayout dialogFields(){LinearLayout form=column();form.setPadding(dp(20),dp(12),dp(20),dp(8));form.setBackgroundColor(palette.panel);return form;}
    private ScrollView dialogScroll(LinearLayout form){ScrollView s=new ScrollView(this);s.setFillViewport(false);s.addView(form);return s;}
    private void filterDialog(){LinearLayout form=dialogFields();EditText query=field(form,"Buscar título, descrição ou objetivo",taskQuery,160,false);android.widget.Spinner status=dropdown(form,"Situação",java.util.Arrays.asList(MobilePlanning.STATUSES),taskStatus);List<String> cats=new ArrayList<>();cats.add("Todas as categorias");cats.addAll(MobilePlanning.categories(records));android.widget.Spinner category=dropdown(form,"Categoria",cats,taskCategory.isEmpty()?0:cats.indexOf(taskCategory));List<String> priorities=java.util.Arrays.asList("Todas as prioridades","Baixa","Normal","Alta");android.widget.Spinner priority=dropdown(form,"Prioridade",priorities,taskPriority.isEmpty()?0:java.util.Arrays.asList(MobilePlanning.PRIORITIES).indexOf(taskPriority)+1);new AlertDialog.Builder(this).setTitle(tr("Filtrar tarefas")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Aplicar"),(d,w)->{taskQuery=query.getText().toString();taskStatus=status.getSelectedItemPosition();taskCategory=category.getSelectedItemPosition()==0?"":cats.get(category.getSelectedItemPosition());taskPriority=priority.getSelectedItemPosition()==0?"":MobilePlanning.PRIORITIES[priority.getSelectedItemPosition()-1];refreshKeepScroll();}).show();}
    private void editor(boolean goal,MobileData.Entity old){
        if(!storageOk)return;LinearLayout form=dialogFields();EditText name=field(form,goal?"Nome do objetivo":"Título da tarefa",old==null?"":old.field(goal?"name":"title"),old!=null&&old.field(goal?"name":"title").length()>120?160:120,false);EditText desc=field(form,tr("Descrição (opcional)"),old==null?"":old.field("description"),2000,true);List<String> known=MobilePlanning.categories(records);String currentCategory=old==null?"Sem categoria":old.field("category");if(!known.contains(currentCategory))known.add(currentCategory);android.widget.Spinner cat=dropdown(form,"Categoria",known,known.indexOf(currentCategory));
        final EditText target;final android.widget.Spinner period,priority,goalChoice;final List<String> goalIds=new ArrayList<>();final LocalDate[] due={old==null?(page==MobilePage.TASKS?selectedDate:null):old.field("due").isEmpty()?null:LocalDate.parse(old.field("due"))};
        if(goal){target=field(form,"Meta de pomodoros (1 a 200)",old==null?"5":old.field("target"),3,false);target.setInputType(InputType.TYPE_CLASS_NUMBER);period=dropdown(form,"Período",java.util.Arrays.asList("Diária","Semanal","Mensal"),old==null?1:java.util.Arrays.asList(MobilePlanning.PERIODS).indexOf(old.field("period")));priority=null;goalChoice=null;}
        else{target=null;period=null;List<String> names=new ArrayList<>();names.add("Sem objetivo");goalIds.add("");String current=old==null?"":old.field("goal");for(MobileData.Entity e:records)if(MobileData.GOAL.equals(e.type)&&(!MobilePlanning.archived(e)||e.id.equals(current))){goalIds.add(e.id);names.add(e.field("name")+(MobilePlanning.archived(e)?" (arquivado)":""));}if(!goalIds.contains(current)){goalIds.add(current);names.add("Objetivo indisponível");}goalChoice=dropdown(form,"Objetivo vinculado",names,goalIds.indexOf(current));priority=dropdown(form,"Prioridade",java.util.Arrays.asList("Baixa","Normal","Alta"),old==null?1:java.util.Arrays.asList(MobilePlanning.PRIORITIES).indexOf(old.field("priority")));
            form.addView(text(tr("Prazo (opcional)"),13,palette.muted,true));TextView date=text(due[0]==null?"Sem prazo":dateLabel(due[0].toString()),15,palette.text,true);form.addView(date);spacer(form,6);LinearLayout dr=new LinearLayout(this);choice(dr,tr("Selecionar data"),false,()->{LocalDate initial=due[0]==null?LocalDate.now():due[0];new android.app.DatePickerDialog(this,(v,y,m,d)->{due[0]=LocalDate.of(y,m+1,d);date.setText(dateLabel(due[0].toString()));},initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth()).show();});choice(dr,tr("Sem prazo"),false,()->{due[0]=null;date.setText(tr("Sem prazo"));});form.addView(dr);}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(old==null?(goal?"Novo objetivo":"Nova tarefa"):(goal?"Editar objetivo":"Editar tarefa")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Salvar"),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{Map<String,String> m;try{m=goal?MobilePlanning.goal(old,name.getText().toString(),desc.getText().toString(),known.get(cat.getSelectedItemPosition()),Integer.parseInt(target.getText().toString()),MobilePlanning.PERIODS[period.getSelectedItemPosition()],LocalDate.now()):MobilePlanning.task(old,name.getText().toString(),desc.getText().toString(),known.get(cat.getSelectedItemPosition()),goalIds.get(goalChoice.getSelectedItemPosition()),due[0],MobilePlanning.PRIORITIES[priority.getSelectedItemPosition()]);}catch(RuntimeException ex){Toast.makeText(this,"Confira o nome, os campos e a meta (1 a 200).",Toast.LENGTH_LONG).show();return;}try{if(old==null)database.create(goal?MobileData.GOAL:MobileData.TASK,m);else database.write(old.type,old.id,old.version,m);dialog.dismiss();if(old==null&&page==MobilePage.TASKS){if(goal)showArchived=false;else{taskStatus=0;taskQuery="";taskCategory="";taskPriority="";selectedDate=due[0];if(due[0]!=null)calendarMonth=java.time.YearMonth.from(due[0]);}}refreshKeepScroll();kickSync();}catch(RuntimeException ex){dialog.dismiss();saveError();}}));dialog.show();
    }
    private void updateDial(){if(focusDial==null)return;boolean rest=prepareRest();if(activeFocus==null){long ms=duration(rest)*60000L;focusDial.update(ms,ms,rest?"DESCANSO":"PRONTO PARA FOCAR");}else{focusDial.update(activeFocus.remainingAt(MobileTime.now(this)),activeFocus.minutes*60000L,activeFocus.running()?(activeFocus.remainingAt(MobileTime.now(this))==0?"AGUARDANDO SINCRONIZAÇÃO":activeFocus.rest()?"DESCANSO":"EM FOCO"):"PAUSADO");}}
    private void focus(){
        heading("Focus","Concentre-se no que importa.");if(!storageOk){storageError();return;}
        boolean rest=activeFocus==null?prepareRest():activeFocus.rest();LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout modes=new LinearLayout(this);if(activeFocus==null){choice(modes,"Foco",!rest,()->{prefs.edit().putBoolean("next_rest",false).apply();refreshKeepScroll();});choice(modes,"Descanso",rest,()->{prefs.edit().putBoolean("next_rest",true).apply();refreshKeepScroll();});c.addView(modes);}else c.addView(text(rest?"Sessão de descanso":"Sessão de foco",16,palette.accent,true));
        focusDial=new FocusDial(this,palette);c.addView(focusDial,new LinearLayout.LayoutParams(-1,dp(270)));updateDial();
        if(activeFocus==null){
            c.addView(action(rest?"Iniciar descanso":"Iniciar foco",true,()->startFocusDialog(rest)));spacer(c,8);c.addView(action(tr("Ajustar duração"),false,this::durationDialog));
        }else{
            MobileFocus f=activeFocus;String task=f.taskName.isEmpty()?"Sem tarefa":f.taskName;String goal=f.goalName.isEmpty()?"Sem objetivo":f.goalName;if(!rest){TextView linked=text(task+" · "+goal,14,palette.muted,false);linked.setGravity(Gravity.CENTER);c.addView(linked);spacer(c,10);}
            c.addView(action(f.running()?"Pausar":"Continuar",true,()->{try{Instant now=MobileTime.now(this);if(activeFocus.remainingAt(now)==0){if(!database.mayFinishFocus(focusVersion())){Toast.makeText(this,"Aguardando conclusão no dispositivo de origem.",Toast.LENGTH_SHORT).show();return;}database.focusEnd(focusVersion(),true,now);prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();}else database.focusChange(focusVersion(),activeFocus.toggle(now),now);refreshKeepScroll();kickSync();}catch(RuntimeException e){saveError();}}));spacer(c,8);
            c.addView(action(tr("Cancelar sessão"),false,()->new AlertDialog.Builder(this).setTitle(tr("Cancelar sessão?")).setMessage(tr("A sessão incompleta não será contabilizada como pomodoro.")).setNegativeButton(tr("Voltar"),null).setPositiveButton(tr("Cancelar sessão"),(d,w)->{try{if(activeFocus==null||!activeFocus.interval.equals(f.interval))return;Instant now=MobileTime.now(this);boolean finish=activeFocus.running()&&activeFocus.remainingAt(now)==0;if(finish&&!database.mayFinishFocus(focusVersion())){Toast.makeText(this,"Aguardando conclusão no dispositivo de origem.",Toast.LENGTH_SHORT).show();return;}database.focusEnd(focusVersion(),finish,now);if(finish)prefs.edit().putBoolean("next_rest",!activeFocus.rest()).apply();refreshKeepScroll();}catch(RuntimeException e){saveError();}}).show()));
        }
        addCard(c);companion();infoCard(tr("Sessão sincronizável"),"Com a rede ativa, início, pausa, retomada e encerramento compatíveis são trocados. Apenas o aparelho que iniciou a sessão registra a conclusão automática. O celular usa o horário estimado do PC quando conectado. Mantenha data e hora automáticas nos dois aparelhos.",resourceId("drawable","ff_sync"),null,null);
    }
    private void durationDialog(){if(pairState!=null&&pairState.paired&&prefs.getBoolean("auto_sync",false)){new AlertDialog.Builder(this).setTitle(tr("Duração compartilhada")).setMessage("Com a sincronização ativa, ajuste as durações padrão nas configurações do PC. O celular acompanha esses valores.").setPositiveButton("OK",null).show();return;}LinearLayout form=dialogFields();EditText focus=field(form,"Foco (1–180 min)",Integer.toString(duration(false)),3,false);focus.setInputType(InputType.TYPE_CLASS_NUMBER);EditText rest=field(form,"Descanso (1–60 min)",Integer.toString(duration(true)),2,false);rest.setInputType(InputType.TYPE_CLASS_NUMBER);AlertDialog d=new AlertDialog.Builder(this).setTitle(tr("Durações padrão")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Salvar"),null).create();d.setOnShowListener(w->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int f=Integer.parseInt(focus.getText().toString()),r=Integer.parseInt(rest.getText().toString());if(f<1||f>180||r<1||r>60)throw new IllegalArgumentException();prefs.edit().putInt("focus_minutes",f).putInt("rest_minutes",r).apply();d.dismiss();refreshKeepScroll();}catch(RuntimeException e){Toast.makeText(this,"Confira as durações.",Toast.LENGTH_SHORT).show();}}));d.show();}
    private void startFocusDialog(boolean rest){
        if(rest){startFocus(true,null,null);return;}
        LinearLayout form=dialogFields();List<MobileData.Entity> source=database.snapshot();
        List<MobileData.Entity> goals=new ArrayList<>();goals.add(null);goals.addAll(MobilePlanning.focusGoals(source));
        List<String> goalNames=new ArrayList<>();goalNames.add("Sem objetivo");for(int i=1;i<goals.size();i++)goalNames.add(goals.get(i).field("name"));
        android.widget.Spinner g=dropdown(form,"Objetivo (opcional)",goalNames,0);
        List<MobileData.Entity> tasks=new ArrayList<>();tasks.add(null);
        android.widget.Spinner t=dropdown(form,"Tarefa (opcional)",java.util.Collections.singletonList("Sem tarefa"),0);
        final String[] shownGoal={null};
        Runnable filter=()->{int gi=g.getSelectedItemPosition();String goalId=gi>0&&gi<goals.size()?goals.get(gi).id:"";
            if(goalId.equals(shownGoal[0]))return;
            int ti=t.getSelectedItemPosition();String oldId=ti>0&&ti<tasks.size()?tasks.get(ti).id:"";
            tasks.clear();tasks.add(null);tasks.addAll(MobilePlanning.focusTasks(source,goalId));
            List<String> names=new ArrayList<>();names.add("Sem tarefa");int selected=0;
            for(int i=1;i<tasks.size();i++){names.add(tasks.get(i).field("title"));if(tasks.get(i).id.equals(oldId))selected=i;}
            t.setAdapter(spinnerAdapter(names));t.setSelection(selected);shownGoal[0]=goalId;
        };
        g.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> parent,View v,int position,long id){filter.run();}
            public void onNothingSelected(android.widget.AdapterView<?> parent){filter.run();}
        });filter.run();
        new AlertDialog.Builder(this).setTitle("Iniciar foco · "+duration(false)+" min").setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Iniciar"),(d,w)->{
            filter.run();int gi=g.getSelectedItemPosition(),ti=t.getSelectedItemPosition();
            startFocus(false,ti>0&&ti<tasks.size()?tasks.get(ti):null,gi>0&&gi<goals.size()?goals.get(gi):null);
        }).show();
    }
    private void startFocus(boolean rest,MobileData.Entity task,MobileData.Entity goal){try{
        if(!rest){List<MobileData.Entity> current=database.snapshot();String goalId=goal==null?"":goal.id;String taskId=task==null?"":task.id;
            goal=MobilePlanning.focusSelection(MobilePlanning.focusGoals(current),goalId);
            task=MobilePlanning.focusSelection(MobilePlanning.focusTasks(current,goalId),taskId);
        }
        Instant now=MobileTime.now(this);MobileFocus f=MobileFocus.start(rest,duration(rest),now,goal==null?"":goal.id,task==null?"":task.id,goal==null?"":goal.field("name"),task==null?"":task.field("title"));database.focusChange(focusVersion(),f,now);refreshKeepScroll();kickSync();
    }catch(RuntimeException e){new AlertDialog.Builder(this).setTitle(tr("Não foi possível iniciar")).setMessage("Os dados podem ter mudado. Confira a seleção e tente novamente.").setPositiveButton("OK",null).show();refreshKeepScroll();}}

    private String shortDate(LocalDate d){return d.format(DateTimeFormatter.ofPattern("dd/MM",PT));}
    private String fullDate(LocalDate d){return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT));}
    private void history(){
        heading(tr("Histórico e estatísticas"),"Acompanhe seu tempo de foco e sua evolução.");if(!storageOk){storageError();return;}
        ZoneId zone=ZoneId.systemDefault();LocalDate today=LocalDate.now(zone),anchor=historyAnchor==null?today:historyAnchor;
        LocalDate from=historyPeriod.start(anchor),until=historyPeriod.end(anchor);
        List<MobileData.Entity> all=MobileHistory.sessions(records);
        List<MobileData.Entity> filtered=MobileHistory.filter(all,from,until,zone,historyQuery,historyGoal);
        LinearLayout filters=card();filters.addView(text("Período · "+historyPeriod.label,17,palette.text,true));spacer(filters,5);
        filters.addView(text(fullDate(from)+" – "+fullDate(until.minusDays(1)),14,palette.muted,false));spacer(filters,8);
        LinearLayout move=new LinearLayout(this);choice(move,tr("‹ Anterior"),false,()->{historyAnchor=historyPeriod.move(anchor,-1);historyPage=0;refreshKeepScroll();});choice(move,"Atual",historyAnchor==null,()->{historyAnchor=null;historyPage=0;refreshKeepScroll();});choice(move,"Próximo ›",false,()->{LocalDate next=historyPeriod.move(anchor,1);if(!historyPeriod.start(next).isAfter(today)){historyAnchor=next;historyPage=0;refreshKeepScroll();}});filters.addView(move);spacer(filters,8);
        filters.addView(text((historyQuery.isEmpty()?"Sem busca":historyQuery)+" · "+(historyGoal==null?"Todos os objetivos":historyGoal.isEmpty()?"Sem objetivo":historyGoalLabel(all,historyGoal)),12,palette.muted,false));spacer(filters,8);
        LinearLayout buttons=new LinearLayout(this);choice(buttons,tr("Filtrar"),false,()->historyFilter(all));choice(buttons,tr("Limpar"),false,()->{historyQuery="";historyGoal=null;historyPeriod=MobileHistory.Period.LAST_7;historyAnchor=null;historyPage=0;refreshKeepScroll();});filters.addView(buttons);addCard(filters);
        MobileHistory.Total total=MobileHistory.total(filtered,zone);LinearLayout r=new LinearLayout(this);metric(r,"Tempo de foco",resourceId("drawable","ff_focus"),duration(total.minutes));metric(r,"Pomodoros",resourceId("drawable","ff_chart"),Long.toString(total.count));content.addView(r);spacer(content,12);
        LinearLayout r2=new LinearLayout(this);metric(r2,"Dias ativos no período",resourceId("drawable","ff_calendar"),Integer.toString(total.dates.size()));metric(r2,"Sequência atual (geral)",resourceId("drawable","ff_chart"),stats.streak+" d");content.addView(r2);spacer(content,14);
        historyChart(filtered,from,until,zone);consistency(all,today,zone);
        goalStatistics(all,filtered,today,zone);
        int pages=MobileHistory.pages(filtered.size(),HISTORY_PAGE_SIZE);historyPage=Math.max(0,Math.min(historyPage,pages-1));
        section("Sessões concluídas · "+filtered.size());
        if(filtered.isEmpty())infoCard(tr("Nenhuma sessão no período"),"Conclua uma sessão de foco ou altere os filtros.",resourceId("drawable","ff_history"),null,null);
        else {int first=historyPage*HISTORY_PAGE_SIZE,last=Math.min(filtered.size(),first+HISTORY_PAGE_SIZE);for(int i=first;i<last;i++)historySession(filtered.get(i),zone);if(pages>1){LinearLayout c=card();c.addView(text("Página "+(historyPage+1)+" de "+pages+" · "+(first+1)+"–"+last+" de "+filtered.size(),14,palette.text,true));spacer(c,8);LinearLayout row=new LinearLayout(this);choice(row,tr("‹ Anterior"),false,()->{if(historyPage>0){historyPage--;refreshHistoryPage();}});choice(row,tr("Próxima ›"),false,()->{if(historyPage+1<pages){historyPage++;refreshHistoryPage();}});c.addView(row);addCard(c);}}
    }
    private void refreshHistoryPage(){render();scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
    private String historyGoalLabel(List<MobileData.Entity> sessions,String id){for(MobileData.Entity e:records)if(MobileData.GOAL.equals(e.type)&&e.id.equals(id))return e.field("name")+(MobilePlanning.archived(e)?" (arquivado)":"");for(MobileData.Entity e:sessions)if(id.equals(e.field("goal")))return (e.field("goalName").isEmpty()?"Objetivo":e.field("goalName"))+" (histórico)";return "Objetivo indisponível";}
    private void historyFilter(List<MobileData.Entity> all){
        LinearLayout form=dialogFields();List<String> periods=new ArrayList<>();for(MobileHistory.Period p:MobileHistory.Period.values())periods.add(p.label);
        android.widget.Spinner period=dropdown(form,"Período",periods,historyPeriod.ordinal());EditText q=field(form,"Buscar tarefa ou objetivo registrado",historyQuery,160,false);
        List<String> ids=new ArrayList<>(),names=new ArrayList<>();ids.add(null);names.add("Todos os objetivos");ids.add("");names.add("Sem objetivo");
        java.util.Set<String> distinct=new java.util.LinkedHashSet<>();for(MobileData.Entity e:records)if(MobileData.GOAL.equals(e.type))distinct.add(e.id);for(MobileData.Entity e:all)if(!e.field("goal").isEmpty())distinct.add(e.field("goal"));if(historyGoal!=null&&!historyGoal.isEmpty())distinct.add(historyGoal);
        for(String id:distinct){ids.add(id);names.add(historyGoalLabel(all,id));}android.widget.Spinner goal=dropdown(form,"Objetivo",names,ids.indexOf(historyGoal));
        new AlertDialog.Builder(this).setTitle(tr("Filtrar histórico")).setView(dialogScroll(form)).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Aplicar"),(d,w)->{MobileHistory.Period next=MobileHistory.Period.values()[period.getSelectedItemPosition()];if(next!=historyPeriod)historyAnchor=null;historyPeriod=next;historyQuery=q.getText().toString();historyGoal=ids.get(goal.getSelectedItemPosition());historyPage=0;refreshKeepScroll();}).show();
    }
    private void historyChart(List<MobileData.Entity> filtered,LocalDate from,LocalDate until,ZoneId zone){
        LinearLayout c=card();c.addView(text(tr("Produtividade no período"),18,palette.text,true));spacer(c,4);c.addView(text("Minutos de foco · filtros aplicados",12,palette.muted,false));spacer(c,14);
        List<MobileHistory.Bucket> buckets=MobileHistory.buckets(filtered,from,until,zone);long max=1;for(MobileHistory.Bucket b:buckets)max=Math.max(max,b.total.minutes);
        for(MobileHistory.Bucket b:buckets){LinearLayout label=new LinearLayout(this);String range=shortDate(b.from)+(b.until.equals(b.from.plusDays(1))?"":"–"+shortDate(b.until.minusDays(1)));label.addView(text(range,12,palette.muted,false),new LinearLayout.LayoutParams(0,-2,1));label.addView(text(duration(b.total.minutes)+" · "+b.total.count+" p",12,palette.text,true));c.addView(label);spacer(c,4);progressBar(c,b.total.minutes,max);spacer(c,10);}addCard(c);
    }
    private void progressBar(LinearLayout parent,long value,long max){LinearLayout track=new LinearLayout(this);track.setBackground(shape(palette.bg,4,palette.border));float ratio=max<=0?0f:(float)Math.max(0,Math.min(1,(double)value/max));if(ratio>0){View fill=new View(this);fill.setBackground(shape(palette.accent,4,0));track.addView(fill,new LinearLayout.LayoutParams(0,-1,ratio));}if(ratio<1)track.addView(new View(this),new LinearLayout.LayoutParams(0,-1,1-ratio));parent.addView(track,new LinearLayout.LayoutParams(-1,dp(9)));}
    private int heatColor(int level){if(level==0)return palette.bg;float f=new float[]{0,.25f,.47f,.72f,1f}[level];int a=palette.bg,b=palette.accent;return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private double channel(int v){double x=v/255d;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
    private int heatText(int color){double luminance=.2126*channel(Color.red(color))+.7152*channel(Color.green(color))+.0722*channel(Color.blue(color));return luminance>.179?Color.BLACK:Color.WHITE;}
    private void consistency(List<MobileData.Entity> all,LocalDate today,ZoneId zone){
        LinearLayout c=card();c.addView(text(tr("Consistência"),18,palette.text,true));spacer(c,5);c.addView(text("Atividade geral · toque em um dia para ver as sessões",12,palette.muted,false));spacer(c,8);
        LinearLayout months=new LinearLayout(this);months.setGravity(Gravity.CENTER_VERTICAL);months.addView(action("‹",false,()->{historyMonth=historyMonth.minusMonths(1);refreshKeepScroll();}),new LinearLayout.LayoutParams(dp(48),-2));TextView month=text(historyMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy",uiLocale())),15,palette.text,true);month.setGravity(Gravity.CENTER);months.addView(month,new LinearLayout.LayoutParams(0,-2,1));months.addView(action("›",false,()->{if(historyMonth.isBefore(java.time.YearMonth.from(today))){historyMonth=historyMonth.plusMonths(1);refreshKeepScroll();}}),new LinearLayout.LayoutParams(dp(48),-2));c.addView(months);spacer(c,8);
        LinearLayout labels=new LinearLayout(this);for(String day:new String[]{"D","S","T","Q","Q","S","S"}){TextView l=text(day,11,palette.muted,true);l.setGravity(Gravity.CENTER);labels.addView(l,new LinearLayout.LayoutParams(0,-2,1));}c.addView(labels);
        Map<LocalDate,MobileHistory.Total> byDay=MobileHistory.daily(all,historyMonth,zone);int offset=MobilePlanning.monthOffset(historyMonth),days=historyMonth.lengthOfMonth();long active=0,minutes=0;
        for(int week=0;week<(offset+days+6)/7;week++){LinearLayout row=new LinearLayout(this);for(int j=0;j<7;j++){int n=week*7+j-offset+1;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(43),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));if(n<1||n>days){row.addView(new View(this),lp);continue;}LocalDate day=historyMonth.atDay(n);MobileHistory.Total t=byDay.get(day);long min=t==null?0:t.minutes;int level=MobileHistory.level(min);if(t!=null&&!day.isAfter(today)){active++;minutes+=min;}boolean selected=historyPeriod==MobileHistory.Period.DAY&&day.equals(historyAnchor);int bg=day.isAfter(today)?palette.panel:heatColor(level);TextView cell=text(Integer.toString(n),12,day.isAfter(today)?palette.muted:level==0?palette.text:heatText(bg),true);cell.setGravity(Gravity.CENTER);cell.setBackground(ripple(bg,6,selected?palette.accent:palette.border));cell.setContentDescription(fullDate(day)+": "+min+" minutos, "+(t==null?0:t.count)+" pomodoros");if(!day.isAfter(today)){cell.setFocusable(true);cell.setOnClickListener(v->{historyPeriod=MobileHistory.Period.DAY;historyAnchor=day;historyQuery="";historyGoal=null;historyPage=0;refreshKeepScroll();});}row.addView(cell,lp);}c.addView(row);}
        spacer(c,8);LinearLayout legend=new LinearLayout(this);legend.setGravity(Gravity.CENTER_VERTICAL);legend.addView(text(tr("Menos"),11,palette.muted,false));for(int i=0;i<5;i++){View swatch=new View(this);swatch.setBackground(shape(heatColor(i),3,palette.border));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(17),dp(17));lp.setMargins(dp(4),0,0,0);legend.addView(swatch,lp);}TextView more=text("  Mais",11,palette.muted,false);legend.addView(more);c.addView(legend);spacer(c,6);c.addView(text("0 · 1–24 · 25–49 · 50–99 · 100+ min",11,palette.muted,false));spacer(c,6);c.addView(text(active+" dias ativos · "+duration(minutes)+" no mês",13,palette.text,true));addCard(c);
    }
    private void goalStatistics(List<MobileData.Entity> all,List<MobileData.Entity> filtered,LocalDate today,ZoneId zone){
        section(tr("Estatísticas por objetivo"));Map<String,List<MobileData.Entity>> groups=new java.util.LinkedHashMap<>();for(MobileData.Entity e:filtered)groups.computeIfAbsent(e.field("goal"),k->new ArrayList<>()).add(e);
        List<String> ids=new ArrayList<>(groups.keySet());ids.sort((a,b)->Long.compare(MobileHistory.total(groups.get(b),zone).minutes,MobileHistory.total(groups.get(a),zone).minutes));
        if(ids.isEmpty())infoCard(tr("Sem atividade no período"),"Os pomodoros vinculados aparecerão aqui.",resourceId("drawable","ff_goal"),null,null);
        for(String id:ids){MobileHistory.Total t=MobileHistory.total(groups.get(id),zone);infoCard(id.isEmpty()?"Sem objetivo":historyGoalLabel(all,id),t.count+" pomodoros · "+duration(t.minutes),resourceId("drawable","ff_goal"),null,null);}
        section(tr("Metas atuais"));boolean found=false;for(MobileData.Entity e:records){if(!MobileData.GOAL.equals(e.type)||MobilePlanning.archived(e))continue;MobileHistory.GoalProgress p=MobileHistory.progress(e,all,today,zone);if(p==null)continue;found=true;LinearLayout c=card();c.addView(text(e.field("name"),16,palette.text,true));spacer(c,5);c.addView(text(p.count+" / "+p.target+" pomodoros · "+duration(p.minutes),14,palette.accent,true));spacer(c,8);progressBar(c,p.count,p.target);spacer(c,6);c.addView(text(fullDate(p.from)+" – "+fullDate(p.until.minusDays(1))+(p.partial?" · desde a revisão da meta":"")+(p.count>=p.target?" · Meta atingida":""),12,palette.muted,false));addCard(c);}if(!found)infoCard(tr("Nenhuma meta ativa"),"Crie objetivos no planejamento para acompanhar seu progresso.",resourceId("drawable","ff_goal"),null,null);
    }
    private void historySession(MobileData.Entity e,ZoneId zone){String name=e.field("taskName").isEmpty()?e.field("goalName"):e.field("taskName");DateTimeFormatter fmt=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm",PT);String end=Instant.parse(e.field("end")).atZone(zone).format(fmt);infoCard(name.isEmpty()?"Sessão de foco":name,e.field("minutes")+" min · "+end+(e.field("goalName").isEmpty()?"":"\nObjetivo: "+e.field("goalName")),resourceId("drawable","ff_focus"),"Detalhes",()->new AlertDialog.Builder(this).setTitle(tr("Sessão de foco")).setMessage("Tarefa: "+(e.field("taskName").isEmpty()?"Sem tarefa":e.field("taskName"))+"\nObjetivo: "+(e.field("goalName").isEmpty()?"Sem objetivo":e.field("goalName"))+"\nTempo de foco: "+e.field("minutes")+" min\nInício: "+Instant.parse(e.field("start")).atZone(zone).format(fmt)+"\nConclusão: "+end).setPositiveButton(tr("Fechar"),null).show());}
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
    private void updateOutsideTimer(){if(localMaintenance||!syncVisible||!storageOk)return;if(activeFocus!=null){FocusForeground.ensure(this);askTimerPermission();}else if(FocusForeground.started)stopService(new android.content.Intent(this,FocusForeground.class));}
    private void outsideTimerSettings(){infoCard(tr("Temporizador fora do app"),"Abra a notificação para ver o relógio grande. Ative a janela flutuante para acompanhar a contagem sobre outros aplicativos; arraste para mover ou toque para abrir o FocusFlow.",resourceId("drawable","ff_focus"),"Configurar temporizador flutuante",()->{prefs.edit().putBoolean("timer_overlay",true).apply();if(!android.provider.Settings.canDrawOverlays(this))startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));else Toast.makeText(this,"Temporizador flutuante habilitado.",Toast.LENGTH_SHORT).show();});LinearLayout c=card();c.addView(action(tr("Permitir notificações do temporizador"),false,()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},410);else startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}));spacer(c,8);c.addView(action(tr("Desativar janela flutuante"),false,()->{prefs.edit().putBoolean("timer_overlay",false).apply();Toast.makeText(this,"Janela flutuante desativada.",Toast.LENGTH_SHORT).show();}));addCard(c);}
    private void settings(){heading(tr("Configurações"),tr("Personalize seu FocusFlow."));LinearLayout language=card();language.addView(text(tr("Idioma"),18,palette.text,true));spacer(language,8);LinearLayout langs=new LinearLayout(this);boolean english="en".equals(prefs.getString("ui.language","pt"));choice(langs,"Português (Brasil)",!english,()->{prefs.edit().putString("ui.language","pt").apply();render();});choice(langs,"English (US)",english,()->{prefs.edit().putString("ui.language","en").apply();render();});language.addView(langs);addCard(language);LinearLayout appearance=card();appearance.addView(text(tr("Aparência"),18,palette.text,true));spacer(appearance,5);appearance.addView(text(tr("Modo de exibição"),13,palette.muted,false));spacer(appearance,10);LinearLayout modes=new LinearLayout(this);choice(modes,tr("Escuro"),!light,()->changeAppearance(element,false));choice(modes,tr("Claro"),light,()->changeAppearance(element,true));appearance.addView(modes);spacer(appearance,16);appearance.addView(text(tr("Temas elementais"),15,palette.text,true));spacer(appearance,10);MobilePalette.Element[] es=MobilePalette.Element.values();for(int i=0;i<es.length;i+=2){LinearLayout r=new LinearLayout(this);for(int j=i;j<i+2;j++){final MobilePalette.Element e=es[j];choice(r,e.title,element==e,()->changeAppearance(e,light));}appearance.addView(r);if(i==0)spacer(appearance,8);}spacer(appearance,10);appearance.addView(text(tr("As cores e os desenhos acompanham o tema selecionado."),12,palette.muted,false));addCard(appearance);pixelSettings();outsideTimerSettings();backupSettings();resetSettings();infoCard(tr("Dispositivos e sincronização"),tr("Opcional: conecte um computador pela rede local."),resourceId("drawable","ff_phone"),"Abrir central",()->go(MobilePage.SYNC));infoCard(updateText("Atualizações","Updates"),updateText("Versão instalada: ","Installed version: ")+GitHubUpdates.version(this)+"\n"+(ApkUpdates.isDev(this)?updateText("Ambiente DEV: atualizações pelo BAT.","DEV environment: updates via BAT."):updateText("Releases oficiais do GitHub. Verificação automática a cada 30 minutos.","Official GitHub releases. Automatic checks every 30 minutes.")),resourceId("drawable","ff_focus"),updateText("Verificar atualizações","Check for updates"),()->checkPublicRelease(true));infoCard(tr("Sobre"),"FocusFlow Mobile • "+GitHubUpdates.version(this)+(ApkUpdates.isDev(this)?" DEV • Build 043":"")+"\n"+updateText("Sincronização local por arquivo e eventos.","Local sync using files and events.")+"\n"+(ApkUpdates.isDev(this)?updateText("Canal de desenvolvimento","Development channel"):updateText("Canal oficial • GitHub Releases","Official channel • GitHub Releases")),resourceId("drawable","ff_focus"),null,null);}
    private static final int QR_REQUEST=606, LAN_REQUEST=607;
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
                if(erase&&error==null){showConflicts=false;conflictOffset=0;taskStatus=0;taskQuery="";taskCategory="";taskPriority="";selectedDate=null;historyGoal=null;historyQuery="";historyPage=0;}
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
    private void connectNearbyCode(NearbyDevices.Peer peer){
        if(PAIR_BUSY.get()){Toast.makeText(this,"Aguarde a sincronização",Toast.LENGTH_SHORT).show();return;}
        EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(29)});input.setHint("XXXX XXXX XXXX XXXX XXXX");
        AlertDialog d=new AlertDialog.Builder(this).setTitle(peer.name).setMessage("Abra Conectar dispositivo no PC e digite o código exibido.").setView(input).setNegativeButton(tr("Cancelar"),null).setNeutralButton(tr("Usar QR"),(a,b)->scanPairing()).setPositiveButton(tr("Conectar"),(a,b)->{String code=input.getText().toString();input.setText("");if(!PAIR_BUSY.compareAndSet(false,true))return;pairMessage="Conectando…";refreshKeepScroll();PAIR_WORK.execute(()->{try{var ticket=MobilePairing.nearbyTicket(peer.address,peer.id,UUID.fromString(deviceId),code);runOnUiThread(()->{PAIR_BUSY.set(false);if(!isDestroyed()&&!isFinishing())authorizeTicket(ticket);});}catch(Exception ex){runOnUiThread(()->{PAIR_BUSY.set(false);if(!isDestroyed()&&!isFinishing()){pairMessage="Código inválido, convite fechado ou PC indisponível.";refreshKeepScroll();Toast.makeText(this,pairMessage,Toast.LENGTH_LONG).show();}});}});}).create();d.show();if(d.getWindow()!=null)d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }
    private boolean directOfferOpen;private long lastDirectOffer;private AlertDialog directOfferDialog,directCodeDialog;
    private void incomingDirect(UUID pc,java.net.InetAddress address){
        if(!syncVisible||isDestroyed()||isFinishing()||nearbyResponder==null||directOfferOpen||PAIR_BUSY.get()||android.os.SystemClock.elapsedRealtime()-lastDirectOffer<5000&&lastDirectOffer!=0)return;
        readPairing();if(pairReadError||pairState!=null&&pairState.paired)return;
        lastDirectOffer=android.os.SystemClock.elapsedRealtime();directOfferOpen=true;
        String name="Computador próximo";for(var p:nearbyPeers)if(p.id.equals(pc)){name=p.name;break;}
        final String display=name;
        AlertDialog d=new AlertDialog.Builder(this).setTitle(tr("Pedido de conexão")).setMessage(display+" deseja se conectar. Aceite apenas se você iniciou o pedido no PC.").setNegativeButton(tr("Recusar"),null).setPositiveButton(tr("Aceitar"),(a,b)->beginDirect(pc,address,display)).create();directOfferDialog=d;d.setOnDismissListener(a->{directOfferOpen=false;directOfferDialog=null;});d.show();
    }
    private void connectNearby(NearbyDevices.Peer peer){
        new AlertDialog.Builder(this).setTitle(peer.name).setMessage("Enviar pedido de conexão ao computador?").setNegativeButton(tr("Cancelar"),null).setNeutralButton(tr("Usar código"),(d,w)->connectNearbyCode(peer)).setPositiveButton(tr("Conectar"),(d,w)->beginDirect(peer.id,peer.address,peer.name)).show();
    }
    private void beginDirect(UUID pc,java.net.InetAddress address,String name){
        readPairing();if(pairReadError||pairState!=null&&!pairState.desktop.equals(pc)){Toast.makeText(this,"Remova o PC anterior antes de conectar outro.",Toast.LENGTH_LONG).show();return;}if(!storageOk||!syncVisible||!PAIR_BUSY.compareAndSet(false,true)){Toast.makeText(this,"Aguarde a sincronização",Toast.LENGTH_SHORT).show();return;}
        pairMessage="Solicitando conexão…";if(page==MobilePage.SYNC)refreshKeepScroll();
        PAIR_WORK.execute(()->{try{DirectPairClient attempt=new DirectPairClient(pc,UUID.fromString(deviceId),address);attempt.begin();runOnUiThread(()->{if(!syncVisible||isDestroyed()||isFinishing()){cancelDirect(attempt);return;}showDirectCode(attempt,name);});}catch(Exception ex){runOnUiThread(()->finishDirect("Não foi possível solicitar. Ative a rede e a visibilidade no PC ou use o QR Code."));}});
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
    private String dataStatus(){if(localMaintenance)return "Desconectando";if(storageOk&&pairState!=null&&pairState.paired&&!pairReadError&&database.needsPairChoice(pairState.desktop.toString()))return "Escolha como sincronizar";if(!prefs.getBoolean("auto_sync",false))return pairState!=null&&pairState.paired&&!pairReadError?"Pausado":"Modo local";if(storageOk&&database.pendingReset()!=null)return "Atualização pendente";return pairState!=null&&pairState.paired&&!pairReadError?(dataExchangeHealthy&&android.os.SystemClock.elapsedRealtime()-lastDataExchange<10000?(verifiedData==1&&storageOk&&!database.hasPendingWrites(deviceId)?"Sincronizado":verifiedData==2?"Dados divergentes":"Atualizando"):"Pareado"):"Local";}
    private long lastDataExchange=0;
    private boolean dataExchangeHealthy=false;
    private int verifiedData=0;
    private final Runnable syncTick=new Runnable(){public void run(){if(!syncVisible||isDestroyed())return;if(snapshotDialog!=null&&!SNAPSHOT_BUSY.get()){closeSnapshotProgress();refreshKeepScroll();}if(prefs.getBoolean("auto_sync",false)&&nearbyResponder==null&&lanAllowed())startNearby();if(prefs.getBoolean("auto_sync",false)&&storageOk&&pairState!=null&&pairState.paired&&!pairReadError&&lanAllowed())startSync();timerHandler.postDelayed(this,syncDelay);}};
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
        if(dataStatusLabel!=null)dataStatusLabel.setText(dataStatus());
        PAIR_WORK.execute(()->{MobileSyncJob.Result result=null;String message;try{result=MobileSyncJob.run(app,owner);message="Troca de dados: "+java.time.LocalTime.now().withNano(0)+" · Enviados: "+result.sent+" · Recebidos: "+result.received+" · Aplicados: "+result.applied+(result.drained?" · Leitura completa":" · Mais páginas pendentes")+(result.issue.isEmpty()?"":" · "+result.issue)+(result.verification==1?" · Registros e versões conferidos":result.verification==2?" · Dados divergentes: revise conflitos ou baixe uma cópia do PC":" · Verificação pendente");}catch(Exception e){message="Sincronização pendente: "+MobileSyncJob.describe(e)+". Nenhum cursor será avançado sem confirmação.";}
            final MobileSyncJob.Result finished=result;final String status=message;PAIR_BUSY.set(false);runOnUiThread(()->{if(isDestroyed()||isFinishing()||epoch!=connectionEpoch||localMaintenance||!prefs.getBoolean("auto_sync",false)||!owner.toString().equals(deviceId))return;syncMessage=status;if(syncStatusText!=null&&page==MobilePage.SYNC)syncStatusText.setText(status);syncProblem=finished==null||!finished.issue.isEmpty();verifiedData=finished==null?0:finished.verification;dataExchangeHealthy=finished!=null&&finished.issue.isEmpty()&&finished.drained;if(dataExchangeHealthy)lastDataExchange=android.os.SystemClock.elapsedRealtime();if(page==MobilePage.SYNC&&pairStatusText!=null)pairStatusText.setText(connectionStatus());syncDelay=finished==null?Math.min(30000,Math.max(1000,syncDelay*2)):(!finished.issue.isEmpty()?1500:100);if(syncVisible){if(finished!=null&&(finished.applied>0||finished.received>0)||page==MobilePage.SYNC&&finished!=null&&finished.sent>0)refreshKeepScroll();else if(dataStatusLabel!=null)dataStatusLabel.setText(dataStatus());timerHandler.removeCallbacks(syncTick);timerHandler.postDelayed(syncTick,syncDelay);}});});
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
    private void scanPairing(){if(!storageOk||PAIR_BUSY.get())return;android.content.Intent scan=new android.content.Intent("com.google.zxing.client.android.SCAN");scan.setClassName(getPackageName(),"com.journeyapps.barcodescanner.CaptureActivity");scan.putExtra("SCAN_FORMATS","QR_CODE");scan.putExtra("SCAN_MODE","QR_CODE_MODE");scan.putExtra("PROMPT_MESSAGE","Aponte para o QR Code do FocusFlow Desktop");scan.putExtra("BEEP_ENABLED",false);try{startActivityForResult(scan,QR_REQUEST);}catch(android.content.ActivityNotFoundException e){new AlertDialog.Builder(this).setTitle("Leitor QR não instalado").setMessage("Execute o BAT Corrigir-ZXing-Mobile.bat do Update 009, sincronize o Gradle e recompile. Também é possível inserir o código manualmente.").setPositiveButton(tr("Inserir código"),(d,w)->manualPairing()).setNegativeButton(tr("Fechar"),null).show();}}
    private static final int DUMP_REQUEST=2701, RESTORE_DUMP_REQUEST=2801;
    private void backupSettings(){LinearLayout c=card();c.addView(text(tr("Backup local"),18,palette.text,true));spacer(c,5);c.addView(text(tr("Salve ou restaure seus dados sem precisar do computador."),13,palette.muted,false));spacer(c,12);c.addView(action(tr("Gerar Dump"),true,this::requestDump));spacer(c,8);c.addView(action(tr("Restaurar Dump"),false,this::requestRestoreDump));addCard(c);}
    private void requestRestoreDump(){
        if(!storageOk||localMaintenance||SNAPSHOT_BUSY.get())return;
        android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);i.addCategory(android.content.Intent.CATEGORY_OPENABLE);i.setType("application/zip");
        try{startActivityForResult(i,RESTORE_DUMP_REQUEST);}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Gerenciador de arquivos indisponível.",Toast.LENGTH_LONG).show();}
    }
    private void confirmRestoreDump(android.net.Uri uri){
        new AlertDialog.Builder(this).setTitle(tr("Restaurar Dump?")).setMessage("Isso substituirá tarefas, objetivos e histórico deste celular. A sincronização com o PC será desconectada. Um foco em andamento não será retomado. Gere um Dump dos dados atuais antes, se desejar preservá-los. O arquivo será validado antes de apagar qualquer registro.").setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Restaurar"),(d,w)->beginRestoreDump(uri)).show();
    }
    private void beginRestoreDump(android.net.Uri uri){
        if(localMaintenance||SNAPSHOT_BUSY.get()||!storageOk)return;
        localMaintenance=true;connectionEpoch++;prefs.edit().putBoolean("auto_sync",false).apply();clearConnectionStatus();stopNearby();MobileSyncJob.disconnect();
        stopService(new android.content.Intent(this,FocusForeground.class));
        android.app.ProgressDialog progress=new android.app.ProgressDialog(this);progress.setTitle("Restaurando Dump");progress.setMessage("Validando e incorporando os dados…");progress.setCancelable(false);progress.show();
        waitRestoreDump(uri,progress,android.os.SystemClock.elapsedRealtime()+30000);
    }
    private void waitRestoreDump(android.net.Uri uri,android.app.ProgressDialog progress,long deadline){
        if(isFinishing()||isDestroyed()){localMaintenance=false;progress.dismiss();return;}
        if(!PAIR_BUSY.compareAndSet(false,true)){if(android.os.SystemClock.elapsedRealtime()<deadline){timerHandler.postDelayed(()->waitRestoreDump(uri,progress,deadline),150);return;}localMaintenance=false;progress.dismiss();Toast.makeText(this,"Sincronização pausada. Tente restaurar novamente.",Toast.LENGTH_LONG).show();return;}
        final android.content.Context app=getApplicationContext();final String owner=deviceId;
        PAIR_WORK.execute(()->{String next=owner;String issue=null;int restored=0;boolean disconnected=true;
            try{
                List<MobileData.Entity> rows;try(java.io.InputStream in=app.getContentResolver().openInputStream(uri)){if(in==null)throw new java.io.IOException("Arquivo indisponível");rows=MobileDump.read(in);}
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
        final android.content.Context app=getApplicationContext();PAIR_WORK.execute(()->{String error=null;try(MobileDatabase db=new MobileDatabase(app)){MobileDump.save(app,destination,name,db.dumpRecords());}catch(Exception ex){error=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();}final String issue=error;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setTitle(issue==null?"Dump gerado!":"Falha ao gerar Dump").setMessage(issue==null?(destination==null?"Arquivo salvo em Downloads:\n"+name:"Arquivo salvo no local escolhido."):issue).setPositiveButton("OK",null).show();});});
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){super.onActivityResult(request,result,data);if(request==UPDATE_PERMISSION_REQUEST){if(pendingUpdate!=null&&getPackageManager().canRequestPackageInstalls())requestApkInstall();else clearPendingUpdate();return;}if(request==QR_REQUEST&&result==RESULT_OK&&data!=null)acceptQr(data.getStringExtra("SCAN_RESULT"));else if(request==DUMP_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null)writeDump(data.getData(),MobileDump.fileName());else if(request==RESTORE_DUMP_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null)confirmRestoreDump(data.getData());}
    private void manualPairing(){EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_VARIATION_PASSWORD);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(512)});input.setHint("focusflow://pair?…");AlertDialog d=new AlertDialog.Builder(this).setTitle(tr("Código de pareamento")).setMessage(tr("Cole o conteúdo do QR gerado no seu PC. Não compartilhe esse convite.")).setView(input).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Conectar"),(dialog,w)->{String code=input.getText().toString().trim();input.setText("");acceptQr(code);}).create();d.show();if(d.getWindow()!=null)d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);}
    private void acceptQr(String raw){if(!storageOk||PAIR_BUSY.get())return;try{authorizeTicket(MobilePairing.Ticket.parse(raw));}catch(RuntimeException e){Toast.makeText(this,"QR inválido ou incompatível com o FocusFlow.",Toast.LENGTH_LONG).show();}}
    private void authorizeTicket(MobilePairing.Ticket t){if(!MobilePairing.ipv4(t.host).isSiteLocalAddress()||t.desktop.toString().equals(deviceId))throw new IllegalArgumentException();new AlertDialog.Builder(this).setTitle(tr("Conectar e sincronizar?")).setMessage(tr("Autorize somente o seu computador. As alterações e o histórico local serão trocados com ele pela rede privada.")).setNegativeButton(tr("Cancelar"),null).setPositiveButton(tr("Conectar"),(d,w)->withLan(()->runPairing(t))).show();}
    private void runPairing(MobilePairing.Ticket ticket){
        if(!storageOk||!PAIR_BUSY.compareAndSet(false,true))return;
        final android.content.Context app=getApplicationContext();final UUID local=UUID.fromString(deviceId);pairMessage="Conectando…";refreshKeepScroll();
        PAIR_WORK.execute(()->{String result;
            try{
                PairingVault.State s=PairingVault.read(app);if(s!=null&&!s.owner.equals(local))throw new IllegalStateException("Credencial pertence a outra identidade local. Revogue no PC antes de esquecer.");
                if(ticket!=null){if(s!=null&&(!s.desktop.equals(ticket.desktop)||!java.security.MessageDigest.isEqual(s.pin,ticket.pin)))throw new IllegalStateException("Já existe outro PC ou identidade cadastrada. Revogue e esqueça antes de trocar.");try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}byte[] token=s==null?MobilePairing.newToken():s.token;s=new PairingVault.State(local,ticket.desktop,ticket.host,ticket.port,ticket.pin,token,ticket.invite,ticket.expiry,false);PairingVault.save(app,s);}
                if(s==null)throw new IllegalStateException("Escaneie um QR primeiro.");
                java.net.InetSocketAddress original=new java.net.InetSocketAddress(MobilePairing.ipv4(s.host),s.port), found=null;long offset=0;
                // Recover a lost pairing acknowledgement by authenticating with the SAME stored token.
                java.util.LinkedHashSet<java.net.InetSocketAddress> candidates=new java.util.LinkedHashSet<>();if(ticket==null||s.paired){candidates.add(new java.net.InetSocketAddress(MobilePairing.ipv4(s.host),MobileSyncJob.DATA_PORT));try{candidates.addAll(MobilePairing.discover(s.desktop));}catch(java.io.IOException ignored){}}candidates.add(original);
                for(java.net.InetSocketAddress endpoint:candidates){try{offset=MobilePairing.ping(endpoint,local,s.desktop,s.pin,s.token);found=endpoint;break;}catch(Exception ignored){}}
                if(found!=null){if(ticket!=null){try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}}PairingVault.save(app,s.confirmed(found));result="Conexão autenticada (ainda não confirma troca de dados). Diferença estimada do relógio do PC: "+offset+" ms. Use Sincronizar agora para trocar eventos.";}
                else if(!s.paired){MobilePairing.pair(s.ticket(),local,s.token);try(MobileDatabase db=new MobileDatabase(app)){db.requirePairChoice();}PairingVault.save(app,s.confirmed(original));result="PC autorizado!";}
                else result="PC indisponível ou acesso revogado. Confira a rede local no Desktop e tente novamente.";
            }catch(MobilePairing.Refused e){result="Convite recusado ou expirado. Se o PC já autorizou este celular, feche o QR, ative a rede e use Testar conexão. Caso contrário, gere outro QR.";}
            catch(javax.net.ssl.SSLException e){result="Não foi possível validar a conexão TLS. Confira o QR e o horário dos dispositivos; não ignore a identidade do certificado.";}
            catch(IllegalStateException e){result=e.getMessage();}
            catch(Exception e){result="Não foi possível confirmar a conexão. Confira o Wi-Fi, firewall e o QR do PC. A credencial pendente é preservada para nova tentativa.";}
            final String message=result;PAIR_BUSY.set(false);runOnUiThread(()->{if(isDestroyed()||isFinishing())return;pairMessage=message;readPairing();if(ticket!=null&&pairState!=null&&pairState.paired&&!pairReadError&&(message.startsWith("PC autorizado")||message.startsWith("Conexão autenticada"))){prefs.edit().putBoolean("auto_sync",true).apply();addingDevice=false;startNearby();pairMessage="Computador autorizado";if(syncVisible&&database.needsPairChoice(pairState.desktop.toString()))showDataChoice(true);else kickSync();}refreshKeepScroll();Toast.makeText(this,pairMessage,Toast.LENGTH_SHORT).show();});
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
    private String connectionStatus(){
        if(localMaintenance)return "Desconectando…";
        if(pairReadError)return "Credencial indisponível";
        if(pairState==null||!pairState.paired)return "Desconectado · nenhum computador vinculado";
        if(storageOk&&database.needsPairChoice(pairState.desktop.toString()))return "Escolha como sincronizar";
        if(!prefs.getBoolean("auto_sync",false))return "Sincronização pausada";
        if(syncProblem)return "Aguardando conexão ou aplicação";
        String status=dataStatus();return "Pareado".equals(status)?"Aguardando conexão":status;
    }
    private void setSyncEnabled(boolean enabled){
        if(localMaintenance)return;
        if(PAIR_BUSY.get()&&(pairState==null||!pairState.paired)){Toast.makeText(this,"Aguarde o pareamento terminar.",Toast.LENGTH_SHORT).show();return;}
        if(enabled){withLan(()->{prefs.edit().putBoolean("auto_sync",true).apply();syncProblem=false;dataExchangeHealthy=false;startNearby();kickSync();refreshKeepScroll();});}
        else{connectionEpoch++;prefs.edit().putBoolean("auto_sync",false).apply();MobileSyncJob.disconnect();stopNearby();clearConnectionStatus();refreshKeepScroll();}
    }
    private void sync(){
        heading(tr("Sincronização"),"Mantenha seus dispositivos atualizados.");readPairing();boolean paired=pairState!=null&&pairState.paired&&!pairReadError,enabled=prefs.getBoolean("auto_sync",false);
        LinearLayout pc=card();android.widget.Switch toggle=new android.widget.Switch(this);toggle.setText(tr("Sincronização automática"));toggle.setTextColor(palette.text);toggle.setChecked(enabled);toggle.setOnCheckedChangeListener((v,on)->{if(PAIR_BUSY.get()&&!paired){v.setOnCheckedChangeListener(null);v.setChecked(!on);refreshKeepScroll();Toast.makeText(this,"Aguarde a operação atual terminar.",Toast.LENGTH_SHORT).show();return;}setSyncEnabled(on);});pc.addView(toggle);
        spacer(pc,12);if(paired){pc.addView(text(tr("Meu computador"),19,palette.text,true));pairStatusText=text(connectionStatus(),14,palette.accent,true);pc.addView(pairStatusText);spacer(pc,8);if(storageOk&&database.needsPairChoice(pairState.desktop.toString())){pc.addView(action(tr("Escolher como sincronizar"),true,()->withLan(()->showDataChoice(true))));spacer(pc,8);}pc.addView(action(tr("Gerenciar"),false,()->new AlertDialog.Builder(this).setTitle(tr("Meu computador")).setItems(new String[]{tr("Sincronizar agora"),tr("Baixar cópia completa do PC"),tr("Esquecer computador")},(dialog,which)->{if(which==0){if(database.needsPairChoice(pairState.desktop.toString()))withLan(()->showDataChoice(true));else if(prefs.getBoolean("auto_sync",false))withLan(this::kickSync);else setSyncEnabled(true);}else if(which==1)withLan(this::confirmSnapshot);else forgetPairing();}).show()));}
        else{pairStatusText=text(connectionStatus(),14,palette.muted,false);pc.addView(pairStatusText);if(enabled&&!pairReadError&&storageOk){spacer(pc,8);pc.addView(action(addingDevice?"Fechar busca":"Adicionar dispositivo",true,()->{addingDevice=!addingDevice;if(addingDevice)withLan(()->{startNearby();scanNearby();});refreshKeepScroll();}));}}
        addCard(pc);
        if(enabled&&addingDevice&&!paired){LinearLayout nearby=card();nearby.addView(text(tr(nearbyScanning?"Procurando aparelhos…":"Computadores próximos"),17,palette.text,true));for(var peer:nearbyPeers){spacer(nearby,10);nearby.addView(text(peer.name,16,palette.text,true));nearby.addView(action(tr("Conectar"),true,()->withLan(()->connectNearby(peer))));}if(nearbyPeers.isEmpty()&&!nearbyScanning)nearby.addView(text(tr("Nenhum computador encontrado."),13,palette.muted,false));spacer(nearby,8);nearby.addView(action(tr("Buscar novamente"),false,()->withLan(this::scanNearby)));spacer(nearby,8);nearby.addView(action(tr("Escanear QR Code"),false,this::scanPairing));spacer(nearby,8);nearby.addView(action(tr("Inserir convite"),false,this::manualPairing));addCard(nearby);}
        if(!pairMessage.isEmpty()&&!paired&&enabled)content.addView(text(pairMessage,13,palette.muted,false));
        if(storageOk&&database.pendingReset()!=null)resetSettings();
        if(storageOk){long real=database.realConflictCount();if(real>0){content.addView(action(showConflicts?"Ocultar conflitos":real+" conflitos para revisar",false,()->{showConflicts=!showConflicts;conflictOffset=0;refreshKeepScroll();}));if(showConflicts)conflictList();}else showConflicts=false;}
        LinearLayout technical=card();technical.addView(action(syncDetailsExpanded?"Ocultar detalhes técnicos":"Detalhes técnicos",false,()->{syncDetailsExpanded=!syncDetailsExpanded;refreshKeepScroll();}));syncStatusText=null;
        if(syncDetailsExpanded){spacer(technical,8);technical.addView(text("ID: "+deviceId,12,palette.muted,false));if(pairState!=null)technical.addView(text("PC: "+pairState.desktop+"\nEndereço: "+pairState.host+":"+pairState.port,12,palette.muted,false));if(storageOk){technical.addView(text(database.syncBreakdown(),12,palette.muted,false));technical.addView(text("Notificações protegidas: "+database.protectedNotifications(),12,palette.muted,false));}technical.addView(text("Diferença de relógio: "+MobileTime.offset(this)+" ms",12,palette.muted,false));syncStatusText=text(syncMessage,13,palette.muted,false);technical.addView(syncStatusText);}addCard(technical);
    }

    private void section(String name){TextView v=text(name,18,palette.text,true);v.setPadding(0,dp(2),0,dp(12));content.addView(v);}
    private void infoCard(String title,String detail,int iconId,String button,Runnable click){LinearLayout c=card();LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.addView(icon(iconId,22,palette.accent));TextView titleView=text(title,17,palette.text,true);titleView.setPadding(dp(10),0,0,0);r.addView(titleView,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);spacer(c,8);c.addView(text(detail,14,palette.muted,false));if(button!=null&&click!=null){spacer(c,12);c.addView(action(button,false,click));}addCard(c);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout card(){LinearLayout v=column();v.setPadding(dp(16),dp(16),dp(16),dp(16));v.setBackground(shape(palette.panel,16,palette.border));return v;}
    private void addCard(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(14);content.addView(v,p);}
    private void spacer(LinearLayout parent,int height){parent.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));v.setLineSpacing(dp(2),1f);return v;}
    private void choice(LinearLayout row,String title,boolean selected,Runnable click){TextView v=action((selected?"✓  ":"")+title,false,click);v.setBackground(ripple(selected?palette.selected:palette.bg,12,selected?palette.accent:palette.border));v.setTextColor(selected?palette.accent:palette.text);v.setSelected(selected);v.setContentDescription(title+(selected?", selecionado":""));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.setMarginStart(dp(8));row.addView(v,lp);}
    private TextView action(String title,boolean primary,Runnable click){TextView v=text(title,14,primary?palette.onAccent:palette.text,true);v.setGravity(Gravity.CENTER);v.setMinimumHeight(dp(48));v.setPadding(dp(9),dp(10),dp(9),dp(10));v.setBackground(ripple(primary?palette.accent:palette.bar,12,primary?0:palette.border));v.setFocusable(true);v.setOnClickListener(w->click.run());return v;}
    private ImageView icon(int id,int size,int color){ImageView v=new ImageView(this);v.setImageResource(id);v.setImageTintList(ColorStateList.valueOf(color));v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;}
    private GradientDrawable shape(int color,int radius,int border){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
    private RippleDrawable ripple(int color,int radius,int border){return new RippleDrawable(ColorStateList.valueOf(0x337F7F7F),shape(color,radius,border),shape(Color.WHITE,radius,0));}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}

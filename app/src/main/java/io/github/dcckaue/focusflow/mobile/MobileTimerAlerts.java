package io.github.dcckaue.focusflow.mobile;

import android.app.*;
import android.content.*;
import android.os.Build;

/** Notify after a successful local FINISH transaction, never on a sync replay or cancellation. */
final class MobileTimerAlerts {
    static final String OPEN_FOCUS="io.github.dcckaue.focusflow.mobile.OPEN_FOCUS";
    static final String AUDIBLE="focusflow_completion_sound_v1",SILENT="focusflow_completion_silent_v1";
    static boolean english(Context c){return "en".equals(c.getSharedPreferences(MobileTime.PREFS,Context.MODE_PRIVATE).getString("ui.language","pt"));}
    static String text(Context c,String pt,String en){return english(c)?en:pt;}
    static Intent open(Context c){return new Intent(c,MainActivity.class).setAction(OPEN_FOCUS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    static PendingIntent tap(Context c){return PendingIntent.getActivity(c,2401,open(c),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void channels(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel loud=new NotificationChannel(AUDIBLE,text(c,"Conclusão de sessão","Session completion"),NotificationManager.IMPORTANCE_DEFAULT);
        NotificationChannel quiet=new NotificationChannel(SILENT,text(c,"Conclusão silenciosa","Silent session completion"),NotificationManager.IMPORTANCE_LOW);
        quiet.setSound(null,null);quiet.enableVibration(false);
        nm.createNotificationChannel(loud);nm.createNotificationChannel(quiet);
    }
    static void completed(Context c,MobileFocus f){
        if(f==null)return;
        try{
            SharedPreferences p=c.getSharedPreferences(MobileTime.PREFS,Context.MODE_PRIVATE);
            if(!p.getBoolean(f.rest()?"timer.alert.rest":"timer.alert.focus",true))return;
            NotificationManager nm=c.getSystemService(NotificationManager.class);if(!nm.areNotificationsEnabled())return;
            if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
            channels(c);boolean sound=p.getBoolean("timer.alert.sound",true);
            String title=f.rest()?text(c,"Descanso concluído","Break complete"):text(c,"Pomodoro concluído","Pomodoro complete");
            String body=f.rest()?text(c,"Pronto para uma nova sessão de foco.","Ready for another focus session."):text(c,"Sessão registrada no histórico.","Session saved to history.");
            int icon=c.getResources().getIdentifier("ff_timer_notification","drawable",c.getPackageName());
            Notification notification=new Notification.Builder(c,sound?AUDIBLE:SILENT).setSmallIcon(icon==0?android.R.drawable.ic_lock_idle_alarm:icon).setContentTitle(title).setContentText(body).setContentIntent(tap(c)).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_REMINDER).build();
            nm.notify(2402,notification);
        }catch(RuntimeException ex){android.util.Log.w("FocusFlow","Completion notification unavailable",ex);}
    }
}

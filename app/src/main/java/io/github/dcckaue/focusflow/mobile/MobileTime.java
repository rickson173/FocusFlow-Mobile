package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.time.Instant;
import java.util.UUID;

/** Common UTC reference for newly created paired intervals. Persist the offset, not a boot-specific clock. */
final class MobileTime {
    static final String PREFS="focusflow_mobile_v1";
    private static final class Anchor {
        final String peer; final long epoch,elapsed,offset;
        Anchor(UUID peer,long epoch,long elapsed,long offset){this.peer=peer.toString();this.epoch=epoch;this.elapsed=elapsed;this.offset=offset;}
    }
    private static volatile Anchor anchor;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    static long offset(Context c){return prefs(c).getLong("pc_clock_offset",0);}
    static Instant now(Context c){Anchor a=anchor;if(a!=null)return Instant.ofEpochMilli(a.epoch+Math.max(0,SystemClock.elapsedRealtime()-a.elapsed));return Instant.now().plusMillis(offset(c));}
    static boolean needsSample(Context c,UUID desktop){Anchor a=anchor;return a==null||!desktop.toString().equals(a.peer)||SystemClock.elapsedRealtime()-a.elapsed>=30_000;}
    static void sample(Context c,UUID desktop,long offset){long wall=System.currentTimeMillis(),mono=SystemClock.elapsedRealtime();anchor=new Anchor(desktop,wall+offset,mono,offset);prefs(c).edit().putString("pc_clock_peer",desktop.toString()).putLong("pc_clock_offset",offset).apply();}
    static void clear(Context c){anchor=null;prefs(c).edit().remove("pc_clock_peer").remove("pc_clock_offset").apply();}
}

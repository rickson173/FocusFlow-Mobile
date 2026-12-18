package io.github.dcckaue.focusflow.mobile;
/** Common bounded retry policy for foreground and service sync. No cursor or protocol changes. */
final class MobileSyncRetry {
    static long next(long previous,boolean success,long normal){
        if(success)return normal;
        return Math.min(30000,Math.max(1000,Math.min(30000,Math.max(0,previous))*2));
    }
    private MobileSyncRetry(){}
}

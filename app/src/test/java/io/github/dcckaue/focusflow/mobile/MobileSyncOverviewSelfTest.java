package io.github.dcckaue.focusflow.mobile;
import static io.github.dcckaue.focusflow.mobile.MobileSyncOverview.*;
public final class MobileSyncOverviewSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    public static void main(String[] args){
        check(Link.MAINTENANCE==link(false,true,true,false,true,false,false,false));
        check(Link.STORAGE==link(false,false,false,true,false,true,true,true));
        check(Link.CREDENTIAL==link(true,false,true,true,false,true,true,true));
        check(Link.LOCAL==link(true,false,false,false,false,true,true,true));
        check(Link.PAIRING==link(true,false,false,false,true,true,true,false));
        check(Link.PAUSED==link(true,false,false,true,true,false,true,true));
        check(Link.PERMISSION==link(true,false,false,true,false,true,false,true));
        check(Link.WAITING==link(true,false,false,true,false,true,true,false));
        check(Link.RECENT==link(true,false,false,true,true,true,true,true));
        check(recent(true,false,1,10000));
        check(!recent(true,false,1,10001));
        check(!recent(false,false,1,2));
        check(!recent(true,true,1,2));
        check(!recent(true,false,0,2));
        check(!recent(true,false,20,2));
        check(Data.UNAVAILABLE==data(false,true,true,true,true,1,true,1,true));
        check(Data.SNAPSHOT==data(true,true,true,true,true,1,true,1,true));
        check(Data.CHOICE==data(true,false,true,true,true,1,true,1,true));
        check(Data.REPLACEMENT==data(true,false,true,false,true,1,true,1,true));
        check(Data.LOCAL==data(true,false,false,false,false,0,false,1,true));
        check(Data.CONFLICT==data(true,false,true,false,false,1,true,1,true));
        check(Data.PENDING==data(true,false,true,false,false,0,true,1,true));
        check(Data.DIVERGENT==data(true,false,true,false,false,0,false,2,true));
        check(Data.UNVERIFIED==data(true,false,true,false,false,0,false,2,false));
        check(Data.UNVERIFIED==data(true,false,true,false,false,0,false,1,false));
        check(Data.UNVERIFIED==data(true,false,true,false,false,0,false,0,true));
        check(Data.VERIFIED==data(true,false,true,false,false,0,false,1,true));
        for(Link v:Link.values())check(!v.title(false).isEmpty()&&!v.title(true).isEmpty());
        for(Data v:Data.values())check(!v.title(false).isEmpty()&&!v.title(true).isEmpty());
        // Every possible presentation flag combination must respect the verification guard.
        for(int flags=0;flags<128;flags++)for(int verification=0;verification<=2;verification++){
            boolean storage=(flags&1)!=0,snapshot=(flags&2)!=0,paired=(flags&4)!=0,choice=(flags&8)!=0,replacement=(flags&16)!=0,pending=(flags&32)!=0,online=(flags&64)!=0;
            for(int conflicts=0;conflicts<=1;conflicts++){
                Data result=data(storage,snapshot,paired,choice,replacement,conflicts,pending,verification,online);
                check((result==Data.VERIFIED)==(storage&&!snapshot&&paired&&!choice&&!replacement&&conflicts==0&&!pending&&verification==1&&online));
            }
        }
        System.out.println("MobileSyncOverview: "+n+" checks OK");
    }
}

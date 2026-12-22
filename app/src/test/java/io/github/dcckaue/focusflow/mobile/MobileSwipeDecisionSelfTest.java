package io.github.dcckaue.focusflow.mobile;

public final class MobileSwipeDecisionSelfTest {
    private static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    public static void main(String[] args){
        check(!MobileSwipeDecision.starts(0,0,8));
        check(!MobileSwipeDecision.starts(-4,0,8));
        check(!MobileSwipeDecision.starts(-50,80,8));
        check(!MobileSwipeDecision.starts(50,0,8));
        check(MobileSwipeDecision.starts(-50,12,8));
        check(!MobileSwipeDecision.confirms(-40,320,72));
        check(!MobileSwipeDecision.confirms(-111,320,72));
        check(MobileSwipeDecision.confirms(-120,320,72));
        check(MobileSwipeDecision.confirms(-80,100,72));
        check(!MobileSwipeDecision.confirms(-80,0,72));
        System.out.println("MobileSwipeDecision: "+n+" checks OK");
    }
}

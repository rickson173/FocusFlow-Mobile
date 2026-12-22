package io.github.dcckaue.focusflow.mobile;

/** Pure gesture rules: horizontal left swipe wins only over a clear vertical scroll. */
final class MobileSwipeDecision {
    static boolean starts(float dx,float dy,float touchSlop){return dx< -touchSlop&&-dx>Math.abs(dy)*1.3f;}
    static boolean confirms(float dx,int width,float minimum){return width>0&&-dx>=Math.min(width*.72f,Math.max(minimum,width*.35f));}
    private MobileSwipeDecision(){}
}

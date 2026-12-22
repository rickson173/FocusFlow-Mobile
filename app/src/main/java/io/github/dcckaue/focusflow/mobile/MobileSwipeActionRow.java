package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Wrap a normal clickable row. The vertical scroll and ordinary child taps remain native. */
final class MobileSwipeActionRow extends FrameLayout {
    private final View foreground;
    private final TextView underlay;
    private final Runnable confirm;
    private final float slop,minimum,dp;
    private float startX,startY;
    private boolean dragging,rejected;
    MobileSwipeActionRow(Context context,View foreground,int surface,String label,int actionColor,Runnable confirm){
        super(context);this.foreground=foreground;this.confirm=confirm;dp=getResources().getDisplayMetrics().density;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();minimum=72*dp;
        setClipChildren(true);setClipToPadding(true);
        underlay=new TextView(context);underlay.setText(label);underlay.setTextColor(Color.WHITE);underlay.setTextSize(14);
        underlay.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);underlay.setPadding(0,0,Math.round(16*dp),0);
        GradientDrawable background=new GradientDrawable();background.setColor(actionColor);background.setCornerRadius(12*dp);
        underlay.setBackground(background);underlay.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);underlay.setVisibility(INVISIBLE);
        addView(underlay,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
        // Hide the underlay under otherwise transparent task rows.
        if(foreground.getBackground()==null)foreground.setBackgroundColor(surface);
        addView(foreground,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    }
    private void begin(MotionEvent e){startX=e.getRawX();startY=e.getRawY();dragging=false;rejected=false;foreground.setTranslationX(0);underlay.setVisibility(INVISIBLE);}
    private void move(MotionEvent e){foreground.setTranslationX(Math.max(-getWidth(),Math.min(0,e.getRawX()-startX)));}
    private boolean tryStart(MotionEvent event){
        if(dragging)return true;if(rejected)return false;
        float dx=event.getRawX()-startX,dy=event.getRawY()-startY;
        if(MobileSwipeDecision.starts(dx,dy,slop)){
            dragging=true;underlay.setVisibility(VISIBLE);
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);move(event);return true;
        }
        if(Math.abs(dy)>slop||dx>slop)rejected=true;
        return false;
    }
    private void reset(){
        foreground.setTranslationX(0);underlay.setVisibility(INVISIBLE);dragging=false;rejected=false;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:begin(event);return false;
            case MotionEvent.ACTION_MOVE:return tryStart(event);
            case MotionEvent.ACTION_POINTER_DOWN:rejected=true;return false;
            case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:reset();return false;
            default:return false;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:begin(event);return true;
            case MotionEvent.ACTION_MOVE:if(tryStart(event))move(event);return true;
            case MotionEvent.ACTION_POINTER_DOWN:reset();rejected=true;return true;
            case MotionEvent.ACTION_UP:
                boolean commit=dragging&&MobileSwipeDecision.confirms(event.getRawX()-startX,getWidth(),minimum);reset();
                if(commit)confirm.run();return true;
            case MotionEvent.ACTION_CANCEL:reset();return true;
            default:return true;
        }
    }
}

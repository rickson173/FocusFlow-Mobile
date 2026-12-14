package io.github.dcckaue.focusflow.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** A bounded, native pixel-art stage. No overlay, network or database work. */
final class MobilePixelView extends View {
    private static final MobileSlimeArt.Action WALK=MobileSlimeArt.Action.WALK;
    private static final MobileSlimeArt.Action[] NORMAL={MobileSlimeArt.Action.COOKIE,MobileSlimeArt.Action.COFFEE,MobileSlimeArt.Action.SWORD,MobileSlimeArt.Action.GLASSES,MobileSlimeArt.Action.DISSOLVE};
    private static final MobileSlimeArt.Action[] SPACE={MobileSlimeArt.Action.ALIEN,MobileSlimeArt.Action.COOKIE,MobileSlimeArt.Action.ASTEROID,MobileSlimeArt.Action.COFFEE,MobileSlimeArt.Action.GLASSES,MobileSlimeArt.Action.SWORD,MobileSlimeArt.Action.DISSOLVE};
    private final boolean clock,pet,effects,animations;
    private final MobilePalette.Element theme;
    private final MobilePalette palette;
    private final Paint paint=new Paint();
    private final Rect visible=new Rect(),dest=new Rect();
    private final RectF tile=new RectF();
    private final Bitmap bitmap;
    private final float density;
    private long lastFrame,lastTap;
    private double age,actionTime;
    private MobileSlimeArt.Action action=WALK;
    private int nextTrick;
    private boolean holding,dragged,right=true,positioned;
    private float left,top,pressX,pressY,grabX;
    private int scale=1;
    MobilePixelView(Context context,MobilePalette.Element theme,MobilePalette palette,boolean clock,boolean pet,boolean effects,boolean animations){
        super(context);this.theme=theme;this.palette=palette;this.clock=clock;this.pet=pet;this.effects=effects;this.animations=animations;density=getResources().getDisplayMetrics().density;
        bitmap=Bitmap.createBitmap(clock?17:MobileSlimeArt.W,clock?17:MobileSlimeArt.H,Bitmap.Config.ARGB_8888);
        paint.setFilterBitmap(false);paint.setAntiAlias(false);
        if(!clock&&pet){setClickable(true);setFocusable(true);setContentDescription("Slime "+theme.title+". Toque para uma animação, toque duas vezes para cambalhota.");}
        else setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private boolean moving(){return animations&&ValueAnimator.areAnimatorsEnabled();}
    private boolean live(){return isAttachedToWindow()&&isShown()&&hasWindowFocus()&&getWindowVisibility()==VISIBLE&&getLocalVisibleRect(visible);}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);lastFrame=0;if(visibility==VISIBLE)invalidate();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);lastFrame=0;if(focus)invalidate();else holding=false;}
    @Override protected void onDetachedFromWindow(){holding=false;lastFrame=0;super.onDetachedFromWindow();}
    private void next(){MobileSlimeArt.Action[] choices=theme==MobilePalette.Element.COSMIC?SPACE:NORMAL;action=choices[nextTrick++%choices.length];actionTime=0;}
    private void tick(double dt){
        age+=dt;if(holding)return;actionTime+=dt;
        if(action==WALK){if(actionTime>=3.4){next();return;}float max=maxLeft();if(max>0){float step=(float)(dt*30*density);left+=right?step:-step;if(left>=max){left=max;right=false;}else if(left<=0){left=0;right=true;}}}
        else if(actionTime>=(action==MobileSlimeArt.Action.FLICK?.95:action==MobileSlimeArt.Action.ALIEN||action==MobileSlimeArt.Action.ASTEROID?4.0:3.0)){action=WALK;actionTime=0;}
    }
    private float maxLeft(){return Math.max(0,getWidth()-MobileSlimeArt.W*scale);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(getWidth()==0||getHeight()==0)return;
        boolean animate=moving(),active=live();long now=SystemClock.uptimeMillis();double dt=animate&&active&&lastFrame!=0?Math.min(.10,Math.max(0,(now-lastFrame)/1000.0)):0;lastFrame=animate&&active?now:0;
        c.save();c.clipRect(0,0,getWidth(),getHeight());
        if(clock){age+=dt;int side=Math.max(1,Math.min(getWidth(),getHeight())/17);int size=side*17;int x=(getWidth()-size)/2,y=(getHeight()-size)/2;paint.setColor(theme==MobilePalette.Element.SNOW?0xff267ba0:theme==MobilePalette.Element.FIRE?0xffa33a16:theme==MobilePalette.Element.COSMIC?0xff6545b2:0xff7543dc);tile.set(0,0,getWidth(),getHeight());c.drawRoundRect(tile,8*density,8*density,paint);drawPixels(c,MobileClockArt.frame(MobileClockArt.Theme.valueOf(theme.name()),(int)(age*16),animate),x,y,side);}
        else{
            scale=Math.max(1,Math.min(Math.round(2*density),Math.min(getWidth()/MobileSlimeArt.W,getHeight()/MobileSlimeArt.H)));
            top=(getHeight()-MobileSlimeArt.H*scale)/2f;
            if(!positioned){left=maxLeft()/2;positioned=true;}left=Math.max(0,Math.min(maxLeft(),left));
            if(animate){if(pet)tick(dt);else age+=dt;}else{action=WALK;actionTime=0;}
            if(effects)particles(c,animate?age:0);
            if(pet)drawPixels(c,MobileSlimeArt.frame(theme,action,age,actionTime,animate,holding,right),Math.round(left),Math.round(top),scale);
        }
        c.restore();if(animate&&active&&(clock||pet||effects))postInvalidateDelayed(clock?80:40);
    }
    private void drawPixels(Canvas c,int[] pixels,int x,int y,int s){int w=bitmap.getWidth(),h=bitmap.getHeight();bitmap.setPixels(pixels,0,w,0,0,w,h);dest.set(x,y,x+w*s,y+h*s);paint.setColor(0xffffffff);c.drawBitmap(bitmap,null,dest,paint);}
    private void particles(Canvas c,double t){if(theme==MobilePalette.Element.CLASSIC)return;int w=getWidth(),h=getHeight(),unit=Math.max(1,Math.round(density));
        for(int i=0;i<30;i++){
            float x=(float)((i*71.13+11+Math.sin(t*.9+i)*7)*unit%Math.max(1,w));
            double phase=((i*19.71+t*(theme==MobilePalette.Element.FIRE?-11:theme==MobilePalette.Element.SNOW?8:0))*unit)%h;if(phase<0)phase+=h;float y=(float)phase;
            int rgb=theme==MobilePalette.Element.SNOW?0x9bdcf7:theme==MobilePalette.Element.FIRE?(i%2==0?0xfb923c:0xffd087):0xc4adff;
            int a=theme==MobilePalette.Element.COSMIC?(int)(85+65*Math.sin(t*2+i)):100+i%3*30;paint.setColor((a<<24)|rgb);int size=(i%4==0?2:1)*unit;c.drawRect(x,y,x+size,y+size,paint);
            if(theme==MobilePalette.Element.COSMIC&&i%6==0){c.drawRect(x-unit,y,x+size+unit,y+unit,paint);c.drawRect(x,y-unit,x+unit,y+size+unit,paint);}
        }
        if(theme==MobilePalette.Element.COSMIC){double p=t%7;if(p<1.1){float x=(float)(w*(.78-p*.45)),y=(float)(h*(.1+p*.55));for(int i=0;i<7;i++){paint.setColor(((180-i*20)<<24)|0xffe5ab);c.drawRect(x+i*unit*2,y-i*unit,x+(i*2+1)*unit,y+(1-i)*unit,paint);}}}
    }
    @Override public boolean onTouchEvent(MotionEvent e){if(clock||!pet)return false;float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN: if(x<left||x>=left+MobileSlimeArt.W*scale||y<top||y>=top+MobileSlimeArt.H*scale)return false;holding=true;dragged=false;pressX=x;pressY=y;grabX=x-left;action=WALK;actionTime=0;invalidate();return true;
        case MotionEvent.ACTION_MOVE: if(!holding)return false;if(Math.abs(x-pressX)>8*density&&Math.abs(x-pressX)>Math.abs(y-pressY)){dragged=true;getParent().requestDisallowInterceptTouchEvent(true);}if(dragged){left=Math.max(0,Math.min(maxLeft(),x-grabX));invalidate();}return true;
        case MotionEvent.ACTION_UP: if(!holding)return false;holding=false;if(!dragged)performClick();getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
        case MotionEvent.ACTION_CANCEL: holding=false;dragged=false;invalidate();return true;
        default:return true;
    }}
    @Override public boolean performClick(){super.performClick();if(moving()){long now=SystemClock.uptimeMillis();if(lastTap!=0&&now-lastTap<380){action=MobileSlimeArt.Action.FLICK;actionTime=0;lastTap=0;}else{next();lastTap=now;}}invalidate();return true;}
}

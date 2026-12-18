package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Native responsive ring, progress grows with elapsed time. Labels scale to the inner ring. */
final class FocusDial extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private final MobilePalette palette;
    private long remaining,total;
    private String label="",caption="";
    FocusDial(Context c,MobilePalette palette){super(c);this.palette=palette;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    void update(long remaining,long total,String label,String caption){this.remaining=remaining;this.total=Math.max(1,total);this.label=label;this.caption=caption;String description=label+", "+MobileFocus.display(remaining)+", "+caption;if(!description.equals(getContentDescription()))setContentDescription(description);invalidate();}
    private void fitted(Canvas c,String text,float x,float y,float target,float maxWidth){
        p.setTextSize(target);float width=p.measureText(text);if(width>maxWidth&&width>0)p.setTextSize(target*maxWidth/width);c.drawText(text,x,y,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float size=Math.min(getWidth(),getHeight()),x=getWidth()/2f,y=getHeight()/2f,r=size*.42f;if(size<=0)return;
        bounds.set(x-r,y-r,x+r,y+r);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(size*.034f);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(palette.border);c.drawOval(bounds,p);
        p.setColor(palette.accent);float sweep=360f*Math.max(0f,Math.min(1f,1f-(float)remaining/total));if(sweep>=359.99f)c.drawOval(bounds,p);else if(sweep>0)c.drawArc(bounds,-90,sweep,false,p);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));p.setColor(palette.accent);fitted(c,label,x,y-size*.12f,size*.054f,size*.65f);
        p.setTypeface(Typeface.create("monospace",Typeface.BOLD));p.setColor(palette.text);fitted(c,MobileFocus.display(remaining),x,y+size*.075f,size*.185f,size*.73f);
        p.setTypeface(Typeface.DEFAULT);p.setColor(palette.muted);fitted(c,caption,x,y+size*.20f,size*.046f,size*.65f);
    }
}

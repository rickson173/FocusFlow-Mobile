package io.github.dcckaue.focusflow.mobile;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Native responsive ring, progress grows with elapsed time. */
final class FocusDial extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();
    private final MobilePalette palette;
    private long remaining,total;
    private String label="PRONTO";
    FocusDial(Context c,MobilePalette palette){super(c);this.palette=palette;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    void update(long remaining,long total,String label){this.remaining=remaining;this.total=Math.max(1,total);this.label=label;String description=label+", "+MobileFocus.display(remaining);if(!description.equals(getContentDescription()))setContentDescription(description);invalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight()),x=getWidth()/2f,y=getHeight()/2f,r=size*.40f;bounds.set(x-r,y-r,x+r,y+r);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(size*.033f);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(palette.border);c.drawOval(bounds,p);p.setColor(palette.accent);float sweep=360f*Math.max(0f,Math.min(1f,1f-(float)remaining/total));if(sweep>0)c.drawArc(bounds,-90,sweep,false,p);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));p.setColor(palette.accent);p.setTextSize(size*.047f);c.drawText(label,x,y-size*.11f,p);p.setTypeface(Typeface.create("monospace",Typeface.BOLD));p.setColor(palette.text);p.setTextSize(size*.163f);c.drawText(MobileFocus.display(remaining),x,y+size*.07f,p);p.setTypeface(Typeface.DEFAULT);p.setColor(palette.muted);p.setTextSize(size*.043f);c.drawText("TEMPO RESTANTE",x,y+size*.19f,p);}
}

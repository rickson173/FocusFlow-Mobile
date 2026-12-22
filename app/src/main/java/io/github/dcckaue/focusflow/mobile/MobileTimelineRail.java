package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Decorative timeline rail. Each row owns its segment, so variable text heights do not break the connector. */
final class MobileTimelineRail extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int lineColor,dotColor;
    private final boolean above,below;
    private final float density;
    MobileTimelineRail(Context context,int lineColor,int dotColor,boolean above,boolean below){
        super(context);this.lineColor=lineColor;this.dotColor=dotColor;this.above=above;this.below=below;
        density=context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float x=getWidth()/2f,y=Math.min(getHeight()/2f,20*density);
        paint.setColor(lineColor);paint.setStrokeWidth(2*density);
        if(above)canvas.drawLine(x,0,x,y,paint);
        if(below)canvas.drawLine(x,y,x,getHeight(),paint);
        paint.setColor(dotColor);canvas.drawCircle(x,y,4*density,paint);
    }
}

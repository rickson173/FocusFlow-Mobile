package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/** Numeric metric sized against its actual card width, including large system fonts. */
final class MobileMetricValue extends TextView {
    private final float preferredPx;
    MobileMetricValue(Context context,int preferredSp){
        super(context);
        preferredPx=TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,preferredSp,getResources().getDisplayMetrics());
        setSingleLine(true);
        setHorizontallyScrolling(false);
        setMaxLines(1);
        setEllipsize(null);
        setTextSize(TypedValue.COMPLEX_UNIT_PX,preferredPx);
    }
    @Override protected void onMeasure(int widthMeasureSpec,int heightMeasureSpec){
        float fit=preferredPx;
        if(View.MeasureSpec.getMode(widthMeasureSpec)!=View.MeasureSpec.UNSPECIFIED){
            int available=View.MeasureSpec.getSize(widthMeasureSpec)-getCompoundPaddingLeft()-getCompoundPaddingRight()-1;
            if(available>0){
                TextPaint probe=new TextPaint(getPaint());
                probe.setTextSize(preferredPx);
                float required=probe.measureText(getText().toString());
                if(required>available)fit=preferredPx*available/required;
            }
        }
        // Recompute from preferred size so text grows again after rotation or resize.
        if(Math.abs(getTextSize()-fit)>0.05f)setTextSize(TypedValue.COMPLEX_UNIT_PX,fit);
        super.onMeasure(widthMeasureSpec,heightMeasureSpec);
    }
}

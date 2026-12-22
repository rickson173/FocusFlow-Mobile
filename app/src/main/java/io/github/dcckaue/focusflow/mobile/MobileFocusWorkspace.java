package io.github.dcckaue.focusflow.mobile;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Header at the top, a centered dial, then controls. The outer scroll view handles short screens. */
final class MobileFocusWorkspace extends ViewGroup {
    private final View header,dial,lower;
    private final int gap,maxDial;
    MobileFocusWorkspace(Context context,View header,View dial,View lower){
        super(context);this.header=header;this.dial=dial;this.lower=lower;
        float density=getResources().getDisplayMetrics().density;
        int heightDp=getResources().getConfiguration().screenHeightDp;
        gap=Math.round(12*density);
        maxDial=Math.round(Math.min(340,Math.max(190,heightDp/2))*density);
        addView(header);addView(dial);addView(lower);
    }
    @Override protected LayoutParams generateDefaultLayoutParams(){return new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        int exactWidth=MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),naturalHeight=MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED);
        header.measure(exactWidth,naturalHeight);lower.measure(exactWidth,naturalHeight);
        int diameter=MobileFocusLayout.dialSize(width,maxDial);
        int square=MeasureSpec.makeMeasureSpec(diameter,MeasureSpec.EXACTLY);dial.measure(square,square);
        int needed=MobileFocusLayout.minimumHeight(header.getMeasuredHeight(),diameter,lower.getMeasuredHeight(),gap);
        setMeasuredDimension(resolveSize(width,widthSpec),resolveSize(needed,heightSpec));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int width=r-l,height=b-t,dialSize=dial.getMeasuredWidth(),headerHeight=header.getMeasuredHeight(),lowerHeight=lower.getMeasuredHeight();
        header.layout(0,0,width,headerHeight);
        int dialLeft=(width-dialSize)/2,dialTop=MobileFocusLayout.dialTop(height,headerHeight,dialSize,lowerHeight,gap);
        dial.layout(dialLeft,dialTop,dialLeft+dialSize,dialTop+dialSize);
        int lowerTop=dialTop+dialSize+gap;lower.layout(0,lowerTop,width,lowerTop+lowerHeight);
    }
}

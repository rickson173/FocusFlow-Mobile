package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Native reusable components. No state, persistence or business logic. */
final class MobileUi {
    private final Context context;
    private final MobilePalette palette;
    MobileUi(Context context,MobilePalette palette){this.context=context;this.palette=palette;}
    private int dp(int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout view=new LinearLayout(context);view.setOrientation(LinearLayout.VERTICAL);return view;}
    private GradientDrawable fill(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private RippleDrawable ripple(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(0x337F7F7F),fill(color,radius),fill(Color.WHITE,radius));}
    TextView label(String value,int size,int color,boolean emphasis){
        TextView view=new TextView(context);view.setText(value);view.setTextSize(size);view.setTextColor(color);
        view.setTypeface(Typeface.create(emphasis?"sans-serif-medium":"sans-serif",emphasis?Typeface.BOLD:Typeface.NORMAL));
        view.setLineSpacing(dp(2),1f);return view;
    }
    LinearLayout surface(){
        LinearLayout view=column();int inset=dp(MobileDesign.GAP_LG);view.setPadding(inset,inset,inset,inset);
        view.setBackground(fill(MobileDesign.surface(palette),MobileDesign.SURFACE_RADIUS));return view;
    }
    TextView button(String value,boolean primary,Runnable click){
        TextView view=label(value,MobileDesign.BODY,primary?palette.onAccent:palette.text,true);view.setGravity(Gravity.CENTER);
        view.setMinimumHeight(dp(MobileDesign.TOUCH_MIN));view.setPadding(dp(12),dp(10),dp(12),dp(10));
        view.setBackground(ripple(primary?palette.accent:MobileDesign.secondary(palette),MobileDesign.CONTROL_RADIUS));
        view.setFocusable(true);view.setOnClickListener(v->click.run());return view;
    }
    LinearLayout segments(String[] labels,int selected,boolean english,java.util.function.IntConsumer select){
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4),dp(4),dp(4),dp(4));row.setBackground(fill(MobileDesign.surface(palette),MobileDesign.CONTROL_RADIUS+4));
        for(int i=0;i<labels.length;i++){
            final int index=i;boolean active=i==selected;
            TextView tab=label(labels[i],MobileDesign.BODY,active?MobileDesign.onSelection(palette):palette.muted,active);
            tab.setGravity(Gravity.CENTER);tab.setMinimumHeight(dp(MobileDesign.TOUCH_MIN));tab.setPadding(dp(6),dp(4),dp(6),dp(4));
            tab.setBackground(ripple(active?MobileDesign.selection(palette):Color.TRANSPARENT,MobileDesign.CONTROL_RADIUS));
            tab.setSelected(active);tab.setContentDescription(labels[i]+(active?(english?", selected":", selecionado"):""));tab.setFocusable(true);tab.setOnClickListener(v->select.accept(index));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.setMarginStart(dp(4));row.addView(tab,lp);
        }
        return row;
    }
    /** Compact detail row. Counts and action affordance align at the trailing edge. */
    LinearLayout detailRow(String title,String value,int drawable,int valueColor,Runnable click){
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));row.setPadding(0,dp(8),0,dp(8));row.setBackground(ripple(Color.TRANSPARENT,MobileDesign.CONTROL_RADIUS));
        if(drawable!=0){
            ImageView icon=new ImageView(context);icon.setImageResource(drawable);icon.setImageTintList(ColorStateList.valueOf(palette.muted));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(20),dp(20));ip.setMarginEnd(dp(10));row.addView(icon,ip);
        }
        row.addView(label(title,15,palette.text,true),new LinearLayout.LayoutParams(0,-2,1));
        if(!value.isEmpty()){
            TextView amount=new MobileMetricValue(context,21);amount.setText(value);amount.setTextColor(valueColor);amount.setGravity(Gravity.END);amount.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
            // Up to a fifth of the row, with width-based fitting for unusually large counts.
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,.42f);lp.setMarginStart(dp(4));row.addView(amount,lp);
        }
        TextView arrow=label("›",23,palette.muted,false);arrow.setGravity(Gravity.END);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow,new LinearLayout.LayoutParams(dp(22),-2));
        row.setContentDescription(title+(value.isEmpty()?"":": "+value));row.setFocusable(true);row.setOnClickListener(v->click.run());return row;
    }
    LinearLayout navigationItem(String title,int drawable,boolean active,boolean english,Runnable select){
        LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(MobileDesign.NAV_HEIGHT));item.setPadding(0,dp(4),0,dp(4));
        item.setBackground(ripple(Color.TRANSPARENT,MobileDesign.CONTROL_RADIUS));
        LinearLayout pill=column();pill.setGravity(Gravity.CENTER);pill.setBackground(fill(active?MobileDesign.selection(palette):Color.TRANSPARENT,MobileDesign.NAV_PILL_HEIGHT/2));
        ImageView icon=new ImageView(context);icon.setImageResource(drawable);icon.setImageTintList(ColorStateList.valueOf(active?MobileDesign.onSelection(palette):palette.muted));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pill.addView(icon,new LinearLayout.LayoutParams(dp(MobileDesign.NAV_ICON),dp(MobileDesign.NAV_ICON)));
        item.addView(pill,new LinearLayout.LayoutParams(dp(MobileDesign.NAV_PILL_WIDTH),dp(MobileDesign.NAV_PILL_HEIGHT)));
        TextView label=new MobileMetricValue(context,MobileDesign.NAV_LABEL);label.setText(title);label.setGravity(Gravity.CENTER);label.setTextColor(active?palette.accent:palette.muted);
        label.setTypeface(Typeface.create(active?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(3);item.addView(label,lp);
        item.setSelected(active);item.setContentDescription(title+(active?(english?", selected":", selecionado"):""));item.setFocusable(true);item.setOnClickListener(v->select.run());
        return item;
    }
}

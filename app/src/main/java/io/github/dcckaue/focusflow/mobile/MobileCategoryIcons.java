package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import androidx.core.graphics.PathParser;
import java.util.*;

/** Native canvas renderer for the Desktop's y-up vector artwork. */
final class MobileCategoryIcons {
    private final Map<String,MobileCategories.Art> artwork;
    private final Map<String,Path> cache=new HashMap<>();
    MobileCategoryIcons(Context context){
        Map<String,MobileCategories.Art> loaded;
        try { loaded=MobileCategories.readArt(context.getResources().openRawResource(io.github.rickson173.focusflow.mobile.R.raw.ff_category_art)); }
        catch(Exception error){android.util.Log.e("FocusFlow","Category artwork unavailable",error);loaded=Collections.emptyMap();}
        artwork=loaded;
    }
    List<MobileCategories.Art> search(String query){return MobileCategories.search(artwork,query);}
    int count(){return artwork.size();}
    Set<String> ids(){return artwork.keySet();}
    @android.annotation.SuppressLint("RestrictedApi")
    private Path path(String id){
        String key=artwork.containsKey(id)?id:"tag";
        Path current=cache.get(key);if(current!=null)return current;
        MobileCategories.Art a=artwork.get(key);
        try {if(a!=null)current=PathParser.createPathFromPathData(a.path);}catch(RuntimeException e){android.util.Log.w("FocusFlow","Invalid icon "+key,e);}
        if(current==null||current.isEmpty()){current=new Path();current.moveTo(1,1);current.lineTo(12,1);current.lineTo(20,9);current.lineTo(9,20);current.lineTo(1,12);current.close();}
        cache.put(key,current);return current;
    }
    static int categoryColor(MobileCategories.Entry e, boolean light){
        int c=Color.parseColor(e.color);
        if(!light)return c;
        return Color.rgb(Math.round(Color.red(c)*.60f),Math.round(Color.green(c)*.60f),Math.round(Color.blue(c)*.60f));
    }
    View view(Context context,String id,int color){
        final Path glyph=path(id);final RectF bounds=new RectF();glyph.computeBounds(bounds,true);
        View view=new View(context){
            private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                super.onDraw(canvas);
                float size=Math.min(getWidth(),getHeight())*.80f;
                float scale=size/Math.max(1f,Math.max(bounds.width(),bounds.height()));
                paint.setStyle(Paint.Style.FILL);paint.setColor(color);
                canvas.save();canvas.translate(getWidth()/2f,getHeight()/2f);canvas.scale(scale,-scale);canvas.translate(-bounds.centerX(),-bounds.centerY());canvas.drawPath(glyph,paint);canvas.restore();
            }
        };
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }
}

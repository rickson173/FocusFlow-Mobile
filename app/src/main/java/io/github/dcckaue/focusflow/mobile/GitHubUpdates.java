package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;

/** Android release lookup. Never performs network I/O on the UI thread. */
final class GitHubUpdates {
    static final String REPO="rickson173/FocusFlow-Mobile";
    static String version(Context context){
        try{
            String version=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;
            // The public checker is disabled for debuggable builds; still display their real installed version.
            if(ApkUpdates.isDev(context)&&version!=null&&version.endsWith("-DEV"))
                return ReleaseSupport.normalized(version.substring(0,version.length()-4))+"-DEV";
            return ReleaseSupport.normalized(version);
        }
        catch(Exception e){return "unknown";}
    }
    static ReleaseSupport.Result check(String installed) throws Exception {
        if("unknown".equals(installed))throw new IllegalStateException("Application version unavailable");
        String json=ReleaseSupport.fetch(REPO,"FocusFlow-Mobile/"+installed);
        if(json==null)return new ReleaseSupport.Result(ReleaseSupport.Status.NO_RELEASE,"","",null);
        JSONObject root=new JSONObject(json);
        Map<String,String> assets=new HashMap<>();JSONArray list=root.getJSONArray("assets");
        for(int i=0;i<list.length();i++){
            JSONObject a=list.getJSONObject(i);
            if("uploaded".equals(a.optString("state")))assets.put(a.getString("name"),a.getString("browser_download_url"));
        }
        return ReleaseSupport.evaluate(installed,root.getString("tag_name"),root.getBoolean("draft"),root.getBoolean("prerelease"),root.isNull("body")?"":root.optString("body",""),assets,REPO,true);
    }
}

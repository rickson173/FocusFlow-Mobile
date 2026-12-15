package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

final class ApkUpdates {
    private static final String CERT="41f545ab31cd75ff8b67739468594729f194630ac080625a9cb0e7a7dcaef150";
    private static final long MAX_APK=250L*1024*1024;
    interface Progress {void report(long count,long total,double speed);}
    static boolean isDev(Context c){return (c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE)!=0;}
    private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    private static boolean allowed(URI u){String h=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&u.getPort()==-1&&u.getRawUserInfo()==null&&h!=null&&(h.equalsIgnoreCase("github.com")||h.equalsIgnoreCase("release-assets.githubusercontent.com")||h.equalsIgnoreCase("objects.githubusercontent.com"));}
    private static HttpURLConnection connect(String url) throws Exception {
        URI u=URI.create(url);
        for(int i=0;i<6;i++){
            if(!allowed(u))throw new IOException("Untrusted download host");
            HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","FocusFlow-Mobile");c.setRequestProperty("Accept-Encoding","identity");
            try{int status=c.getResponseCode();if(status==200)return c;
                if(status==301||status==302||status==303||status==307||status==308){String location=c.getHeaderField("Location");if(location==null)throw new IOException("Missing redirect");u=u.resolve(location);}else throw new IOException("Download HTTP "+status);
            }catch(Exception e){c.disconnect();throw e;}c.disconnect();
        }throw new IOException("Too many redirects");
    }
    private static String checksum(ReleaseSupport.Result r,AtomicBoolean cancel) throws Exception {
        if(r.checksums==null)throw new IOException("SHA256SUMS.txt missing from official release");
        HttpURLConnection c=connect(r.checksums);String content;
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(cancel.get())throw new IOException("Cancelled");if(out.size()+n>65536)throw new IOException("Checksum file too large");out.write(b,0,n);}content=new String(out.toByteArray(),StandardCharsets.UTF_8);
        }finally{c.disconnect();}
        String name=ReleaseSupport.expectedAsset(r.version,true),found=null;
        for(String line:content.split("\\r?\\n")){
            String[] parts=line.trim().split("\\s+",2);if(parts.length!=2)continue;
            if(!parts[1].replaceFirst("^\\*","").equals(name))continue;
            if(found!=null||!parts[0].matches("[0-9a-fA-F]{64}"))throw new IOException("Invalid checksum manifest");found=parts[0].toLowerCase(Locale.ROOT);
        }if(found==null)throw new IOException("APK checksum missing");return found;
    }
    private static Signature[] signers(PackageInfo info){if(Build.VERSION.SDK_INT>=28)return info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();return info.signatures;}
    private static long code(PackageInfo info){return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}
    private static boolean official(PackageInfo info) throws Exception {Signature[] s=signers(info);return s!=null&&s.length==1&&CERT.equals(hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())));}
    static File download(Context c,ReleaseSupport.Result r,AtomicBoolean cancel,Progress progress) throws Exception {
        PackageManager pm=c.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo current=pm.getPackageInfo(c.getPackageName(),flags);
        if(isDev(c)||!official(current))throw new IOException("Installed app is not signed with the official FocusFlow certificate");
        String expected=checksum(r,cancel);File dir=new File(c.getCacheDir(),"verified-updates");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create update cache");
        File file=File.createTempFile("focusflow-",".apk",dir);boolean ok=false;
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");HttpURLConnection conn=connect(r.download);
            try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(file)){
                long total=conn.getContentLengthLong(),count=0,start=System.nanoTime(),last=0;if(total>MAX_APK)throw new IOException("APK too large");byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1){if(cancel.get())throw new IOException("Cancelled");count+=n;if(count>MAX_APK)throw new IOException("APK too large");digest.update(buf,0,n);out.write(buf,0,n);long now=System.nanoTime();if(now-last>200000000L){progress.report(count,total,count/Math.max(.001,(now-start)/1e9));last=now;}}
                if(total>=0&&total!=count)throw new IOException("Incomplete APK");progress.report(count,total,count/Math.max(.001,(System.nanoTime()-start)/1e9));
            }finally{conn.disconnect();}
            if(cancel.get()||!expected.equals(hex(digest.digest())))throw new IOException("APK SHA256 mismatch or cancelled");
            PackageInfo next=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
            if(next==null||!c.getPackageName().equals(next.packageName)||!official(next)||code(next)<=code(current)||!r.version.equals(ReleaseSupport.normalized(next.versionName)))throw new IOException("APK package, version or signing certificate mismatch");
            ok=true;return file;
        }finally{if(!ok)file.delete();}
    }
    static void openInstaller(Context c,File file){Intent intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(FileProvider.getUriForFile(c,c.getPackageName()+".updates",file),"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);c.startActivity(intent);}
}

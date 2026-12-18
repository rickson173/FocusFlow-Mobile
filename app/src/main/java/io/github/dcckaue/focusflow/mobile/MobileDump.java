package io.github.dcckaue.focusflow.mobile;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;
/** Portable export of active records, including completed sessions, without pairing secrets. */
final class MobileDump {
    static String fileName(){return "FocusFlow-Dump-"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))+"-"+UUID.randomUUID().toString().substring(0,8)+".zip";}
    static List<MobileData.Entity> restorable(List<MobileData.Entity> rows){return MobileDumpCodec.restorable(rows);}
    static List<MobileData.Entity> read(Context context,Uri uri)throws IOException{
        File stage=File.createTempFile("focusflow-import-",".zip",context.getCacheDir());
        try{
            try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(stage)){
                if(in==null)throw new IOException("Arquivo indisponível");
                MobileDumpCodec.copyBounded(in,out);
            }
            return MobileDumpCodec.readFile(stage);
        }finally{stage.delete();}
    }
    static void save(Context context,Uri destination,String name,List<MobileData.Entity> rows)throws IOException{
        File stage=File.createTempFile("focusflow-export-",".zip",context.getCacheDir());
        try{
            try(OutputStream out=new FileOutputStream(stage)){MobileDumpCodec.write(out,rows);}
            List<MobileData.Entity> active=new ArrayList<>();for(var e:rows)if(!e.deleted())active.add(e);
            if(!MobileDumpCodec.sameRecords(active,MobileDumpCodec.readFile(stage)))throw new IOException("Falha ao verificar o Dump");
            publish(context,destination,name,stage);
        }finally{stage.delete();}
    }
    private static void publish(Context context,Uri destination,String name,File stage)throws IOException{
        var resolver=context.getContentResolver();Uri uri=destination;boolean managed=uri==null;
        if(managed){ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,"application/zip");v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/");v.put(MediaStore.MediaColumns.IS_PENDING,1);uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("Não foi possível criar o arquivo em Downloads.");}
        boolean complete=false;
        try{
            try(OutputStream out=resolver.openOutputStream(uri,"wt");InputStream in=new FileInputStream(stage)){
                if(out==null)throw new IOException("Não foi possível abrir o arquivo.");
                MobileDumpCodec.copyBounded(in,out);
            }
            // The destination must match the validated staging bytes before reporting success.
            try(InputStream in=resolver.openInputStream(uri);InputStream expected=new FileInputStream(stage)){
                if(in==null||!sameBytes(expected,in))throw new IOException("Arquivo salvo não corresponde ao Dump validado.");
            }
            if(managed){ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.IS_PENDING,0);if(resolver.update(uri,v,null,null)!=1)throw new IOException("Não foi possível publicar o Dump.");}complete=true;
        }finally{if(!complete&&managed){try{resolver.delete(uri,null,null);}catch(RuntimeException ignored){}}}
    }
    private static boolean sameBytes(InputStream a,InputStream b)throws IOException{
        try(BufferedInputStream left=new BufferedInputStream(a);BufferedInputStream right=new BufferedInputStream(b)){
            for(int x;(x=left.read())!=-1;)if(x!=right.read())return false;return right.read()==-1;
        }
    }
}

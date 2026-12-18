package io.github.dcckaue.focusflow.mobile;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

final class MobileCategorySync {
    static void run(Context app,UUID owner)throws Exception{
        PairingVault.State state=PairingVault.read(app);
        if(state==null||!state.paired||!state.owner.equals(owner))throw new IOException("Pareamento indisponível");
        Path file=app.getFilesDir().toPath().resolve("categories-local.properties");
        Path previous=app.getFilesDir().toPath().resolve("categories-base-"+state.desktop+".properties");
        Map<String,CategoryExchange.Entry> local=CategoryExchange.read(file);
        byte[] base=CategoryExchange.encode(CategoryExchange.read(previous)),payload=CategoryExchange.encode(local);
        Set<InetSocketAddress> endpoints=new LinkedHashSet<>();InetAddress host=MobilePairing.ipv4(state.host);
        endpoints.add(new InetSocketAddress(host,MobileSyncJob.DATA_PORT));endpoints.add(new InetSocketAddress(host,state.port));
        byte[] response=null;Exception failure=null;
        for(InetSocketAddress endpoint:endpoints){
            try(MobileSyncWire.Channel channel=new MobileSyncWire.Channel(endpoint,owner,state.desktop,state.pin,state.token)){response=channel.categories(base,payload);break;}
            catch(MobilePairing.Refused ex){throw new IOException(ex.status==2?"Atualize o PC para a BUILD 170.":"PC recusou a troca de categorias. Revise divergências de nome/ícone/cor no PC e celular, e verifique a rede local.",ex);}
            catch(Exception ex){failure=ex;}
        }
        if(response==null)throw new IOException("PC indisponível para categorias",failure);
        if(response.length<2)throw new IOException("Resposta inválida para categorias");
        if(response[0]==1)throw new IOException(new String(response,1,response.length-1,java.nio.charset.StandardCharsets.UTF_8)+". Nenhum catálogo foi alterado.");
        if(response[0]!=0)throw new IOException("Resposta inválida para categorias");
        response=Arrays.copyOfRange(response,1,response.length);
        Map<String,CategoryExchange.Entry> merged=CategoryExchange.decode(response);
        // A rename/delete after the request must not be overwritten.
        if(!local.equals(CategoryExchange.read(file)))throw new IOException("Catálogo local alterado durante a troca; tente novamente.");
        if(!local.equals(merged))CategoryExchange.writeCatalog(file,response);
        CategoryExchange.atomic(previous,response);
    }
}

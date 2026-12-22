package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import java.net.*;
import java.util.*;

/** Independent send and receive paths; only a real authenticated PULL confirms data access. */
final class MobileSyncJob {
    static final int DATA_PORT=43988;
    // PAIR_BUSY serializes jobs from Activity and service. Detach immediately; close TLS off the UI thread.
    private static MobileSyncWire.Channel live;
    private static PairingVault.State liveState;
    private static InetSocketAddress liveAddress;
    private static volatile long lastApplyNanos;
    private static long generation;
    private static final java.util.concurrent.ExecutorService CLOSER=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"FocusFlow-tls-close");t.setDaemon(true);return t;});
    private static void closeLater(MobileSyncWire.Channel channel){if(channel!=null)CLOSER.execute(()->{try{channel.close();}catch(RuntimeException ignored){}});}
    static synchronized void disconnect(){generation++;closeLive();}
    private static void closeLive(){MobileSyncWire.Channel old=live;live=null;liveState=null;liveAddress=null;lastApplyNanos=0;closeLater(old);}
    private static synchronized long generation(){return generation;}
    private static synchronized MobileSyncWire.Channel cached(PairingVault.State state){
        if(live!=null&&(!liveState.owner.equals(state.owner)||!liveState.desktop.equals(state.desktop)||!Arrays.equals(liveState.pin,state.pin)||!Arrays.equals(liveState.token,state.token)))closeLive();
        return live;
    }
    private static synchronized InetSocketAddress address(){return liveAddress;}
    private static synchronized void keep(MobileSyncWire.Channel channel,PairingVault.State state,InetSocketAddress endpoint,long expected)throws java.io.IOException{if(generation!=expected){closeLater(channel);throw new java.io.IOException("Sincronização interrompida");}closeLive();live=channel;liveState=state;liveAddress=endpoint;}
    private static synchronized void invalidate(MobileSyncWire.Channel channel){if(live==channel)closeLive();else closeLater(channel);}

    private static void requireGeneration(long expected)throws java.io.IOException{if(generation()!=expected)throw new java.io.IOException("Sincronização interrompida");}

    static final class Result {
        final int sent,received,applied,verification;final long offset;final boolean drained;final String issue;
        Result(int s,int r,int a,long o,boolean d,String i){this(s,r,a,o,d,i,0);}
        Result(int s,int r,int a,long o,boolean d,String i,int v){sent=s;received=r;applied=a;offset=o;drained=d;issue=i;verification=v;}
    }
    static String describe(Exception e){
        if(e instanceof MobilePairing.Refused){int s=((MobilePairing.Refused)e).status;switch(s){case 1:return "acesso recusado (credencial revogada ou incorreta)";case 2:return "evento ou protocolo inválido";case 3:return "PC não liberou a troca ou falhou ao ler/gravar o banco";case 4:return "evento excede o limite de transporte";default:return "resposta recusada ("+s+")";}}
        if(e instanceof javax.net.ssl.SSLException)return "identidade TLS ou certificado inválido";
        if(e instanceof java.net.SocketTimeoutException)return "tempo de conexão esgotado";
        if(e instanceof java.net.ConnectException)return "porta de dados indisponível";
        if(e instanceof IllegalStateException&&e.getMessage()!=null)return e.getMessage();
        return e.getClass().getSimpleName();
    }
    static Result full(Context context,UUID owner)throws Exception{return full(context,owner,null);}
    static Result full(Context context,UUID owner,String confirmedMarker)throws Exception{return full(context,owner,confirmedMarker,MobileMerge.NORMAL);}
    static Result full(Context context,UUID owner,String confirmedMarker,int mode)throws Exception{
        disconnect();final long expectedGeneration=generation();
        PairingVault.State state=PairingVault.read(context);if(state==null||!state.paired||!state.owner.equals(owner)){disconnect();throw new IllegalStateException("Pareamento indisponível");}
        try(MobileDatabase db=new MobileDatabase(context)){
            db.checkSnapshot(owner.toString(),state.desktop.toString(),confirmedMarker,mode);
            Set<InetSocketAddress> endpoints=new LinkedHashSet<>();InetAddress host=MobilePairing.ipv4(state.host);endpoints.add(new InetSocketAddress(host,DATA_PORT));endpoints.add(new InetSocketAddress(host,state.port));
            Exception failure=null;for(int pass=0;pass<2;pass++){
                if(pass==1){Set<InetSocketAddress> found=new LinkedHashSet<>(MobilePairing.discover(state.desktop));found.removeAll(endpoints);endpoints=found;}
                for(InetSocketAddress endpoint:endpoints){MobileSnapshot file;try(MobileSyncWire.Channel channel=new MobileSyncWire.Channel(endpoint,owner,state.desktop,state.pin,state.token)){file=channel.snapshot();}catch(Exception e){failure=e;continue;}
                    if(generation()!=expectedGeneration)throw new java.io.IOException("Transferência cancelada; dados preservados");
                    int count=db.incorporateSnapshot(owner.toString(),state.desktop.toString(),file,confirmedMarker,mode);
                    return new Result(0,file.rows.size(),count,MobileTime.offset(context),true,"");
                }
            }throw new IllegalStateException("Cópia completa indisponível: "+(failure==null?"PC não encontrado":describe(failure))+". Confira a rede e encerre sessões/pendências no PC.");
        }
    }
    static Result run(Context context,UUID owner)throws Exception{
        final long expectedGeneration=generation();
        PairingVault.State state=PairingVault.read(context);if(state==null||!state.paired||!state.owner.equals(owner)){disconnect();throw new IllegalStateException("Pareamento indisponível");}
        try(MobileDatabase db=new MobileDatabase(context)){
            if(db.needsPairChoice(state.desktop.toString()))return new Result(0,0,0,0,false,"Escolha como sincronizar os dados.");
            if(!db.identity(owner.toString()).equals(owner.toString()))throw new IllegalStateException("Identidade local divergente");
            InetAddress host=MobilePairing.ipv4(state.host);Set<InetSocketAddress> candidates=new LinkedHashSet<>();
            candidates.add(new InetSocketAddress(host,DATA_PORT));candidates.add(new InetSocketAddress(host,state.port));
            InetSocketAddress endpoint=null;MobileSyncWire.Page first=null;long cursor=db.pullCursor(),offset=MobileTime.offset(context);Exception failure=null;MobileSyncWire.Channel connection=null;
            // A PING on the pairing-only port is not proof that transfer is enabled.
            connection=cached(state);if(connection!=null){try{endpoint=address();boolean wait=db.outgoing(owner.toString(),db.pushCursor()).isEmpty();try{first=connection.pull(cursor,wait);}catch(MobilePairing.Refused ex){if(!wait||ex.status!=2)throw ex;first=connection.pull(cursor);}}catch(Exception e){invalidate(connection);connection=null;endpoint=null;failure=e;}}

            for(int pass=0;pass<2&&endpoint==null;pass++){
                if(pass==1){try{var discovered=new ArrayList<>(MobilePairing.discover(state.desktop));discovered.removeAll(candidates);candidates=new LinkedHashSet<>(discovered);}catch(Exception e){if(failure==null)failure=e;candidates.clear();}}
                for(InetSocketAddress candidate:candidates){if(generation()!=expectedGeneration)throw new java.io.IOException("Sincronização interrompida");try{connection=new MobileSyncWire.Channel(candidate,owner,state.desktop,state.pin,state.token);first=connection.pull(cursor);keep(connection,state,candidate,expectedGeneration);endpoint=candidate;break;}catch(Exception e){if(connection!=null){invalidate(connection);connection=null;}if(failure==null||e instanceof MobilePairing.Refused)failure=e;}}
            }
            if(generation()!=expectedGeneration){invalidate(connection);throw new java.io.IOException("Sincronização interrompida");}
            if(endpoint==null)throw new IllegalStateException("Troca de dados indisponível: "+(failure==null?"PC não encontrado":describe(failure))+". No PC, ative Rede local e confira o endereço em Sincronização.");
            MobileSyncWire.Channel channel=connection;try{
            requireGeneration(expectedGeneration);db.bindSync(state.desktop.toString());
            List<String> issues=new ArrayList<>();
            try{if(MobileTime.needsSample(context,state.desktop)){offset=channel.ping();MobileTime.sample(context,state.desktop,offset);}}catch(Exception e){invalidate(channel);throw e;}
            requireGeneration(expectedGeneration);if(!endpoint.getAddress().getHostAddress().equals(state.host)||endpoint.getPort()!=state.port){try{PairingVault.save(context,state.confirmed(endpoint));}catch(Exception e){issues.add("Endereço: "+describe(e));}}
            int sent=0,received=0,applied=0;boolean drained=false;
            // Pull first so a refused local event cannot block importing the PC's data.
            try{for(int n=0;n<32;n++){requireGeneration(expectedGeneration);MobileSyncWire.Page page=n==0?first:channel.pull(cursor);if(page.events.isEmpty()){drained=true;break;}requireGeneration(expectedGeneration);db.receive(owner.toString(),cursor,page);received+=page.events.size();cursor=page.cursor;if(db.pendingReset()!=null)return new Result(0,received,0,offset,true,"Nova cópia do PC disponível.");}}catch(Exception e){invalidate(channel);issues.add("Recepção: "+describe(e));}
            if(drained&&(received>0||lastApplyNanos==0||System.nanoTime()-lastApplyNanos>=4_000_000_000L||!db.outgoing(owner.toString(),db.pushCursor()).isEmpty())){try{lastApplyNanos=System.nanoTime();for(int pass=0;pass<16;pass++){requireGeneration(expectedGeneration);int count=db.applyReady();applied+=count;if(count==0&&!db.moreApplyPages())break;}}catch(Exception e){issues.add("Aplicação: "+describe(e));}}
            if(!drained)return new Result(sent,received,applied,offset,false,String.join(" · ",issues));
            if(db.pendingReset()!=null)return new Result(sent,received,applied,offset,drained,"Nova cópia do PC disponível.");
            try{for(int n=0;n<32;n++){requireGeneration(expectedGeneration);long push=db.pushCursor();List<MobileSyncWire.Event> events=db.outgoing(owner.toString(),push);if(events.isEmpty())break;channel.push(events);db.acknowledge(push,events.get(events.size()-1).seq);sent+=events.size();}}catch(Exception e){invalidate(channel);issues.add("Envio: "+describe(e));}
            int verification=0;
            if(issues.isEmpty()&&drained){try{var sample=db.verifyState(owner.toString());verification=channel.verify(sample.cursor,sample.clear,sample.digest);}catch(MobilePairing.Refused e){if(e.status!=2){invalidate(channel);issues.add("Verificação: "+describe(e));}}catch(Exception e){invalidate(channel);issues.add("Verificação: "+describe(e));}}
            return new Result(sent,received,applied,offset,drained,String.join(" · ",issues),verification);
            }catch(Exception ex){invalidate(channel);throw ex;}
        }
    }
}

package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.*;
import java.security.*;
import java.security.cert.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** Desktop 082 binary TLS v1, no Java object serialization. */
final class MobileSyncWire {
    static final int MAX=8*1024*1024, LIMIT=500;
    static final class Event {
        final String id,device,at,type,entity,action,parent,before,after,origin,batch;
        final long seq,base,version;
        Event(String id,String device,long seq,String at,String type,String entity,String action,long base,long version,String parent,String before,String after,String origin,String batch){
            UUID.fromString(id);UUID.fromString(device);Instant.parse(at);if(parent!=null)UUID.fromString(parent);if(batch!=null)UUID.fromString(batch);
            if(seq<1||base<0||base==Long.MAX_VALUE||version!=base+1||(base==0)!=(parent==null)||type==null||entity==null||action==null||origin==null)throw new IllegalArgumentException("Evento inválido");
            this.id=id;this.device=device;this.seq=seq;this.at=at;this.type=type;this.entity=entity;this.action=action;this.base=base;this.version=version;this.parent=parent;this.before=before;this.after=after;this.origin=origin;this.batch=batch;
        }
        boolean same(Event e){return id.equals(e.id)&&device.equals(e.device)&&seq==e.seq&&at.equals(e.at)&&type.equals(e.type)&&entity.equals(e.entity)&&action.equals(e.action)&&base==e.base&&version==e.version&&Objects.equals(parent,e.parent)&&Objects.equals(before,e.before)&&Objects.equals(after,e.after)&&origin.equals(e.origin)&&Objects.equals(batch,e.batch);}
        boolean ordinary(){return (MobileData.TASK.equals(type)||MobileData.GOAL.equals(type))&&((batch==null&&origin.equals("LOCAL"))||origin.equals("BASELINE"));}
        boolean baselineHistory(){return MobileData.SESSION.equals(type)&&"BASELINE".equals(origin)&&"CREATE".equals(action)&&base==0&&parent==null&&before==null&&after!=null;}
        boolean standaloneHistory(){return MobileData.SESSION.equals(type)&&"LOCAL".equals(origin)&&batch==null&&"CREATE".equals(action)&&base==0&&parent==null&&before==null&&after!=null;}
        String state(long headVersion,String headId,String payload,boolean parentKnown){
            if(!ordinary()&&!baselineHistory()&&!standaloneHistory())return "PROTECTED";
            if(base==headVersion&&Objects.equals(parent,headId)&&Objects.equals(before,payload)){
                try{UUID.fromString(entity);if(before!=null)MobileData.validate(type,MobileData.decode(before));MobileData.validate(type,after==null?null:MobileData.decode(after));if(Objects.equals(before,after))return "INVALID";return "READY";}catch(RuntimeException e){return "INVALID";}
            }
            return base>0&&!parentKnown?"WAITING":"CONFLICT";
        }
    }
    static final class Page {final long cursor;final List<Event> events;Page(long c,List<Event> e){cursor=c;events=e;}}
    interface Writer{void write(DataOutputStream o)throws IOException;}
    interface Reader<T>{T read(DataInputStream i)throws IOException;}
    static void uuid(DataOutputStream o,String id)throws IOException{UUID u=UUID.fromString(id);o.writeLong(u.getMostSignificantBits());o.writeLong(u.getLeastSignificantBits());}
    static String uuid(DataInputStream i)throws IOException{return new UUID(i.readLong(),i.readLong()).toString();}
    static void optional(DataOutputStream o,String s)throws IOException{o.writeBoolean(s!=null);if(s!=null)uuid(o,s);}
    static String optional(DataInputStream i)throws IOException{return i.readBoolean()?uuid(i):null;}
    static void text(DataOutputStream o,String s)throws IOException{if(s==null){o.writeInt(-1);return;}byte[] b=s.getBytes(StandardCharsets.UTF_8);if(b.length>MAX)throw new IOException("Texto muito grande");o.writeInt(b.length);o.write(b);}
    static String text(DataInputStream i)throws IOException{int n=i.readInt();if(n==-1)return null;if(n<0||n>MAX||n>i.available())throw new IOException("Texto inválido");byte[] b=new byte[n];i.readFully(b);return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();}
    static void writeEvent(DataOutputStream o,Event e)throws IOException{uuid(o,e.id);uuid(o,e.device);o.writeLong(e.seq);Instant t=Instant.parse(e.at);o.writeLong(t.getEpochSecond());o.writeInt(t.getNano());text(o,e.type);text(o,e.entity);text(o,e.action);o.writeLong(e.base);o.writeLong(e.version);optional(o,e.parent);text(o,e.before);text(o,e.after);text(o,e.origin);optional(o,e.batch);}
    static Event readEvent(DataInputStream i)throws IOException{String id=uuid(i),dev=uuid(i);long seq=i.readLong(),sec=i.readLong();int nano=i.readInt();if(nano<0||nano>=1000000000)throw new IOException("Data inválida");try{return new Event(id,dev,seq,Instant.ofEpochSecond(sec,nano).toString(),text(i),text(i),text(i),i.readLong(),i.readLong(),optional(i),text(i),text(i),text(i),optional(i));}catch(RuntimeException e){throw new IOException("Evento inválido",e);}}
    private static SSLContext cachedTls; private static byte[] cachedPin;
    private static synchronized SSLContext tlsFor(byte[] pin)throws Exception{
        if(cachedTls!=null&&MessageDigest.isEqual(cachedPin,pin))return cachedTls;
        final byte[] expected=pin.clone();SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{new X509TrustManager(){public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("Servidor esperado");}public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{if(c==null||c.length==0)throw new CertificateException("Certificado ausente");c[0].checkValidity();try{if(!MessageDigest.isEqual(expected,MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded())))throw new CertificateException("Certificado diferente do QR");}catch(NoSuchAlgorithmException e){throw new CertificateException(e);}}}},null);cachedPin=expected;cachedTls=tls;return tls;
    }
    static final class Channel implements AutoCloseable {
        private final SSLSocket socket;private final UUID local,desktop;private final byte[] token;
        Channel(InetSocketAddress address,UUID local,UUID desktop,byte[] pin,byte[] token)throws Exception{
            if(local.equals(desktop)||pin.length!=32||token.length!=32)throw new IllegalArgumentException("Credenciais inválidas");
            this.local=local;this.desktop=desktop;this.token=token.clone();socket=(SSLSocket)tlsFor(pin).getSocketFactory().createSocket();
            try{socket.setTcpNoDelay(true);socket.setSoTimeout(5000);socket.connect(address,4000);socket.setEnabledProtocols(Arrays.asList(socket.getSupportedProtocols()).contains("TLSv1.3")?new String[]{"TLSv1.3","TLSv1.2"}:new String[]{"TLSv1.2"});socket.startHandshake();}catch(Exception e){close();throw e;}
        }
        <T>T request(int op,Writer body,Reader<T> reader)throws Exception{
            ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(b);o.writeInt(0x46465359);o.writeByte(1);o.writeByte(op);uuid(o,local.toString());o.write(token);body.write(o);o.flush();byte[] data=b.toByteArray();
            try{if(data.length>MAX)throw new IOException("Lote grande demais");DataOutputStream out=new DataOutputStream(socket.getOutputStream());out.writeInt(data.length);out.write(data);out.flush();DataInputStream raw=new DataInputStream(socket.getInputStream());int n=raw.readInt();if(n<22||n>MAX)throw new IOException("Resposta inválida");byte[] response=new byte[n];raw.readFully(response);DataInputStream i=new DataInputStream(new ByteArrayInputStream(response));if(i.readInt()!=0x46465359||i.readUnsignedByte()!=1)throw new IOException("Protocolo incompatível");int status=i.readUnsignedByte();if(!desktop.toString().equals(uuid(i)))throw new IOException("PC incorreto");if(status!=0)throw new MobilePairing.Refused(status);T value=reader.read(i);if(i.available()!=0)throw new IOException("Dados extras");return value;}finally{Arrays.fill(data,(byte)0);}
        }
        long ping()throws Exception{long start=System.currentTimeMillis();long tick=System.nanoTime();long[] server=request(1,o->{},i->new long[]{i.readLong(),i.readLong()});long end=System.currentTimeMillis(),elapsed=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-tick);if(Math.abs((end-start)-elapsed)>1000||server[1]<server[0])throw new IOException("Relógio mudou durante a medição");return ((server[0]-start)+(server[1]-end))/2;}
        int verify(long cursor,boolean clear,byte[] digest)throws Exception{if(cursor<0||digest.length!=32)throw new IllegalArgumentException("Verificação inválida");return request(12,o->{o.writeLong(cursor);o.writeBoolean(clear);o.write(digest);},i->{int state=i.readUnsignedByte();if(state>2)throw new IOException("Verificação inválida");return state;});}
        byte[] categories(byte[] base,byte[] local)throws Exception{
            if(base.length>CategoryExchange.LIMIT||local.length>CategoryExchange.LIMIT)throw new IOException("Category limit");
            return request(13,o->{o.writeInt(base.length);o.write(base);o.writeInt(local.length);o.write(local);},i->{int n=i.readInt();if(n<1||n>CategoryExchange.LIMIT+1||n!=i.available())throw new IOException("Invalid category result");byte[] data=new byte[n];i.readFully(data);return data;});
        }
        MobileSnapshot snapshot()throws Exception{return request(10,o->{},i->{int n=i.readInt();if(n<=32||n>MobileSnapshot.MAX_PACKED+32||n!=i.available())throw new IOException("Arquivo inválido");byte[] file=new byte[n];i.readFully(file);return MobileSnapshot.decode(file,desktop);});}
        Page pull(long cursor)throws Exception{return pull(cursor,false);}
        Page pull(long cursor,boolean wait)throws Exception{return request(wait?11:2,o->{o.writeLong(cursor);o.writeInt(LIMIT);},i->{long next=i.readLong();int n=i.readInt();if(n<0||n>LIMIT||next<cursor||(n==0?next!=cursor:next<=cursor))throw new IOException("Página inválida");List<Event> list=new ArrayList<>();for(int j=0;j<n;j++)list.add(readEvent(i));return new Page(next,list);});}
        int push(List<Event> events)throws Exception{if(events.isEmpty()||events.size()>LIMIT)throw new IllegalArgumentException("Lote inválido");return request(3,o->{o.writeInt(events.size());for(Event e:events){if(!local.toString().equals(e.device))throw new IOException("Origem inválida");writeEvent(o,e);}},i->{int count=i.readInt(),inserted=i.readInt();if(count!=events.size()||inserted<0||inserted>count)throw new IOException("Confirmação inválida");return inserted;});}
        public void close(){Arrays.fill(token,(byte)0);try{socket.close();}catch(IOException ignored){}}
    }
    static <T>T request(InetSocketAddress address,UUID local,UUID desktop,byte[] pin,byte[] token,int op,Writer body,Reader<T> reader)throws Exception{try(Channel channel=new Channel(address,local,desktop,pin,token)){return channel.request(op,body,reader);}}
    static Page pull(InetSocketAddress a,UUID local,UUID pc,byte[] pin,byte[] token,long cursor)throws Exception{return request(a,local,pc,pin,token,2,o->{o.writeLong(cursor);o.writeInt(LIMIT);},i->{long next=i.readLong();int n=i.readInt();if(n<0||n>LIMIT||next<cursor||(n==0?next!=cursor:next<=cursor))throw new IOException("Página inválida");List<Event> list=new ArrayList<>();for(int j=0;j<n;j++)list.add(readEvent(i));return new Page(next,list);});}
    static int push(InetSocketAddress a,UUID local,UUID pc,byte[] pin,byte[] token,List<Event> events)throws Exception{if(events.isEmpty()||events.size()>LIMIT)throw new IllegalArgumentException("Lote inválido");return request(a,local,pc,pin,token,3,o->{o.writeInt(events.size());for(Event e:events){if(!local.toString().equals(e.device))throw new IOException("Origem inválida");writeEvent(o,e);}},i->{int count=i.readInt(),inserted=i.readInt();if(count!=events.size()||inserted<0||inserted>count)throw new IOException("Confirmação inválida");return inserted;});}
}

package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;

/** Mobile implementation of Desktop 082's binary TLS v1 pairing and ping. */
public final class MobilePairing {
    private MobilePairing(){}
    private static final int MAGIC=0x46465359, VERSION=1, PING=1, PAIR=4;
    public static final class Ticket {
        final UUID desktop; final String host; final int port; final byte[] pin,invite; final long expiry;
        Ticket(UUID desktop,String host,int port,byte[] pin,byte[] invite,long expiry){
            this.desktop=Objects.requireNonNull(desktop); this.host=host; this.port=port; this.pin=pin.clone();this.invite=invite.clone();this.expiry=expiry;
            if(port<1||port>65535||expiry<=0||pin.length!=32||invite.length!=32)throw new IllegalArgumentException("Convite inválido");
            ipv4(host);
        }
        public static Ticket parse(String raw){
            if(raw==null||raw.length()>512)throw new IllegalArgumentException("QR inválido");
            URI uri=URI.create(raw);if(!"focusflow".equals(uri.getScheme())||!"pair".equals(uri.getRawAuthority())||uri.getRawFragment()!=null||!"".equals(uri.getRawPath())||uri.getRawQuery()==null)throw new IllegalArgumentException("QR inválido");
            Map<String,String> m=new HashMap<>();for(String part:uri.getRawQuery().split("&",-1)){String[] kv=part.split("=",-1);if(kv.length!=2||m.put(kv[0],kv[1])!=null)throw new IllegalArgumentException("QR inválido");}
            if(!m.keySet().equals(new HashSet<>(Arrays.asList("v","device","host","port","pin","code","expires")))||!"1".equals(m.get("v")))throw new IllegalArgumentException("QR incompatível");
            UUID id=UUID.fromString(m.get("device"));if(!id.toString().equals(m.get("device")))throw new IllegalArgumentException("UUID inválido");
            return new Ticket(id,m.get("host"),Integer.parseInt(m.get("port")),secret(m.get("pin")),secret(m.get("code")),Long.parseLong(m.get("expires")));
        }
        InetSocketAddress address(){return new InetSocketAddress(ipv4(host),port);}
    }
    static InetAddress ipv4(String host){
        if(host==null||host.length()>15)throw new IllegalArgumentException("IPv4 inválido");String[] parts=host.split("\\.",-1);if(parts.length!=4)throw new IllegalArgumentException("IPv4 inválido");byte[] bytes=new byte[4];for(int i=0;i<4;i++){if(!parts[i].matches("0|[1-9][0-9]{0,2}"))throw new IllegalArgumentException("IPv4 inválido");int n=Integer.parseInt(parts[i]);if(n>255)throw new IllegalArgumentException("IPv4 inválido");bytes[i]=(byte)n;}
        try{InetAddress a=InetAddress.getByAddress(bytes);if(!a.isSiteLocalAddress()&&!a.isLoopbackAddress())throw new IllegalArgumentException("Use um endereço de rede privada");return a;}catch(UnknownHostException impossible){throw new AssertionError(impossible);}
    }
    static byte[] secret(String s){if(s==null||!s.matches("[A-Za-z0-9_-]{43}"))throw new IllegalArgumentException("Chave inválida");byte[] b=Base64.getUrlDecoder().decode(s);if(b.length!=32||!Base64.getUrlEncoder().withoutPadding().encodeToString(b).equals(s))throw new IllegalArgumentException("Chave inválida");return b;}
    static byte[] newToken(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return b;}
    public static final class Refused extends IOException {final int status;Refused(int status){super("Operação recusada pelo PC ("+status+")");this.status=status;}}
    static Ticket nearbyTicket(InetAddress address,UUID desktop,UUID local,String code)throws Exception{
        if(!(address instanceof Inet4Address)||!address.isSiteLocalAddress())throw new IOException("Endereço inválido");
        SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("Servidor esperado");}
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{if(c==null||c.length==0)throw new CertificateException("Certificado ausente");}
        }},null);
        // Bootstrap fetch carries only a public device ID; no bearer token, code or user data.
        try(SSLSocket socket=(SSLSocket)tls.getSocketFactory().createSocket()){
            socket.connect(new InetSocketAddress(address,43988),3500);socket.setSoTimeout(4500);socket.startHandshake();
            DataOutputStream out=new DataOutputStream(socket.getOutputStream());out.writeInt(54);out.writeInt(MAGIC);out.writeByte(VERSION);out.writeByte(5);out.writeLong(local.getMostSignificantBits());out.writeLong(local.getLeastSignificantBits());out.write(new byte[32]);out.flush();
            DataInputStream in=new DataInputStream(socket.getInputStream());int length=in.readInt();if(length<22||length>1050)throw new IOException("Convite inválido");byte[] raw=new byte[length];in.readFully(raw);DataInputStream r=new DataInputStream(new ByteArrayInputStream(raw));if(r.readInt()!=MAGIC||r.readUnsignedByte()!=VERSION)throw new IOException("Protocolo incompatível");int status=r.readUnsignedByte();UUID id=new UUID(r.readLong(),r.readLong());if(status!=0||!desktop.equals(id))throw new IOException("Abra Conectar dispositivo no PC");int n=r.readInt();if(n<29||n>1024||n!=r.available())throw new IOException("Convite inválido");byte[] sealed=new byte[n];r.readFully(sealed);Ticket t=Ticket.parse(NearbyInvite.open(sealed,code));
            if(!desktop.equals(t.desktop)||!address.equals(ipv4(t.host))||t.port!=43988)throw new IOException("Identidade do convite diferente");return t;
        }
    }
    static void pair(Ticket t,UUID local,byte[] token)throws IOException,GeneralSecurityException{
        request(t.address(),local,t.desktop,t.pin,t.invite,PAIR,token);
    }
    static long ping(InetSocketAddress address,UUID local,UUID desktop,byte[] pin,byte[] token)throws IOException,GeneralSecurityException{
        return request(address,local,desktop,pin,token,PING,null);
    }
    private static long request(InetSocketAddress address,UUID local,UUID desktop,byte[] pin,byte[] auth,int op,byte[] proposed)throws IOException,GeneralSecurityException{
        if(local.equals(desktop)||pin.length!=32||auth.length!=32||op==PAIR&&(proposed==null||proposed.length!=32))throw new IllegalArgumentException("Credenciais inválidas");
        SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("Servidor esperado");}
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{if(c==null||c.length==0)throw new CertificateException("Certificado ausente");c[0].checkValidity();try{if(!MessageDigest.isEqual(pin,MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded())))throw new CertificateException("Certificado diferente do QR");}catch(NoSuchAlgorithmException e){throw new CertificateException(e);}}
        }},null);
        try(SSLSocket s=(SSLSocket)tls.getSocketFactory().createSocket()){
            java.util.concurrent.ScheduledExecutorService deadline=java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
            try{deadline.schedule(()->{try{s.close();}catch(IOException ignored){}},15,java.util.concurrent.TimeUnit.SECONDS);
            s.setSoTimeout(4500);s.connect(address,3500);List<String> supported=Arrays.asList(s.getSupportedProtocols());s.setEnabledProtocols(supported.contains("TLSv1.3")?new String[]{"TLSv1.3","TLSv1.2"}:new String[]{"TLSv1.2"});s.startHandshake();
            ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream frame=new DataOutputStream(b);frame.writeInt(MAGIC);frame.writeByte(VERSION);frame.writeByte(op);frame.writeLong(local.getMostSignificantBits());frame.writeLong(local.getLeastSignificantBits());frame.write(auth);if(op==PAIR)frame.write(proposed);frame.flush();byte[] payload=b.toByteArray();
            long start=System.currentTimeMillis(),mono=System.nanoTime();DataOutputStream out=new DataOutputStream(s.getOutputStream());try{out.writeInt(payload.length);out.write(payload);out.flush();}finally{Arrays.fill(payload,(byte)0);}
            DataInputStream in=new DataInputStream(s.getInputStream());int size=in.readInt();if(size<22||size>38)throw new IOException("Resposta inválida");byte[] bytes=new byte[size];in.readFully(bytes);long end=System.currentTimeMillis(),elapsed=(System.nanoTime()-mono)/1_000_000L;DataInputStream response=new DataInputStream(new ByteArrayInputStream(bytes));if(response.readInt()!=MAGIC||response.readUnsignedByte()!=VERSION)throw new IOException("Protocolo incompatível");int status=response.readUnsignedByte();UUID id=new UUID(response.readLong(),response.readLong());if(!desktop.equals(id))throw new IOException("Identidade do PC diferente");if(status!=0){if(response.available()!=0)throw new IOException("Resposta inválida");throw new Refused(status);}if(op==PAIR){if(response.available()!=0)throw new IOException("Confirmação inválida");return 0;}if(response.available()!=16)throw new IOException("Resposta de relógio inválida");long received=response.readLong(),sent=response.readLong();if(Math.abs((end-start)-elapsed)>1000||sent<received)throw new IOException("Relógio mudou durante a medição");return ((received-start)+(sent-end))/2;
            }finally{deadline.shutdownNow();}
        }
    }
    /** Same targeted UDP v1 broadcast as Desktop 080. Result is a hint, authenticated by ping. */
    static List<InetSocketAddress> discover(UUID desktop)throws IOException{
        Set<InetAddress> targets=new LinkedHashSet<>();Enumeration<NetworkInterface> nics=NetworkInterface.getNetworkInterfaces();if(nics!=null)while(nics.hasMoreElements()){NetworkInterface n=nics.nextElement();if(!n.isUp()||n.isLoopback())continue;for(InterfaceAddress a:n.getInterfaceAddresses())if(a.getBroadcast() instanceof Inet4Address)targets.add(a.getBroadcast());}
        if(targets.isEmpty())return Collections.emptyList();SecureRandom r=new SecureRandom();long a=r.nextLong(),b=r.nextLong();byte[] query=ByteBuffer.allocate(40).putInt(0x46464453).put((byte)1).put((byte)1).putLong(desktop.getMostSignificantBits()).putLong(desktop.getLeastSignificantBits()).putLong(a).putLong(b).putShort((short)0).array();Set<InetSocketAddress> result=new LinkedHashSet<>();
        try(DatagramSocket s=new DatagramSocket(new InetSocketAddress("0.0.0.0",0))){s.setBroadcast(true);s.setSoTimeout(150);for(InetAddress target:targets)try{s.send(new DatagramPacket(query,query.length,target,43987));}catch(IOException ignored){}long deadline=System.nanoTime()+1_500_000_000L;byte[] data=new byte[41];while(System.nanoTime()<deadline&&result.size()<4){DatagramPacket p=new DatagramPacket(data,data.length);try{s.receive(p);}catch(SocketTimeoutException e){continue;}if(p.getLength()!=40||p.getPort()!=43987||!(p.getAddress() instanceof Inet4Address)||!p.getAddress().isSiteLocalAddress())continue;ByteBuffer v=ByteBuffer.wrap(data,0,40);if(v.getInt()!=0x46464453||v.get()!=1||v.get()!=2||v.getLong()!=desktop.getMostSignificantBits()||v.getLong()!=desktop.getLeastSignificantBits()||v.getLong()!=a||v.getLong()!=b)continue;int port=v.getShort()&65535;if(port>0)result.add(new InetSocketAddress(p.getAddress(),port));}}
        return new ArrayList<>(result);
    }
}

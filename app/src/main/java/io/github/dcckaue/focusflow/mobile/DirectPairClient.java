package io.github.dcckaue.focusflow.mobile;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;

/** Unauthenticated discovery is only a hint. Initial TLS pin is verified by human SAS comparison. */
final class DirectPairClient {
    final UUID pc,phone;final InetAddress address;final byte[] client=DirectPairProof.random();byte[] pin;String code;
    DirectPairClient(UUID pc,UUID phone,InetAddress address){if(pc.equals(phone)||!(address instanceof Inet4Address)||!address.isSiteLocalAddress())throw new IllegalArgumentException("Endereço inválido");this.pc=pc;this.phone=phone;this.address=address;}
    /** Manual IP fallback. The certificate is only a hint until the user matches the SAS on both devices. */
    static UUID certificateDevice(javax.security.auth.x500.X500Principal subject)throws IOException{
        String cn=subject.getName(javax.security.auth.x500.X500Principal.RFC2253),prefix="CN=FocusFlow-";
        if(!cn.startsWith(prefix))throw new IOException("Certificado não é do FocusFlow");
        String value=cn.substring(prefix.length());try{UUID id=UUID.fromString(value);if(!id.toString().equalsIgnoreCase(value))throw new IllegalArgumentException();return id;}catch(IllegalArgumentException e){throw new IOException("Identidade do PC inválida",e);}
    }
    static DirectPairClient atAddress(UUID phone,InetAddress address)throws Exception{
        if(!(address instanceof Inet4Address)||!address.isSiteLocalAddress())throw new IllegalArgumentException("Use um IPv4 privado");
        final X509Certificate[] cert={null};SSLContext ctx=SSLContext.getInstance("TLS");
        ctx.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException("Servidor esperado");}
            public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{if(chain==null||chain.length==0)throw new CertificateException("Certificado ausente");chain[0].checkValidity();cert[0]=chain[0];}
        }},null);
        try(SSLSocket socket=(SSLSocket)ctx.getSocketFactory().createSocket()){
            socket.connect(new InetSocketAddress(address,43988),3000);socket.setSoTimeout(3500);socket.startHandshake();
        }
        if(cert[0]==null)throw new IOException("Identidade indisponível");
        DirectPairClient client=new DirectPairClient(certificateDevice(cert[0].getSubjectX500Principal()),phone,address);
        client.pin=MessageDigest.getInstance("SHA-256").digest(cert[0].getEncoded());return client;
    }
    void begin()throws Exception{byte[] nonce=call(6,DirectPairProof.commitment(pc,phone,client));if(nonce.length!=32)throw new IOException("Resposta inválida");code=DirectPairProof.code(pc,phone,pin,client,nonce);try{if(call(7,client).length!=0)throw new IOException("Resposta inválida");}catch(Exception e){cancel();throw e;}}
    MobilePairing.Ticket poll()throws Exception{byte[] data=call(8,client);if(data.length==0)return null;MobilePairing.Ticket t=MobilePairing.Ticket.parse(new String(data,StandardCharsets.UTF_8));if(!pc.equals(t.desktop)||!MessageDigest.isEqual(pin,t.pin)||!address.equals(MobilePairing.ipv4(t.host))||t.port!=43988)throw new IOException("Identidade do PC diferente");return t;}
    void cancel(){if(pin!=null)try{call(9,client);}catch(Exception ignored){}}
    private byte[] call(int op,byte[] secret)throws Exception{
        SSLContext ctx=SSLContext.getInstance("TLS");ctx.init(null,new TrustManager[]{new X509TrustManager(){public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException("Servidor esperado");}public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{if(chain==null||chain.length==0)throw new CertificateException("Certificado ausente");chain[0].checkValidity();try{byte[] actual=MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded());if(pin==null&&op==6)pin=actual;else if(pin==null||!MessageDigest.isEqual(pin,actual))throw new CertificateException("Identidade mudou");}catch(NoSuchAlgorithmException e){throw new CertificateException(e);}}}},null);
        try(SSLSocket s=(SSLSocket)ctx.getSocketFactory().createSocket()){s.connect(new InetSocketAddress(address,43988),2500);s.setSoTimeout(3000);s.startHandshake();DataOutputStream out=new DataOutputStream(s.getOutputStream());out.writeInt(54);out.writeInt(0x46465359);out.writeByte(1);out.writeByte(op);out.writeLong(phone.getMostSignificantBits());out.writeLong(phone.getLeastSignificantBits());out.write(secret);out.flush();DataInputStream in=new DataInputStream(s.getInputStream());int len=in.readInt();if(len<22||len>538)throw new IOException("Resposta inválida");byte[] b=new byte[len];in.readFully(b);DataInputStream r=new DataInputStream(new ByteArrayInputStream(b));if(r.readInt()!=0x46465359||r.readUnsignedByte()!=1)throw new IOException("Protocolo inválido");int status=r.readUnsignedByte();if(!pc.equals(new UUID(r.readLong(),r.readLong())))throw new IOException("Computador diferente");if(status!=0)throw new MobilePairing.Refused(status);int size=r.readInt();if(size<0||size>512||size!=r.available())throw new IOException("Resposta inválida");byte[] data=new byte[size];r.readFully(data);return data;}
    }
}

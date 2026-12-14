package io.github.dcckaue.focusflow.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** One paired desktop. Atomic encrypted preference; key never leaves Android Keystore. */
final class PairingVault {
    private static final String ALIAS="focusflow.mobile.pairing.v1", PREF="focusflow_pairing_v1", SLOT="credential";
    static final class State {
        final UUID owner,desktop;final String host;final int port;final byte[] pin,token;final byte[] invite;final long expiry;final boolean paired;
        State(UUID owner,UUID desktop,String host,int port,byte[] pin,byte[] token,byte[] invite,long expiry,boolean paired){this.owner=owner;this.desktop=desktop;this.host=host;this.port=port;this.pin=pin.clone();this.token=token.clone();this.invite=invite.clone();this.expiry=expiry;this.paired=paired;if(port<1||port>65535||pin.length!=32||token.length!=32||invite.length!=32||owner.equals(desktop))throw new IllegalArgumentException("Credencial inválida");MobilePairing.ipv4(host);}
        MobilePairing.Ticket ticket(){return new MobilePairing.Ticket(desktop,host,port,pin,invite,expiry);}
        State confirmed(java.net.InetSocketAddress address){return new State(owner,desktop,address.getAddress().getHostAddress(),address.getPort(),pin,token,new byte[32],0,true);}
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    private static SecretKey key(boolean create)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);if(!create)throw new IOException("Chave local indisponível");KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey();}
    static synchronized State read(Context c)throws Exception{String stored=prefs(c).getString(SLOT,null);if(stored==null)return null;byte[] all=Base64.getDecoder().decode(stored);if(all.length<29||all.length>1024)throw new IOException("Credencial inválida");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Arrays.copyOf(all,12)));byte[] plain=cipher.doFinal(all,12,all.length-12);try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(plain))){if(in.readInt()!=1)throw new IOException("Versão inválida");UUID owner=UUID.fromString(in.readUTF()),desktop=UUID.fromString(in.readUTF());String host=in.readUTF();int port=in.readInt();byte[] pin=new byte[32],token=new byte[32],invite=new byte[32];in.readFully(pin);in.readFully(token);in.readFully(invite);long expiry=in.readLong();boolean paired=in.readBoolean();if(in.read()!=-1)throw new IOException("Credencial inválida");return new State(owner,desktop,host,port,pin,token,invite,expiry,paired);}finally{Arrays.fill(plain,(byte)0);}}
    static synchronized void save(Context c,State s)throws Exception{ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(DataOutputStream out=new DataOutputStream(bytes)){out.writeInt(1);out.writeUTF(s.owner.toString());out.writeUTF(s.desktop.toString());out.writeUTF(s.host);out.writeInt(s.port);out.write(s.pin);out.write(s.token);out.write(s.invite);out.writeLong(s.expiry);out.writeBoolean(s.paired);}byte[] plain=bytes.toByteArray();try{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));byte[] iv=cipher.getIV(),encrypted=cipher.doFinal(plain);if(iv.length!=12)throw new IOException("IV inválido");ByteArrayOutputStream all=new ByteArrayOutputStream();all.write(iv);all.write(encrypted);if(!prefs(c).edit().putString(SLOT,Base64.getEncoder().encodeToString(all.toByteArray())).commit())throw new IOException("Não foi possível salvar a credencial");}finally{Arrays.fill(plain,(byte)0);}}
    static synchronized void clear(Context c)throws IOException{if(!prefs(c).edit().remove(SLOT).commit())throw new IOException("Não foi possível remover a credencial");}
}

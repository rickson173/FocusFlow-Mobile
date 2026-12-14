package io.github.dcckaue.focusflow.mobile;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.security.MessageDigest;
final class MobileSnapshot {
    static final int MAX_RAW=32*1024*1024, MAX_PACKED=7*1024*1024, MAX_ROWS=100000;
    final long cursor;final List<MobileSyncWire.Event> rows;
    private MobileSnapshot(long cursor,List<MobileSyncWire.Event> rows){this.cursor=cursor;this.rows=Collections.unmodifiableList(rows);}
    static MobileSnapshot decode(byte[] envelope,UUID pc)throws IOException{
        if(envelope.length<=32||envelope.length>MAX_PACKED+32)throw new IOException("Arquivo inválido");
        byte[] packed=Arrays.copyOfRange(envelope,32,envelope.length);
        try{if(!MessageDigest.isEqual(Arrays.copyOf(envelope,32),MessageDigest.getInstance("SHA-256").digest(packed)))throw new IOException("Integridade do arquivo inválida");}catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
        ByteArrayOutputStream raw=new ByteArrayOutputStream();try(GZIPInputStream zip=new GZIPInputStream(new ByteArrayInputStream(packed))){byte[] b=new byte[8192];for(int n;(n=zip.read(b))!=-1;){if(n>MAX_RAW-raw.size())throw new IOException("Arquivo descompactado grande demais");raw.write(b,0,n);}}
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw.toByteArray()))){
            if(in.readInt()!=0x4646534e||in.readInt()!=1||!pc.toString().equals(MobileSyncWire.uuid(in)))throw new IOException("Arquivo de outro computador ou versão");
            long cursor=in.readLong();int n=in.readInt();if(cursor<0||n<0||n>MAX_ROWS)throw new IOException("Manifesto inválido");
            List<MobileSyncWire.Event> rows=new ArrayList<>();Set<String> keys=new HashSet<>(),ids=new HashSet<>(),sequences=new HashSet<>(),goals=new HashSet<>();List<String> links=new ArrayList<>();
            for(int j=0;j<n;j++){MobileSyncWire.Event e=MobileSyncWire.readEvent(in);if(!ids.add(e.id)||!keys.add(e.type+":"+e.entity)||!sequences.add(e.device+":"+e.seq))throw new IOException("Registro duplicado");
                try{switch(e.type){
                    case "TASK":case "GOAL":case "SESSION":UUID.fromString(e.entity);MobileData.validate(e.type,e.after==null?null:MobileData.decode(e.after));if(e.after!=null){if(e.type.equals("GOAL"))goals.add(e.entity);if(e.type.equals("TASK")){String goal=MobileData.decode(e.after).get("goal");if(!goal.isEmpty())links.add(goal);}}break;
                    case "FOCUS":if(!e.entity.equals("active")||e.after!=null)throw new IllegalArgumentException("Sessão ativa");break;
                    case "SETTING":if(!e.entity.equals("focus")&&!e.entity.equals("rest"))throw new IllegalArgumentException("Preferência inválida");if(e.after!=null){int minutes=Integer.parseInt(MobileData.decode(e.after).get("value"));if(minutes<1||minutes>(e.entity.equals("rest")?60:180))throw new IllegalArgumentException("Duração inválida");}break;
                    case "MAINTENANCE":if(!pc.toString().equals(e.device)||!(e.action.equals("RESET_SYNC")||e.action.equals("RESTORE_SYNC"))||!e.origin.equals("MAINTENANCE")||e.base!=0||!e.entity.equals(e.batch)||!MobileData.json(Collections.singletonMap("reset",e.entity)).equals(e.after))throw new IllegalArgumentException("Limpeza inválida");break;
                    default:throw new IllegalArgumentException("Tipo inválido");
                }}catch(RuntimeException ex){throw new IOException("Registro incompatível: "+e.type,ex);}rows.add(e);
            }if(in.read()!=-1||!goals.containsAll(links))throw new IOException("Dados extras ou vínculo inválido");return new MobileSnapshot(cursor,rows);
        }
    }
}

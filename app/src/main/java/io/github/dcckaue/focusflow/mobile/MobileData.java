package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.util.*;

/** Pure local model. Payload format matches Desktop 082's EventChanges. */
final class MobileData {
    static final String TASK="TASK", GOAL="GOAL", SESSION="SESSION";
    private MobileData(){}
    static final class Entity {
        final String type,id,eventId,payload; final long version;
        final Map<String,String> fields;
        Entity(String type,String id,long version,String eventId,String payload){
            this.type=type; this.id=id; this.version=version; this.eventId=eventId; this.payload=payload;
            this.fields=payload==null?Collections.emptyMap():Collections.unmodifiableMap(decode(payload));
        }
        String field(String key){return fields.containsKey(key)?fields.get(key):"";}
        boolean deleted(){return payload==null;}
    }
    static final class Event {
        final String id,device,type,entity,action,parent,before,after,at; final long sequence,base,version;
        Event(String device,long seq,String type,String entity,Entity old,String next,Instant now){
            this(device,seq,type,entity,old,next,now,null);
        }
        Event(String device,long seq,String type,String entity,Entity old,String next,Instant now,String explicitAction){
            id=UUID.randomUUID().toString();this.device=device;sequence=seq;this.type=type;this.entity=entity;at=now.toString();
            base=old==null?0:old.version;version=base+1;parent=old==null?null:old.eventId;before=old==null?null:old.payload;after=next;
            if(Objects.equals(before,after))throw new IllegalArgumentException("Sem alteração");
            if(explicitAction!=null)action=explicitAction;else if(before==null)action="CREATE";else if(after==null)action="DELETE";
            else if(TASK.equals(type)&&!Objects.equals(decode(before).get("done"),decode(after).get("done")))action="true".equals(decode(after).get("done"))?"COMPLETE":"REOPEN";
            else if(GOAL.equals(type)&&!Objects.equals(decode(before).get("archived"),decode(after).get("archived")))action="true".equals(decode(after).get("archived"))?"ARCHIVE":"UNARCHIVE";
            else action="UPDATE";
        }
    }
    static Map<String,String> task(String title){Map<String,String> m=new TreeMap<>();m.put("title",name(title));m.put("description","");m.put("goal","");m.put("due","");m.put("priority","NORMAL");m.put("done","false");m.put("category","Sem categoria");return m;}
    static Map<String,String> goal(String title,int target,LocalDate date){if(target<1||target>200)throw new IllegalArgumentException("Meta deve estar entre 1 e 200");Map<String,String> m=new TreeMap<>();m.put("name",name(title));m.put("description","");m.put("target",Integer.toString(target));m.put("archived","false");m.put("period","WEEKLY");m.put("revisions",date+","+target+",WEEKLY");m.put("category","Sem categoria");return m;}
    private static String name(String s){String n=Objects.requireNonNull(s).trim();if(n.isEmpty()||n.length()>160)throw new IllegalArgumentException("Informe um nome de até 160 caracteres");return n;}
    static void validate(String type,Map<String,String> m){
        if(m==null){if(!TASK.equals(type)&&!GOAL.equals(type)&&!SESSION.equals(type)&&!MobileFocus.TYPE.equals(type))throw new IllegalArgumentException("Tipo inválido");return;}
        if(TASK.equals(type)){keys(m,"title","description","goal","due","priority","done","category");name(m.get("title"));optionalId(m.get("goal"));if(!m.get("due").isEmpty())LocalDate.parse(m.get("due"));if(!Arrays.asList("BAIXA","NORMAL","ALTA").contains(m.get("priority")))throw new IllegalArgumentException("Prioridade inválida");bool(m.get("done"));}
        else if(GOAL.equals(type)){keys(m,"name","description","target","archived","period","revisions","category");name(m.get("name"));target(m.get("target"));bool(m.get("archived"));period(m.get("period"));Set<LocalDate> dates=new HashSet<>();for(String rev:m.get("revisions").split(";",-1)){String[] parts=rev.split(",",-1);if(parts.length!=3||!dates.add(LocalDate.parse(parts[0])))throw new IllegalArgumentException("Revisão inválida");target(parts[1]);period(parts[2]);}}
        else if(MobileFocus.TYPE.equals(type)){MobileFocus.from(m);}
        else if(SESSION.equals(type)){if(m.containsKey("freeMillis"))keys(m,"goal","task","goalName","taskName","minutes","start","end","freeMillis");else keys(m,"goal","task","goalName","taskName","minutes","start","end");optionalId(m.get("goal"));optionalId(m.get("task"));int min=Integer.parseInt(m.get("minutes"));long free=m.containsKey("freeMillis")?Long.parseLong(m.get("freeMillis")):0;if((m.containsKey("freeMillis")?(free<=0||free/60000!=min):(min<1||min>180))||Instant.parse(m.get("end")).isBefore(Instant.parse(m.get("start"))))throw new IllegalArgumentException("Sessão inválida");}
        else throw new IllegalArgumentException("Tipo inválido");
    }
    private static void keys(Map<String,String> m,String... keys){if(!m.keySet().equals(new HashSet<>(Arrays.asList(keys)))||m.containsValue(null))throw new IllegalArgumentException("Campos inválidos");}
    private static void optionalId(String s){if(!s.isEmpty())UUID.fromString(s);}
    private static void bool(String s){if(!"true".equals(s)&&!"false".equals(s))throw new IllegalArgumentException("Estado inválido");}
    private static void target(String s){int n=Integer.parseInt(s);if(n<1||n>200)throw new IllegalArgumentException("Meta inválida");}
    private static void period(String s){if(!Arrays.asList("DAILY","WEEKLY","MONTHLY").contains(s))throw new IllegalArgumentException("Período inválido");}
    static String json(Map<String,String> m){if(m==null)return null;StringJoiner out=new StringJoiner(",","{","}");for(Map.Entry<String,String> e:new TreeMap<>(m).entrySet())out.add(quote(e.getKey())+":"+quote(e.getValue()));return out.toString();}
    private static String quote(String s){StringBuilder b=new StringBuilder("\"");for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c=='"'||c=='\\')b.append('\\').append(c);else if(c<32||Character.isSurrogate(c))b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else b.append(c);}return b.append('"').toString();}
    static Map<String,String> decode(String json){Reader r=new Reader(json);Map<String,String> m=new TreeMap<>();r.take('{');if(!r.peek('}')){while(true){String k=r.string();r.take(':');if(m.put(k,r.string())!=null)throw new IllegalArgumentException("Chave duplicada");if(!r.peek(','))break;r.take(',');}}r.take('}');if(r.pos!=json.length()||!json(m).equals(json))throw new IllegalArgumentException("JSON não canônico");return m;}
    private static final class Reader {final String s;int pos;Reader(String s){this.s=s;}boolean peek(char c){return pos<s.length()&&s.charAt(pos)==c;}void take(char c){if(!peek(c))throw new IllegalArgumentException("JSON inválido");pos++;}String string(){take('"');StringBuilder b=new StringBuilder();while(!peek('"')){if(pos>=s.length())throw new IllegalArgumentException("JSON truncado");char c=s.charAt(pos++);if(c=='\\'){if(pos>=s.length())throw new IllegalArgumentException("Escape inválido");char e=s.charAt(pos++);if(e=='"'||e=='\\')b.append(e);else if(e=='u'&&pos+4<=s.length()){b.append((char)Integer.parseInt(s.substring(pos,pos+4),16));pos+=4;}else throw new IllegalArgumentException("Escape inválido");}else{if(c<32)throw new IllegalArgumentException("Controle inválido");b.append(c);}}take('"');return b.toString();}}
    static final class Dashboard {
        final LocalDate today; final long[] dailyMinutes=new long[7];final long[] dailyCount=new long[7];final long[] dailyMillis=new long[7],dailySessions=new long[7];
        long minutes,pomodoros,freeMillis,freeCount,openTasks,doneTasks,activeGoals,streak;
        Dashboard(List<Entity> rows,LocalDate today,ZoneId zone){this.today=today;Set<LocalDate> dates=new HashSet<>();Set<String> seen=new HashSet<>();for(Entity e:rows){if(e.deleted())continue;if(!seen.add(e.type+":"+e.id))throw new IllegalArgumentException("Registro duplicado");validate(e.type,e.fields);
            if(TASK.equals(e.type)){if("true".equals(e.field("done")))doneTasks++;else openTasks++;}
            else if(GOAL.equals(e.type)){if(!"true".equals(e.field("archived")))activeGoals++;}
            else if(SESSION.equals(e.type)){LocalDate d=Instant.parse(e.field("end")).atZone(zone).toLocalDate();int min=Integer.parseInt(e.field("minutes"));boolean free=MobileFreeFocus.isFree(e);dates.add(d);long delta=java.time.temporal.ChronoUnit.DAYS.between(d,today);if(delta>=0&&delta<7){int index=6-(int)delta;dailyMillis[index]+=MobileFreeFocus.millis(e);dailyMinutes[index]=dailyMillis[index]/60000;dailySessions[index]++;if(!free)dailyCount[6-(int)delta]++;}if(delta==0){minutes=dailyMinutes[6];if(free){freeMillis+=MobileFreeFocus.millis(e);freeCount++;}else pomodoros++;}}
        }LocalDate d=dates.contains(today)?today:today.minusDays(1);while(dates.contains(d)){streak++;d=d.minusDays(1);}}
    }
}

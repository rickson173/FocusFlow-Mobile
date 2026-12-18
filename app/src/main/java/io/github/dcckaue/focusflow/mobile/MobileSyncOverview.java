package io.github.dcckaue.focusflow.mobile;

/** Presentation only: does not authorize, schedule or modify a synchronization. */
final class MobileSyncOverview {
    enum Link {
        STORAGE("Dados indisponíveis","Storage unavailable"),
        MAINTENANCE("Desconectando","Disconnecting"),
        CREDENTIAL("Credencial indisponível","Credential unavailable"),
        PAIRING("Pareando","Pairing"),
        LOCAL("Sem computador","No computer"),
        PAUSED("Sincronização pausada","Sync paused"),
        PERMISSION("Rede local bloqueada","Local network blocked"),
        WAITING("Aguardando conexão","Waiting for connection"),
        RECENT("Comunicação recente","Recent communication");
        final String pt,en;
        Link(String pt,String en){this.pt=pt;this.en=en;}
        String title(boolean english){return english?en:pt;}
    }
    enum Data {
        UNAVAILABLE("Indisponível","Unavailable"),
        SNAPSHOT("Transferindo cópia","Transferring snapshot"),
        CHOICE("Escolha necessária","Choice required"),
        REPLACEMENT("Cópia pendente","Snapshot pending"),
        LOCAL("Dados locais","Local data"),
        CONFLICT("Revisar conflitos","Review conflicts"),
        PENDING("Envio pendente","Upload pending"),
        INCOMING("Aplicação pendente","Application pending"),
        REVIEW("Eventos para análise","Events to review"),
        DIVERGENT("Dados divergentes","Data differs"),
        VERIFIED("Sincronizado","Synced"),
        UNVERIFIED("Aguardando verificação","Awaiting verification");
        final String pt,en;
        Data(String pt,String en){this.pt=pt;this.en=en;}
        String title(boolean english){return english?en:pt;}
    }
    static boolean recent(boolean healthy,boolean problem,long last,long now){
        return healthy&&!problem&&last>0&&now>=last&&now-last<10000;
    }
    static Link link(boolean storage,boolean maintenance,boolean credentialError,boolean paired,
                     boolean busy,boolean enabled,boolean lan,boolean recent){
        if(maintenance)return Link.MAINTENANCE;
        if(!storage)return Link.STORAGE;
        if(credentialError)return Link.CREDENTIAL;
        if(!paired)return busy?Link.PAIRING:Link.LOCAL;
        if(!enabled)return Link.PAUSED;
        if(!lan)return Link.PERMISSION;
        return recent?Link.RECENT:Link.WAITING;
    }
    static Data data(boolean storage,boolean snapshot,boolean paired,boolean choice,boolean replacement,
                     long conflicts,boolean pending,int verified,boolean canVerify){
        return data(storage,snapshot,paired,choice,replacement,conflicts,pending,verified,canVerify,0,0);
    }
    static Data data(boolean storage,boolean snapshot,boolean paired,boolean choice,boolean replacement,
                     long conflicts,boolean pending,int verified,boolean canVerify,long waiting,long review){
        if(!storage)return Data.UNAVAILABLE;
        if(snapshot)return Data.SNAPSHOT;
        if(paired&&choice)return Data.CHOICE;
        if(replacement)return Data.REPLACEMENT;
        if(!paired)return Data.LOCAL;
        if(conflicts>0)return Data.CONFLICT;
        if(review>0)return Data.REVIEW;
        if(waiting>0)return Data.INCOMING;
        if(pending)return Data.PENDING;
        if(canVerify&&verified==2)return Data.DIVERGENT;
        if(canVerify&&verified==1)return Data.VERIFIED;
        return Data.UNVERIFIED;
    }
    private MobileSyncOverview(){}
}

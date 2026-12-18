package io.github.dcckaue.focusflow.mobile;

/** Stable navigation identifiers for saved UI state. */
enum MobilePage {
    DASHBOARD("Início", "Dashboard"), TASKS("Planejar", "Planejamento"), FOCUS("Foco", "Foco"), HISTORY("Progresso", "Progresso"), SETTINGS("Ajustes", "Configurações"), SYNC("Dispositivos", "Dispositivos e sincronização");
    final String tab, title;
    MobilePage(String tab,String title) { this.tab=tab; this.title=title; }
    static MobilePage parse(String name) {
        if(name != null) for(MobilePage p:values()) if(p.name().equals(name)) return p;
        return DASHBOARD;
    }
    /** Legacy statistics were a Home subtab; route restored state to Progress. */
    static MobilePage restore(MobilePage page,boolean legacyStats){
        return page==DASHBOARD&&legacyStats?HISTORY:page;
    }
    MobilePage tabPage() { return this == SYNC ? SETTINGS : this; }
}

package io.github.dcckaue.focusflow.mobile;

/** Stable navigation identifiers for saved UI state. */
enum MobilePage {
    DASHBOARD("Início", "Dashboard"), TASKS("Planejar", "Planejamento"), FOCUS("Focus", "Focus"), HISTORY("Histórico", "Histórico"), SETTINGS("Ajustes", "Configurações"), SYNC("Dispositivos", "Dispositivos e sincronização");
    final String tab, title;
    MobilePage(String tab,String title) { this.tab=tab; this.title=title; }
    static MobilePage parse(String name) {
        if(name != null) for(MobilePage p:values()) if(p.name().equals(name)) return p;
        return DASHBOARD;
    }
    MobilePage tabPage() { return this == SYNC ? SETTINGS : this; }
}

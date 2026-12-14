package io.github.dcckaue.focusflow.mobile;

/** Portable design tokens. No Android or JavaFX dependencies. */
final class MobilePalette {
    enum Element {
        CLASSIC("Clássico"), SNOW("Neve"), FIRE("Fogo"), COSMIC("Cósmico");
        final String title;
        Element(String title) { this.title = title; }
        static Element parse(String value) {
            if (value != null) for (Element e : values()) if (e.name().equals(value)) return e;
            return CLASSIC;
        }
    }
    final int bg, panel, bar, border, text, muted, accent, onAccent, selected;
    private MobilePalette(String bg,String panel,String bar,String border,String text,String muted,String accent,String onAccent,String selected) {
        this.bg=c(bg);this.panel=c(panel);this.bar=c(bar);this.border=c(border);this.text=c(text);this.muted=c(muted);this.accent=c(accent);this.onAccent=c(onAccent);this.selected=c(selected);
    }
    private static int c(String hex) { return (int)(0xff000000L | Long.parseLong(hex,16)); }
    static MobilePalette of(Element e, boolean light) {
        if (light) switch(e) {
            case SNOW: return new MobilePalette("EDF6FB","FFFFFF","E4F0F8","C3D8E6","152B3A","41586B","176384","FFFFFF","D3E9F5");
            case FIRE: return new MobilePalette("FFF3E9","FFFFFF","F9E5D5","E6C8B0","3F241B","77503F","A33A16","FFFFFF","F9DCC9");
            case COSMIC: return new MobilePalette("F2EEFC","FFFFFF","EAE3F7","D4C8E9","291E46","615478","6545B2","FFFFFF","E6DCF9");
            default: return new MobilePalette("F3F4F8","FFFFFF","E9EAF2","D5D8E4","222537","565D72","6537C5","FFFFFF","E9DFFC");
        }
        switch(e) {
            case SNOW: return new MobilePalette("10202D","192F43","142635","34536A","ECF8FF","A6C2D4","9BDCF7","132B39","254963");
            case FIRE: return new MobilePalette("211512","39231E","2C1C17","614037","FFF0E5","D5B6A5","FB923C","321C0D","573322");
            case COSMIC: return new MobilePalette("101126","22213B","191A35","443B61","F2ECFF","BCB4D4","C4ADFF","251742","453568");
            default: return new MobilePalette("101218","1B1E29","181B24","303545","E8EAF2","A3AABD","B69AFF","21143B","34294F");
        }
    }
}

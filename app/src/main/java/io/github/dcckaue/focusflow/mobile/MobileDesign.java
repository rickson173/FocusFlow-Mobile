package io.github.dcckaue.focusflow.mobile;

/** Shared, portable design tokens for the mobile-first screens. */
final class MobileDesign {
    static final int GAP_XS=4,GAP_SM=8,GAP_MD=12,GAP_LG=16,GAP_XL=24;
    static final int PAGE_INSET=16,SURFACE_RADIUS=20,CONTROL_RADIUS=14;
    static final int TOUCH_MIN=48,NAV_HEIGHT=64,NAV_PILL_WIDTH=50,NAV_PILL_HEIGHT=30;
    static final int NAV_ICON=22,NAV_LABEL=11,TITLE=18,BODY=14,CAPTION=12;
    private MobileDesign(){}
    static boolean modernScreen(MobilePage page){
        return page==MobilePage.DASHBOARD||page==MobilePage.TASKS||page==MobilePage.HISTORY;
    }
    // Existing palette is retained. Borders denote input or separation, not every surface.
    static int surface(MobilePalette p){return p.panel;}
    static int secondary(MobilePalette p){return p.bar;}
    static int selection(MobilePalette p){return p.selected;}
    static int onSelection(MobilePalette p){return p.accent;}
}

package io.github.dcckaue.focusflow.mobile;

/** Layout contracts and legacy navigation restoration, independent of Android SDK. */
public final class MobileDesignSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Check "+checks);}
    private static double channel(int v){double x=v/255.0;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
    private static double lum(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    private static double contrast(int first,int second){double a=lum(first),b=lum(second);return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);}
    public static void main(String[] args){
        for(MobilePage p:MobilePage.values()){
            check(MobilePage.parse(p.name())==p);
            check(MobilePage.restore(p,false)==p);
            check(MobilePage.restore(p,true)==(p==MobilePage.DASHBOARD?MobilePage.HISTORY:p));
        }
        check(MobilePage.parse(null)==MobilePage.DASHBOARD);
        check(MobilePage.SYNC.tabPage()==MobilePage.SETTINGS);
        check(MobilePage.HISTORY.tab.equals("Progresso"));
        check(UiLanguage.text("Progresso",true).equals("Progress"));
        check(UiLanguage.text("Foco",true).equals("Focus"));
        check(MobileDesign.modernScreen(MobilePage.DASHBOARD)&&MobileDesign.modernScreen(MobilePage.HISTORY)&&MobileDesign.modernScreen(MobilePage.TASKS));
        check(!MobileDesign.modernScreen(MobilePage.FOCUS)&&!MobileDesign.modernScreen(MobilePage.SETTINGS)&&!MobileDesign.modernScreen(MobilePage.SYNC));
        check(MobileDesign.TOUCH_MIN>=48&&MobileDesign.NAV_HEIGHT>=MobileDesign.TOUCH_MIN);
        check(MobileDesign.NAV_PILL_WIDTH>=MobileDesign.NAV_ICON&&MobileDesign.NAV_PILL_HEIGHT>=MobileDesign.NAV_ICON);
        for(MobilePalette.Element e:MobilePalette.Element.values())for(boolean light:new boolean[]{false,true}){
            MobilePalette p=MobilePalette.of(e,light);
            check(contrast(p.text,MobileDesign.surface(p))>=4.5);
            check(contrast(p.muted,p.bg)>=4.5);
            check(contrast(p.text,MobileDesign.secondary(p))>=4.5);
            check(contrast(p.onAccent,p.accent)>=4.5);
            check(contrast(MobileDesign.onSelection(p),MobileDesign.selection(p))>=4.5);
        }
        System.out.println("MobileDesign: "+checks+" checks OK");
    }
}

package io.github.dcckaue.focusflow.mobile;

/** Geometry checks for portrait, landscape, large font/controls and extra content. */
public final class MobileFocusLayoutSelfTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        check(MobileFocusLayout.dialSize(280,340)==280);
        check(MobileFocusLayout.dialSize(700,340)==340);
        check(MobileFocusLayout.dialSize(0,340)==0);
        check(MobileFocusLayout.dialTop(800,56,320,150,12)==240);
        for(int width:new int[]{160,240,320,360,600,900})for(int screen:new int[]{260,400,520,700,900,1200})for(int head:new int[]{48,70,110})for(int lower:new int[]{48,110,170,350,600}){
            int dial=MobileFocusLayout.dialSize(width,Math.min(340,Math.max(190,screen/2))),gap=12;
            int natural=MobileFocusLayout.minimumHeight(head,dial,lower,gap);
            int height=Math.max(screen,natural);
            int top=MobileFocusLayout.dialTop(height,head,dial,lower,gap);
            check(top>=head+gap&&top+dial+gap+lower<=height);
            int target=(height-dial)/2;
            if(target>=head+gap&&target+dial+gap+lower<=height)check(top==target);
        }
        System.out.println("MobileFocusLayout: "+checks+" checks OK");
    }
}

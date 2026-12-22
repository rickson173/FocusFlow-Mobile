package io.github.dcckaue.focusflow.mobile;

/** Portable geometry for centering the dial without colliding with controls. Units are consistent pixels. */
final class MobileFocusLayout {
    static int dialSize(int width,int maxSize){return Math.max(0,Math.min(width,maxSize));}
    static int minimumHeight(int header,int dial,int lower,int gap){return header+dial+lower+2*gap;}
    static int dialTop(int height,int header,int dial,int lower,int gap){
        int min=header+gap;
        int max=Math.max(min,height-lower-gap-dial);
        return Math.max(min,Math.min(max,(height-dial)/2));
    }
    private MobileFocusLayout(){}
}

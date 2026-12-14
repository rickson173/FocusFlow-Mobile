package io.github.dcckaue.focusflow.mobile;

/** Desktop sprite artwork adapted to a platform-neutral 42x36 raster. */
final class MobileSlimeArt {
    static final int W=42,H=36;
    enum Action { WALK, COOKIE, COFFEE, SWORD, GLASSES, DISSOLVE, FLICK, ALIEN, ASTEROID }
    private final int[] pixels=new int[W*H];
    private final MobilePalette.Element theme;
    private final Action action;
    private final double age,actionTime;
    private final boolean holding,facingRight;
    private boolean mirror;
    private int turns;
    private static final java.util.Map<String,Integer> COLORS=new java.util.concurrent.ConcurrentHashMap<>();
    private MobileSlimeArt(MobilePalette.Element theme,Action action,double age,double time,boolean holding,boolean right){this.theme=theme;this.action=action;this.age=age;this.actionTime=time;this.holding=holding;this.facingRight=right;}
    static int[] frame(MobilePalette.Element theme,Action action,double age,double time,boolean animated,boolean holding,boolean right){MobileSlimeArt art=new MobileSlimeArt(theme,action,age,time,holding,right);art.draw(animated);return art.pixels;}
    private void rect(int x,int y,int w,int h,String c){
        int color=COLORS.computeIfAbsent(c,k->{long rgb=Long.parseLong(k.substring(1),16);return k.length()==9?(int)((rgb>>>8)|((rgb&255)<<24)):(int)(0xff000000L|rgb);});
        for(int py=y;py<y+h;py++)for(int px=x;px<x+w;px++){
            int xx=mirror?W-1-px:px,yy=py;
            for(int i=0;i<turns;i++){int nx=21-(yy-18)-1;yy=18+(xx-21);xx=nx;}
            if(xx>=0&&xx<W&&yy>=0&&yy<H)pixels[yy*W+xx]=color;
        }
    }
    private int poseX(){
        if(action==Action.ALIEN)return 4;
        if(action==Action.ASTEROID)return actionTime>=1.15&&actionTime<1.85?3:5;
        return 8;
    }
    private int spaceBob(){return action==Action.ASTEROID&&actionTime>=1.15&&actionTime<1.8?-2:0;}
    private void draw(boolean animated){
        java.util.Arrays.fill(pixels,0);
        double t=actionTime;
        if(action==Action.FLICK){drawFlick(animated,t);return;}
        double dissolve=action==Action.DISSOLVE ? (t<1.1?Math.min(1,t/1.1):t<1.65?1:Math.max(0,1-(t-1.65)/1.05)) : 0;
        int bob=animated && !holding && action==Action.WALK ? new int[]{0,1,3,4,3,1}[(int)(age*10)%6] : 0;
        int squash=animated && action==Action.COOKIE && t>1.05 && t<1.8?2:0;
        int bx=poseX(),by=10-bob+squash+spaceBob();
        // Keep props on the facing side without ever exceeding the reserved sprite bounds.
        
        mirror=!facingRight;
        if(dissolve<.98){rect(9,29,24,2,"#00000030");rect(12,28,18,1,"#00000020");}
        costumeBack(bx,by,squash,dissolve,animated);
        if(theme==MobilePalette.Element.COSMIC)glassBack(bx,by,dissolve);
        body(bx,by,squash,dissolve);
        costumeHead(bx,by,dissolve);
        if(theme==MobilePalette.Element.COSMIC)spaceSuit(bx,by,squash,dissolve);
        if(dissolve==0){
            boolean blink=animated && ((int)(age*10)%47>=45);
            if(action==Action.GLASSES && t>.65 && t<2.65)glasses(bx,by,t);
            else if(action==Action.COFFEE && t>=.8 && t<1.85)sipFace(bx,by);
            else if(action==Action.ASTEROID&&t>=1.15&&t<2.25)dizzyFace(bx,by);
            else face(bx,by,blink && !holding,holding || (action==Action.COOKIE && t>.65 && t<1.55) || (action==Action.ALIEN&&t<1.4));
            if(theme==MobilePalette.Element.COSMIC)glassShine(bx,by);
            if(action==Action.ALIEN)alienEncounter(bx,by,t);
            if(action==Action.ASTEROID)asteroidEncounter(bx,by,t);
            if(action==Action.COOKIE && t<1.55)cookie(bx,by,t);
            if(action==Action.COOKIE && t>=1.55 && t<2.6)spark(bx+23,by-2+(int)((t-1.55)*-3));
            if(action==Action.COFFEE && t<2.75)coffee(bx,by,t);
            if(action==Action.SWORD && t>.2 && t<2.8)sword(bx,by,t);
            if(action==Action.GLASSES && t>1.05 && t<2.5)spark(bx+22,by-2);
        }
        if(dissolve>0 && dissolve<.99){for(int i=0;i<12;i++){int px=bx+((i*17+3)%25)-2+(int)((i%3-1)*dissolve*4);int py=by+((i*7)%17)-(int)(dissolve*(3+i%5));rect(px,py,1+(i%2),1+(i%2),i%3==0?"#d7b5ff":"#a365ef");}}
        mirror=false; turns=0;
    }
    private void drawFlick(boolean animated,double t){
        rect(9,29,24,2,"#00000030");
        int hop=animated && t<.48?(int)Math.round(5*Math.sin(Math.PI*t/.48)):0;
        int bx=8,by=10-hop;
        
        // Quarter-turns retain the hard pixel-art edges during the comic tumble.
        if(animated && t<.48){
            turns=Math.min(3,(int)(t/.12));
        }
        mirror=!facingRight;
        costumeBack(bx,by,0,0,animated);
        if(theme==MobilePalette.Element.COSMIC)glassBack(bx,by,0);
        body(bx,by,0,0);
        costumeHead(bx,by,0);
        if(theme==MobilePalette.Element.COSMIC)spaceSuit(bx,by,0,0);
        for(int i=0;i<3;i++){
            rect(bx+6+i,by+8+i,1,1,"#30194d");rect(bx+8-i,by+8+i,1,1,"#30194d");
            rect(bx+17+i,by+8+i,1,1,"#30194d");rect(bx+19-i,by+8+i,1,1,"#30194d");
        }
        rect(bx+11,by+12,4,3,"#30194d");rect(bx+12,by+14,2,1,"#e976b7");
        if(theme==MobilePalette.Element.COSMIC)glassShine(bx,by);
        mirror=false; turns=0;
        spark(9+(animated?(int)(t*9)%4:0),5);
        spark(32-(animated?(int)(t*9)%4:0),7);
    }
    private void body(int x,int y,int squash,double dissolve){
        int[] starts={10,7,5,4,3,2,2,1,1,0,0,0,0,1,1,3,5};
        int[] ends=  {15,18,20,21,22,23,23,24,24,25,25,25,25,24,24,22,20};
        int rows=starts.length-squash;
        for(int r=0;r<rows;r++){
            int source=(r==rows-1?starts.length-1:r);
            for(int c=starts[source];c<=ends[source];c++){
                if(dissolve>0 && ((c*71+r*43+c*r*13)&255)/255.0<dissolve)continue;
                String ink;
                boolean edge=r==0||r==rows-1||c==starts[source]||c==ends[source]||(r>0&&(c<starts[r-1]||c>ends[r-1]));
                if(edge)ink="#44236f";
                else if(r>=rows-4||c>=22)ink="#7541c2";
                else if(r<5)ink="#c699ff";
                else ink="#a46aef";
                if(r>=2&&r<=4&&c>=8&&c<=12)ink="#ead9ff";
                if(r==5&&c>=6&&c<=8)ink="#d9b9ff";
                rect(x+c,y+r,1,1,ink);
            }
        }
    }
    private void face(int x,int y,boolean blink,boolean eating){
        rect(x+6,y+8,3,blink?1:4,"#30194d");rect(x+17,y+8,3,blink?1:4,"#30194d");
        if(!blink){rect(x+6,y+8,1,1,"#fff4ff");rect(x+17,y+8,1,1,"#fff4ff");}
        rect(x+3,y+12,3,2,"#f5a3d5");rect(x+20,y+12,3,2,"#f5a3d5");
        if(eating){rect(x+10,y+11,6,4,"#30194d");rect(x+11,y+14,4,1,"#e976b7");}
        else{rect(x+10,y+12,1,1,"#30194d");rect(x+15,y+12,1,1,"#30194d");rect(x+11,y+13,4,1,"#30194d");}
    }
    private void cookie(int x,int y,double t){
        // Round, golden biscuit with chocolate chips and three successive bites.
        int px=x+25-(int)Math.round(13*Math.min(1,t/.72)),py=y+8;
        int bite=t<.83?0:t<1.08?1:t<1.32?2:3;
        int[] left={3,1,1,0,0,0,1,1,3};
        int[] right={5,7,7,8,8,8,7,7,5};
        for(int j=0;j<9;j++)for(int i=left[j];i<=right[j];i++){
            // Bite marks start on the side nearest the slime's mouth.
            if(bite>=1 && i<=2 && j>=2 && j<=6)continue;
            if(bite>=2 && i<=5 && j>=1 && j<=7)continue;
            if(bite>=3 && i<=7)continue;
            boolean edge=j==0||j==8||i==left[j]||i==right[j];
            boolean chip=(i==3&&j==2)||(i==6&&j==3)||(i==2&&j==5)||(i==5&&j==6)||(i==7&&j==5);
            rect(px+i,py+j,1,1,edge?"#794525":chip?"#603526":j<3?"#f7d18b":j>6?"#bc773e":"#e6a854");
        }
        if(bite>0){int phase=(int)(t*12)%3;rect(x+13-phase,y+15-phase,1,1,"#f7d18b");rect(x+19+phase,y+13+phase,1,1,"#e6a854");}
    }
    private void sipFace(int x,int y){
        // Closed, contented eyes while sipping.
        rect(x+6,y+9,3,1,"#30194d");rect(x+5,y+10,1,1,"#30194d");rect(x+9,y+10,1,1,"#30194d");
        rect(x+17,y+9,3,1,"#30194d");rect(x+16,y+10,1,1,"#30194d");rect(x+20,y+10,1,1,"#30194d");
        rect(x+3,y+12,3,2,"#f5a3d5");rect(x+20,y+12,3,2,"#f5a3d5");
        rect(x+12,y+12,2,2,"#30194d");
    }
    private void coffee(int x,int y,double t){
        // Lift the cup toward the mouth, sip, lower it, then put it away.
        double lift=t<.8?Math.min(1,t/.8):t<1.85?1:Math.max(0,1-(t-1.85)/.55);
        int px=x+22-(int)Math.round(11*lift),py=y+15-(int)Math.round(6*lift);
        rect(px+7,py+2,4,5,"#765f91");rect(px+8,py+3,2,3,"#14151e");
        rect(px,py,8,7,"#765f91");rect(px+1,py+1,6,5,"#eee8ff");
        rect(px+2,py+6,4,1,"#c4b5de");rect(px+1,py,6,2,"#a66c44");rect(px+2,py,4,1,"#693e2b");
        rect(px+1,py+2,1,3,"#ffffff");
        rect(px-2,py+4,3,2,"#a46aef");
        // Two rising wisps, in integer pixels, kept inside the 42 x 36 sprite.
        int phase=(int)(t*7)%4;
        for(int i=0;i<2;i++){
            int sy=py-2-((phase+i*2)%4),sx=px+2+i*3+((phase+i)%2);
            rect(sx,sy,1,2,"#dfcef7a0");rect(sx+1,sy-1,1,1,"#dfcef760");
        }
        if(t>2.2)spark(x+22,y-2);
    }
    private void sword(int x,int y,double t){
        int sx=x+23,sy=y+11;
        // A little pixel sword, alternating between upright and a diagonal swing.
        if(t<1.1||t>2.15){rect(sx,sy-12,4,12,"#445071");rect(sx+1,sy-13,2,11,"#dbeafe");rect(sx+2,sy-11,1,9,"#8ed9f5");rect(sx-2,sy,8,2,"#e7b64d");rect(sx+1,sy+2,2,5,"#774e42");rect(sx,sy+6,4,2,"#e7b64d");}
        else{for(int i=0;i<9;i++){rect(sx-1+i,sy-1-i,3,3,"#445071");rect(sx+i,sy-i,2,1,"#dbeafe");}rect(sx-3,sy-2,3,6,"#e7b64d");rect(sx-5,sy+3,4,2,"#774e42");}
        rect(x+23,y+12,4,3,"#a46aef");
    }
    private void glasses(int x,int y,double t){
        int gy=y+8-(int)(Math.max(0,1.05-t)*10);
        if(theme==MobilePalette.Element.SNOW)gy=Math.max(y+6,gy); // do not slide through the knitted brim
        rect(x+4,gy,19,2,"#261a3c");rect(x+5,gy+2,8,5,"#261a3c");rect(x+15,gy+2,8,5,"#261a3c");rect(x+12,gy+2,4,1,"#261a3c");
        rect(x+6,gy+2,4,1,"#acd8f5");rect(x+16,gy+2,4,1,"#acd8f5");rect(x+7,gy+3,2,1,"#6c90bb");rect(x+17,gy+3,2,1,"#6c90bb");rect(x+11,y+14,5,1,"#30194d");
    }

    // Costume pixels use the same pose origin, mirror and tumble transform as the body.
    // The tail is behind the body, while headgear stays above the eyes and held props.
    // Dissolution removes costume pixels progressively, rather than popping off the outfit.
    private void costumeRect(int x,int y,int w,int h,String ink,double dissolve){
        if(dissolve>=1)return;
        if(dissolve<=0){rect(x,y,w,h,ink);return;}
        for(int py=y;py<y+h;py++)for(int px=x;px<x+w;px++){
            int hash=(px*71+py*43+px*py*13)&255;
            if(hash/255.0>=dissolve)rect(px,py,1,1,ink);
        }
    }
    private void costumeBack(int x,int y,int squash,double dissolve,boolean animated){
        if(theme==MobilePalette.Element.COSMIC){
            // Backpack and a compact white pressure suit; all pieces use the body pose.
            costumeRect(x-2,y+9,7,10,"#494666",dissolve);
            costumeRect(x-1,y+10,5,8,"#aabedb",dissolve);
            costumeRect(x,y+10,2,7,"#eef6ff",dissolve);
            costumeRect(x-2,y+12,2,3,"#6d91bb",dissolve);
            return;
        }
        if(theme!=MobilePalette.Element.FIRE)return;
        // A flexible devil tail attached to the rear flank. The arrow tip swings up/down.
        // It is deliberately kept on the opposite side from the cookie, cup and sword.
        int wave=animated?(int)Math.round(2*Math.sin(age*7)):0;
        int base=y+11-Math.min(1,squash),tip=y+7+wave;
        // Tuck the tail in during the quarter-turn tumble to keep it inside the sprite.
        int tailX=action==Action.FLICK?x-2:x-5+(animated?(int)Math.round(Math.cos(age*7)):0);
        int[][] path={{x+3,base},{x+1,base},{x-1,base+1},{tailX+1,base},{tailX,tip+1},{tailX,tip}};
        for(int i=1;i<path.length;i++){
            int x0=path[i-1][0],y0=path[i-1][1],x1=path[i][0],y1=path[i][1];
            int dx=Math.abs(x1-x0),dy=-Math.abs(y1-y0),sx=x0<x1?1:-1,sy=y0<y1?1:-1,err=dx+dy;
            while(true){
                costumeRect(x0,y0,2,2,"#74243e",dissolve);
                costumeRect(x0,y0,1,1,"#f15b68",dissolve);
                if(x0==x1&&y0==y1)break;
                int e=2*err;if(e>=dy){err+=dy;x0+=sx;}if(e<=dx){err+=dx;y0+=sy;}
            }
        }
        costumeRect(tailX,tip-3,1,1,"#922c49",dissolve);
        costumeRect(tailX-1,tip-2,3,1,"#f15b68",dissolve);
        costumeRect(tailX-2,tip-1,5,2,"#922c49",dissolve);
        costumeRect(tailX-1,tip-1,3,1,"#ff8790",dissolve);
        costumeRect(tailX,tip+1,1,1,"#f15b68",dissolve);
    }
    private void costumeHead(int x,int y,double d){
        if(theme==MobilePalette.Element.COSMIC){
            // Rounded pressure dome. The silver rim is anchored to the suit collar.
            boolean open=action==Action.COOKIE||action==Action.COFFEE||action==Action.GLASSES;
            for(int r=0;r<DOME.length;r++){
                int half=DOME[r],prev=r==0?0:DOME[r-1],next=r==DOME.length-1?0:DOME[r+1];
                for(int c=13-half;c<13+half;c++){
                    int dist=Math.min(c-(13-half),13+half-1-c);
                    boolean edge=dist==0||r==0||r==DOME.length-1||c<13-prev||c>=13+prev||c<13-next||c>=13+next;
                    boolean rim=edge||dist<=1||r<=1||r>=DOME.length-2;
                    if(!rim)continue;
                    if(open&&r>=13&&c>=19)continue;
                    String ink=edge?"#45475b":r>=17||c>=22?"#a4b2c7":"#f1f4f1";
                    costumeRect(x+c,y-5+r,1,1,ink,d);
                }
            }
        }else if(theme==MobilePalette.Element.SNOW){
            // Fitted knitted cap: the brim overlaps the upper silhouette, never the eyes.
            // No scarf or dangling pixels beneath the body.
            String outline="#294769", shade="#397ba8", knit="#78bfe8", lit="#a9ddfa", white="#e9f5ff";
            String[] cap={
                ".........oooo.........",
                "........owwwwo........",
                "........owwwwo........",
                ".....oooowwwoooo......",
                "....oskkkookkkkso.....",
                "...osklkkkkkklkkso....",
                "..oskkkklkkkkkkkkso...",
                ".oskkkkkkkkkkkkkkkso..",
                "owwwwwwwwwwwwwwwwwwwo.",
                "owwwlwwwlwwwlwwwlwwwo.",
                ".ooooooooooooooooooo.."
            };
            for(int row=0;row<cap.length;row++)for(int col=0;col<cap[row].length();col++){
                char c=cap[row].charAt(col);if(c=='.')continue;
                String ink=c=='o'?outline:c=='s'?shade:c=='k'?knit:c=='l'?lit:white;
                costumeRect(x+2+col,y-5+row,1,1,ink,d);
            }
        }else if(theme==MobilePalette.Element.FIRE){
            // Curved horns overlap the body by two pixels at their roots.
            String[] horn={"o....","oo...","oko..","okko.",".okko",".okko","..ooo"};
            for(int row=0;row<horn.length;row++)for(int col=0;col<horn[row].length();col++){
                char c=horn[row].charAt(col);if(c=='.')continue;
                String ink=c=='o'?"#852b49":"#fa6674";
                costumeRect(x+4+col,y-2+row,1,1,ink,d);
                costumeRect(x+21-col,y-2+row,1,1,ink,d);
            }
        }
    }
    private static final int[] DOME={5,8,10,12,13,14,14,15,15,15,15,15,15,15,15,15,14,14,13,12,10,8,6};
    private void glassBack(int x,int y,double d){
        for(int r=0;r<DOME.length;r++){
            int half=DOME[r];
            costumeRect(x+13-half,y-5+r,half*2,1,r<8?"#354563":"#29334f",d);
        }
    }
    private void glassShine(int x,int y){
        // Highlights are kept above the eyes: the face stays readable through the dome.
        rect(x+5,y-1,5,1,"#c7eaff");rect(x+4,y,2,1,"#d5f4ff");
        rect(x+3,y+1,1,3,"#91bddb");rect(x+24,y+3,1,3,"#9fc4e5");
    }
    private void dizzyFace(int x,int y){
        for(int i=0;i<3;i++){
            rect(x+6+i,y+8+i,1,1,"#30194d");rect(x+8-i,y+8+i,1,1,"#30194d");
            rect(x+17+i,y+8+i,1,1,"#30194d");rect(x+19-i,y+8+i,1,1,"#30194d");
        }
        rect(x+11,y+12,4,3,"#30194d");rect(x+12,y+14,2,1,"#e976b7");
    }
    private void alienEncounter(int x,int y,double t){
        // Small green visitor approaches, waves, exchanges a heart and departs.
        if(t>=3.8)return;
        int ax=t<1?36-(int)Math.round(4*t):t<3?32:32+(int)Math.round(4*(t-3)/.8);
        int ay=17-(int)Math.round(2*Math.sin(t*5));
        rect(ax+1,ay-2,1,2,"#73db91");rect(ax+4,ay-2,1,2,"#73db91");
        rect(ax,ay,6,5,"#286248");rect(ax+1,ay,4,4,"#86efac");
        rect(ax+1,ay+1,1,2,"#163b32");rect(ax+4,ay+1,1,2,"#163b32");
        rect(ax+2,ay+3,2,1,"#28533b");rect(ax+1,ay+5,4,2,"#53b98a");
        if(t>=1&&t<2.5){rect(ax-1,ay+4-(int)(t*8)%2,2,1,"#86efac");rect(x+24,y+11,3,2,"#edf5ff");}
        if(t>=1.55&&t<2.9){int hy=9-(int)((t-1.55)*3);rect(32,hy,2,2,"#fda4d5");rect(35,hy,2,2,"#fda4d5");rect(32,hy+2,5,1,"#f472b6");rect(33,hy+3,3,1,"#f472b6");rect(34,hy+4,1,1,"#f472b6");}
    }
    private void asteroidEncounter(int x,int y,double t){
        if(t<1.15){
            int ax=36-(int)Math.round(5*t/1.15),ay=2+(int)Math.round(10*t/1.15);
            rect(ax,ay+1,6,5,"#61566e");rect(ax+1,ay,4,7,"#8c8295");rect(ax+1,ay+1,3,3,"#b8aab6");rect(ax+3,ay+4,2,2,"#50485d");rect(ax+1,ay+2,1,1,"#6b6178");
        }else if(t<1.85){
            int p=(int)((t-1.15)*8);spark(31+p/2,11-p/2);
            for(int i=0;i<4;i++)rect(32+(i%2)*3+p/2,14+i*3-p,1,1,"#b8aab6");
        }
        if(t>=1.15&&t<2.45){spark(10+(int)(t*8)%4,4);spark(27-(int)(t*8)%4,5);}
        if(t>=2.6&&t<3.5)spark(32,8);
    }
    private void spaceSuit(int x,int y,int squash,double d){
        // The lower suit follows the compressed body, never covering the mouth.
        int bottom=y+16-squash;
        costumeRect(x+3,bottom,20,3,"#4b4a69",d);
        costumeRect(x+4,bottom,18,2,"#eaf3ff",d);
        costumeRect(x+5,bottom+2,6,1,"#a5b9d8",d);
        costumeRect(x+15,bottom+2,6,1,"#a5b9d8",d);
        costumeRect(x+10,bottom,6,2,"#91a9cf",d);
        costumeRect(x+11,bottom,2,1,"#57d7d2",d);
        costumeRect(x+14,bottom,1,1,"#fbbf78",d);
    }
    private void spark(int x,int y){rect(x,y-2,1,5,"#ffe3a3");rect(x-2,y,5,1,"#ffe3a3");}
}

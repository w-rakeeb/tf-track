package com.wrakeeb.tftrack;
final class Palette {
    static final String[] titles={"Arena","Cashout","Glacier","Orchid","Graphite","Mint"};
    static final int[] hues={0xffdf173c,0xffffc238,0xff63b6ff,0xffbf99ff,0xffd2d6e1,0xff57e5b4};
    static final int[] day={0xffcb1131,0xff945000,0xff005cbb,0xff7537be,0xff434950,0xff00684e};
    static final class Colors {
        final int ink,muted,surface,raised,background,border,accent,onAccent,wash,signal;
        Colors(boolean dark,int hue){
            ink=dark?0xfff9f9fb:0xff11131b;
            muted=dark?0xffacb1bf:0xff565f72;
            background=dark?0xff101115:0xffeff0f3;
            surface=dark?0xff1c1e25:0xffffffff;
            raised=dark?0xff292c35:0xffe6e9ef;
            border=dark?0xff343741:0xffd5d9e2;
            accent=dark?hues[hue]:day[hue];
            signal=dark&&hue==0?0xffff566e:accent;
            onAccent=dark&&hue>0?0xff121318:0xffffffff;
            wash=Motion.blend(surface,signal,.15f);
        }
    }
}

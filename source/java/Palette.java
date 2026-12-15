package com.wrakeeb.tftrack;
final class Palette {
    static final String[] titles={"Arena","Cashout","Glacier","Orchid","Graphite","Mint"};
    static final int[] hues={0xffd51f3e,0xffffc238,0xff63b6ff,0xffbf99ff,0xffd2d6e1,0xff57e5b4};
    static final int[] day={0xffcf1d3c,0xff945000,0xff005cbb,0xff7537be,0xff434950,0xff00684e};
    static final class Colors {
        final int ink,muted,surface,raised,background,border,accent,onAccent,wash,signal;
        Colors(boolean dark,int hue){
            ink=dark?0xfffffafa:0xff1c191f;
            muted=dark?0xffb4adbb:0xff645d69;
            background=dark?0xff17151a:0xfff5f0f0;
            surface=dark?0xff201d23:0xfffffafa;
            raised=dark?0xff2b2730:0xffece6e6;
            border=dark?0xff3a343f:0xffded6d6;
            accent=dark?hues[hue]:day[hue];
            signal=dark&&hue==0?0xffff536f:accent;
            onAccent=dark&&hue>0?0xff121318:0xffffffff;
            wash=Motion.blend(surface,signal,.15f);
        }
    }
}

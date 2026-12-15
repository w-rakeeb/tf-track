package com.wrakeeb.tftrack;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;
import java.io.*;
import java.net.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;

final class Community {
    private final MainActivity a;
    Community(MainActivity a){this.a=a;}
    static final String[] names={"THE FINALS","lycommit","Snake_Nade","Perzzon","EkaZoko","JinkoLIVE","Appoh","HazedNConfused","THiiXY"};
    static final String[] links={"thefinals","lycommit","snake_nade","perzzon","ekazoko","jinkolive","@Appoh","@HazedNConfused","channel/UCMJy5yBQq-RhcCnh20W9xzQ"};
    static final String[] images={
        "https://static-cdn.jtvnw.net/jtv_user_pictures/d0c2b270-d2c9-4081-ac5a-ef485885976d-profile_image-300x300.png",
        "https://static-cdn.jtvnw.net/jtv_user_pictures/4d7efb9d-5d06-408e-ae70-4d3b2c56cb75-profile_image-300x300.png",
        "https://static-cdn.jtvnw.net/jtv_user_pictures/52b25e03-5d4b-4093-ab53-c324f7d0e962-profile_image-300x300.png",
        "https://static-cdn.jtvnw.net/jtv_user_pictures/ce944c7c-864c-4509-b727-60f08f6c7650-profile_image-300x300.png",
        "https://static-cdn.jtvnw.net/jtv_user_pictures/c08fd4bf-44cc-40fd-9068-7ceba79a0569-profile_image-300x300.png",
        "https://static-cdn.jtvnw.net/jtv_user_pictures/b84e1459-e735-48c1-a04c-16f53942b8bc-profile_image-300x300.png",
        "https://yt3.googleusercontent.com/3TdC9vqf_ZKaaMWUmjw4_dtKCsnttEignJvoX6ZZR8V74UjboAeywSkLaT8AxGoalDtiXMRI=s300-c-k-c0x00ffffff-no-rj",
        "https://yt3.googleusercontent.com/jNlNNt6bRnp-iDFhZrdgBW1dpi5huJvlJoDybVtdLd-o7GekSrp18cfmGGuwS2w3C8gpmD3n3Q=s300-c-k-c0x00ffffff-no-rj",
        "https://yt3.googleusercontent.com/ytc/AIdro_lobEygh6O_Bjl7h7mr4MTRESHAyLTBfmIrqCBX7xUBostd5FaRyhFqYGRxUGQnwchWjQ=s300-c-k-c0x00ffffff-no-rj"
    };
    private static final ExecutorService workers=Executors.newFixedThreadPool(3);
    private final android.util.LruCache<Integer,Bitmap> cache=new android.util.LruCache<>(9);
    int channel;
    static final int purple=0xff772ce8,red=0xffd61936;
    void profile(int k){a.open((k<6?"https://www.twitch.tv/":"https://www.youtube.com/")+links[k]);}
    void picture(int k,ImageView view){
        Bitmap photo=cache.get(k);if(photo!=null){view.setImageBitmap(photo);return;}
        workers.execute(()->{
            HttpURLConnection request=null;
            try{
                request=(HttpURLConnection)new URL(images[k]).openConnection();
                request.setInstanceFollowRedirects(false);request.setConnectTimeout(5500);request.setReadTimeout(7000);
                if(request.getResponseCode()!=200)return;
                byte[] bytes;
                try(InputStream in=request.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] part=new byte[8192];int len;
                    while((len=in.read(part))>0){if(out.size()+len>600000)return;out.write(part,0,len);}
                    bytes=out.toByteArray();
                }
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                if(opts.outWidth>640||opts.outHeight>640)return;
                Bitmap avatar=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                if(avatar!=null){cache.put(k,avatar);a.main.post(()->{
                    if(!a.isDestroyed()&&view.isAttachedToWindow()){view.setImageBitmap(avatar);Motion.enter(view,a.d(3));}
                });}
            }catch(IOException ignored){}finally{if(request!=null)request.disconnect();}
        });
    }
    ImageView symbol(int drawable,int color,int size){
        ImageView logo=new ImageView(a);logo.setImageResource(drawable);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(color!=0)logo.setImageTintList(ColorStateList.valueOf(color));logo.setLayoutParams(a.lp(a.d(size),a.d(size)));return logo;
    }
    FrameLayout portrait(int k,int size){
        FrameLayout tile=new FrameLayout(a);tile.setBackground(a.shape(k<6?purple:red,15,0));tile.setClipToOutline(true);
        TextView monogram=a.title(names[k].substring(0,1),size/2,Color.WHITE);monogram.setGravity(Gravity.CENTER);
        tile.addView(monogram,new FrameLayout.LayoutParams(W,W));
        ImageView photo=new ImageView(a);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(photo,new FrameLayout.LayoutParams(W,W));picture(k,photo);
        tile.setLayoutParams(a.lp(a.d(size),a.d(size)));return tile;
    }
    void feature(LinearLayout l,boolean youtube){
        LinearLayout hero=a.box(true);a.pad(hero,16,18);
        hero.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,youtube?new int[]{0xffde1237,0xff7c112b}:new int[]{0xff8234e9,0xff382163}));
        FrameLayout wrap=new FrameLayout(a);wrap.setBackground(a.shape(0xff27192d,16,0));wrap.setClipToOutline(true);l.addView(wrap);
        wrap.addView(hero,new FrameLayout.LayoutParams(W,H));
        LinearLayout copy=a.box(false);hero.addView(copy,a.weight());
        LinearLayout mark=a.box(true);copy.addView(mark);mark.addView(symbol(youtube?R.drawable.brand_youtube:R.drawable.brand_twitch,Color.WHITE,20));a.gap(mark,8);
        TextView badge=a.text(youtube?"YOUTUBE":"TWITCH",12,700,Color.WHITE);badge.setLetterSpacing(.11f);mark.addView(badge);
        a.space(copy,11);copy.addView(a.title(youtube?"Watch now":"Live streams",28,Color.WHITE));
        a.space(copy,4);copy.addView(a.text(youtube?"Explore videos  ↗":"Open directory  ↗",13,560,Color.WHITE));
        hero.addView(symbol(youtube?R.drawable.brand_youtube:R.drawable.brand_twitch,0x45ffffff,76));
        wrap.setOnClickListener(v->a.open(youtube?"https://www.youtube.com/results?search_query=THE+FINALS+gameplay":"https://www.twitch.tv/directory/category/the-finals"));
    }
    void gallery(LinearLayout l){
        l.removeAllViews();boolean yt=channel==1;feature(l,yt);a.space(l,17);
        l.addView(a.text(yt?"Featured channels":"Most watched   /   Dec 2026",15,650,a.c.ink));a.space(l,10);
        int first=yt?6:0,end=yt?9:6;
        for(int i=first;i<end;i++){
            int k=i;LinearLayout card=a.box(true);a.touch(card,a.c.surface,16,a.c.border,()->profile(k));a.pad(card,12,12);l.addView(card);a.space(l,9);
            card.addView(portrait(i, i==first?76:54));a.gap(card,14);
            LinearLayout details=a.box(false);card.addView(details,a.weight());
            LinearLayout eyebrow=a.box(true);details.addView(eyebrow);
            int color=yt?(a.dark?0xffff6076:red):(a.dark?0xffbc91ff:purple);
            eyebrow.addView(symbol(yt?R.drawable.brand_youtube:R.drawable.brand_twitch,color,14));a.gap(eyebrow,6);
            eyebrow.addView(a.text(yt?"YOUTUBE":k==0?"OFFICIAL":"TWITCH",11,680,color));
            a.space(details,5);details.addView(a.text(names[k],k==first?21:17,720,a.c.ink));
            if(!yt){a.gap(card,6);card.addView(a.title("0"+(k+1),28,color));}
            else card.addView(a.icon(OPEN,a.c.muted,19));
        }
        if(!yt)a.row(l,ACTIVITY,"Current rankings","30-day watch time · TwitchMetrics",OPEN,()->a.open("https://www.twitchmetrics.net/channels/viewership?game=THE+FINALS"));
    }
    void creators(){
        LinearLayout grid=a.box(false);a.body.addView(a.segments(new String[]{"Twitch","YouTube"},channel,k->{channel=k;gallery(grid);Motion.enter(grid,a.d(8));}));
        a.space(a.body,12);a.body.addView(grid);gallery(grid);
    }
    void social(){
        FrameLayout hero=a.banner("Official","News & patch notes  ↗",false);hero.setOnClickListener(v->a.open("https://www.reachthefinals.com/"));
        a.body.addView(hero,a.lp(W,a.d(108)));a.heading("Follow THE FINALS");
        String[] brands={"Discord","YouTube","Twitch","X","Instagram","TikTok"};
        String[] accounts={"Join the server","@reachthefinals","@thefinals","@reachthefinals","@reachthefinals","@reachthefinals"};
        int[] draws={R.drawable.discord,R.drawable.brand_youtube,R.drawable.brand_twitch,R.drawable.brand_x,R.drawable.brand_instagram,R.drawable.brand_tiktok};
        int[] colors={0xff5865f2,0xffff0033,0xff9146ff,0xff000000,0xffd62976,0xff060606};
        String[] urls={"discord.gg/thefinals","www.youtube.com/@reachthefinals","www.twitch.tv/thefinals","x.com/reachthefinals","www.instagram.com/reachthefinals","www.tiktok.com/@reachthefinals"};
        for(int i=0;i<brands.length;i+=2){
            LinearLayout row=a.box(true);a.body.addView(row);row.setBaselineAligned(false);
            for(int j=i;j<i+2;j++){
                int k=j;if(j!=i)a.gap(row,10);
                LinearLayout tile=a.box(false);a.touch(tile,a.c.surface,15,a.c.border,()->a.open("https://"+urls[k]));
                a.pad(tile,13,14);row.addView(tile,a.weight());
                LinearLayout top=a.box(true);tile.addView(top);
                ImageView mark=symbol(draws[k],Color.WHITE,44);a.pad(mark,10,10);
                if(k==4){GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.BL_TR,new int[]{0xffffb43e,0xffde1e65,0xff743cdb});grad.setCornerRadius(a.d(12));mark.setBackground(grad);}
                else mark.setBackground(a.shape(colors[k],12,0));
                top.addView(mark);top.addView(new Space(a),a.weight());top.addView(a.icon(OPEN,a.c.muted,17));a.space(tile,12);
                tile.addView(a.text(brands[k],18,670,a.c.ink));a.space(tile,4);
                TextView account=a.text(accounts[k],12,490,a.c.muted);account.setMaxLines(1);account.setAutoSizeTextTypeUniformWithConfiguration(8,13,1,2);tile.addView(account,a.lp(W,a.d(20)));
            }
            a.space(a.body,10);
        }
    }
}

package com.wrakeeb.tftrack;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Roster.*;

/** Dedicated image composition. The same bitmap goes to preview and Android sharing. */
final class Pass {
    final MainActivity a;
    final Player p;
    final boolean night;
    boolean[] show;
    final int white=0xfffffafa,muted=0xffbbb6c1,hot=0xffff536e,ground=0xff17151b;
    Pass(MainActivity a,Player p,boolean night){this.a=a;this.p=p;this.night=night;}
    TextView small(String text,int color){
        TextView t=a.text(text,10,720,color);t.setLetterSpacing(.10f);return t;
    }
    TextView fit(String text,int size,int color){
        TextView t=a.title(text,size,color);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setAutoSizeTextTypeUniformWithConfiguration(12,size,1,2);return t;
    }
    View hero(){
        FrameLayout hero=new FrameLayout(a);
        hero.setBackgroundColor(night?0xff22202b:0xffcf1636);
        ImageView art=new ImageView(a);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setImageResource(R.drawable.stage);art.setAlpha(night?.15f:.72f);
        hero.addView(art,new FrameLayout.LayoutParams(W,W));
        View stripes=new View(a){
            protected void onDraw(Canvas canvas){
                Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);canvas.skew(-.29f,0);brush.setColor(night?0xffc1183e:0x40ffdcda);
                int left=getWidth()-a.d(117);canvas.drawRect(left,0,left+a.d(71),getHeight(),brush);
                for(int i=1;i<=3;i++)canvas.drawRect(left-i*a.d(11),0,left-i*a.d(11)+a.d(5),getHeight(),brush);
            }
        };hero.addView(stripes,new FrameLayout.LayoutParams(W,W));
        ImageView pose=new ImageView(a);pose.setImageResource(night?R.drawable.runner:R.drawable.champion);pose.setScaleType(ImageView.ScaleType.FIT_START);
        FrameLayout.LayoutParams loc=new FrameLayout.LayoutParams(a.d(night?237:191),a.d(224),Gravity.END|Gravity.TOP);loc.rightMargin=a.d(night?-34:-22);loc.topMargin=a.d(4);hero.addView(pose,loc);
        View fade=new View(a);fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{night?0xff1a171e:0xffb40b2b,night?0xbd18151a:0x99b40b2b,0,0}));
        hero.addView(fade,new FrameLayout.LayoutParams(W,W));
        LinearLayout identity=a.box(false);identity.setPadding(a.d(18),a.d(17),0,0);
        LinearLayout logo=a.box(true);ImageView mark=new ImageView(a);mark.setImageResource(R.drawable.mark);
        logo.addView(mark,a.lp(a.d(29),a.d(29)));a.gap(logo,7);logo.addView(a.title("TF TRACK",19,white));identity.addView(logo);
        a.space(identity,23);identity.addView(small("CONTESTANT   /   PROFILE",0xffffd4db));
        String name=p.tag();int sep=name.lastIndexOf('#');
        identity.addView(fit(sep>0?name.substring(0,sep):name,40,white),a.lp(W,a.d(53)));
        if(sep>0)identity.addView(fit(name.substring(sep),21,white),a.lp(W,a.d(25)));
        hero.addView(identity,new FrameLayout.LayoutParams(a.d(224),W));return hero;
    }
    void metric(LinearLayout row,String label,String value){
        LinearLayout col=a.box(false);col.setGravity(Gravity.CENTER);
        TextView title=fit(value,23,white);title.setGravity(Gravity.CENTER);col.addView(title,a.lp(W,a.d(30)));TextView caption=small(label,muted);caption.setGravity(Gravity.CENTER);col.addView(caption);row.addView(col,a.weight());
    }
    void attribute(LinearLayout box,String name,List<String> list,int index){
        if(list.isEmpty())return;
        LinearLayout line=a.box(!show[14]);a.pad(line,12,10);
        line.setBackground(a.shape(0xff24222a,8,0));
        MainActivity.Flow tags=a.new Flow();
        int tint=new int[]{0xff8defd4,0xff94c5ff,0xffdbb5ff,0xffffd27c,0xffffb4cb,0xffffb795,0xffe5cfff}[index];
        for(String item:list){TextView label=a.text(item,13,650,tint);a.pad(label,9,5);label.setBackground(a.shape(Motion.blend(ground,tint,.12f),6,0));tags.addView(label);}
        TextView caption=fit(name,16,tint);
        line.addView(caption,a.lp(show[14]?W:a.d(92),a.d(23)));
        if(show[14]){a.space(line,5);line.addView(tags);}else line.addView(tags,a.weight());
        box.addView(line);a.space(box,6);
    }
    LinearLayout layout(boolean[] flags){
        show=flags;boolean notes=flags[0],discord=flags[1];
        LinearLayout out=a.box(false);out.setBackgroundColor(ground);out.addView(hero(),a.lp(W,a.d(174)));
        LinearLayout stats=a.box(true);stats.setBackgroundColor(0xff2b2730);a.pad(stats,12,12);
        String rank=p.tags(6).isEmpty()?"—":p.tags(6).get(0);int medal=a.badge(rank);
        if(show[3]&&medal!=0){ImageView badge=new ImageView(a);badge.setImageResource(medal);stats.addView(badge,a.lp(a.d(44),a.d(44)));}
        if(show[3])metric(stats,"LEAGUE",rank);if(show[4])metric(stats,"SCORE",p.get("points").isEmpty()?"—":a.points(p.get("points")));if(show[5])metric(stats,"GAMES",a.points(""+p.games()));if(stats.getChildCount()>0)out.addView(stats);
        LinearLayout content=a.box(false);a.pad(content,18,14);out.addView(content);
        if(discord&&(!p.get("display").isEmpty()||!p.get("user").isEmpty())){
            LinearLayout contact=a.box(true);contact.setBackground(a.shape(0xff302d49,9,0));a.pad(contact,11,10);content.addView(contact);
            if(show[13]&&a.face(p)!=null)contact.addView(a.avatar(p,34),a.lp(a.d(34),a.d(34)));
            else contact.addView(a.icon(Glyph.Mark.DISCORD,0xffa5afff,23));a.gap(contact,10);
            String alias=p.get("display"),handle=p.get("user");
            contact.addView(a.text(alias+(handle.isEmpty()?"":(alias.isEmpty()?"":"   /   ")+"@"+handle),14,620,white),a.weight());a.space(content,12);
        }
        for(int i=0;i<7;i++)if(i==6?show[3]&&p.tags(6).size()>1:show[i+6])attribute(content,GROUPS[i],p.tags(i),i);
        if(show[12])for(String key:p.extras())attribute(content,key.substring(6),Arrays.asList(p.get(key).split(SEP)),2);
        if(notes&&!p.get("notes").isEmpty()){a.space(content,12);content.addView(small("NOTES",hot));a.space(content,4);content.addView(a.text(p.get("notes"),14,460,white));}
        a.space(content,16);LinearLayout foot=a.box(true);content.addView(foot);
        foot.addView(small("THE FINALS    /    "+java.time.LocalDate.now(),muted),a.weight());foot.addView(a.title("///",20,hot));
        return out;
    }
}

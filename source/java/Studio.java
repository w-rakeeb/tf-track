package com.wrakeeb.tftrack;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.util.*;
import org.json.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Roster.*;

import android.graphics.*;
import android.text.*;

/** Preview and export share a single 1080px drawing surface. No roster notes are imported. */
final class Studio {
    final Hub h;
    final MainActivity a;
    final String[] labels={"Embark ID","Club name","Contestant","League","Signature line","Placement","Score","Platforms"};
    boolean hasDraft(){for(int i=0;i<labels.length;i++)if(!a.prefs.getString("art"+i,"").isEmpty())return true;return false;}
    int year(){return a.prefs.getInt("studioYear",Stats.CURRENT);}
    String mode(){return a.prefs.getString("studioMode","");}
    String caption(){return (year()==0?"Events":"Season "+year())+"   /   "+Stats.title(mode());}
    void importRow(JSONObject row,int year,String mode){
        String tag=Stats.value(row,"clubTag"),club=Stats.value(row,"officialClubName");
        String[] fields={Stats.value(row,"name"),(tag.isEmpty()?"":"["+tag+"] ")+club,"",Stats.value(row,"league"),"","#"+row.optInt("rank"),Stats.metric(row,false),Directory.identity(row)};
        android.content.SharedPreferences.Editor pref=a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode);
        for(int i=0;i<fields.length;i++)pref.putString("art"+i,fields[i]).putBoolean("print"+i,i!=7);
        pref.apply();h.visit(Hub.CARD);
    }
    void change(int year,String mode){
        if(year==year()&&mode.equals(mode()))return;
        a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode).remove("art3").remove("art5").remove("art6").apply();h.redraw();
    }
    static final int[] colors={0xffce1035,0xffed9c0b,0xff236acd,0xff7841cc,0xff017b68,0xff383341};
    Studio(Hub h){this.h=h;a=h.a;}
    void render(){
        String[] data=new String[labels.length];
        for(int i=0;i<data.length;i++)data[i]=a.prefs.getString("art"+i,i==0?h.me():"");
        int[] style={a.prefs.getInt("pose",0),a.prefs.getInt("paint",0)};
        Poster preview=new Poster(data,style);a.body.addView(preview,a.lp(W,H));a.space(a.body,12);
        LinearLayout controls=a.box(true);a.body.addView(controls);
        controls.addView(h.directory.selector(style[0]==0?"Champion":"Runner",()->a.choice("Artwork",new String[]{"Champion","Runner"},style[0],i->{
            a.prefs.edit().putInt("pose",i).apply();h.redraw();
        })),a.weight());a.gap(controls,6);
        for(int i=0;i<colors.length;i++){
            int k=i;TextView v=a.center(k==style[1]?"✓":"",15,750,Color.WHITE);v.setContentDescription(new String[]{"Arena","Gold","Blue","Violet","Teal","Graphite"}[i]);
            a.touch(v,colors[i],14,0,()->{
                ((TextView)controls.getChildAt(style[1]+2)).setText("");style[1]=k;v.setText("✓");Motion.pulse(v);
                a.prefs.edit().putInt("paint",k).apply();preview.invalidate();
            });LinearLayout.LayoutParams lp=a.lp(a.d(a.getResources().getConfiguration().screenWidthDp<350?21:27),a.d(30));lp.setMargins(a.d(2),0,a.d(2),0);controls.addView(v,lp);
        }
        a.space(a.body,10);LinearLayout modes=a.box(true);a.body.addView(modes);
        modes.addView(h.directory.selector(Stats.seasons[Stats.CURRENT-year()],()->a.choice("Season",Stats.seasons,Stats.CURRENT-year(),i->{
            int y=Stats.CURRENT-i;change(y,Arrays.asList(Stats.boards[y]).contains(mode())?mode():Stats.boards[y][0]);
        })),a.weight());a.gap(modes,8);
        String[] ids=Stats.boards[year()],titles=new String[ids.length];for(int i=0;i<ids.length;i++)titles[i]=Stats.title(ids[i]);
        modes.addView(h.directory.selector(Stats.title(mode()),()->a.choice("Mode",titles,Arrays.asList(ids).indexOf(mode()),i->change(year(),ids[i]))),a.weight());
        a.space(a.body,10);
        a.body.addView(a.button("Share PNG",SHARE,true,()->{
            if(!Explorer.exact(data[0])){field(0,data,preview);a.message("Enter a complete Embark ID");return;}
            Bitmap image=Bitmap.createBitmap(1080,660,Bitmap.Config.ARGB_8888);preview.paint(new Canvas(image));a.sendImage(image);
        }));
        a.heading("Card details");
        LinearLayout fields=a.card(a.body);
        for(int i:new int[]{0,1,2,3,5,6,4,7}){
            int k=i;if(i>0)a.rule(fields);
            LinearLayout line=a.row(fields,null,labels[i],data[i].isEmpty()?(i==0?"Name#0000":"Add "+labels[i].toLowerCase(Locale.ROOT)):data[i],EDIT,()->field(k,data,preview));
            if(i>0){
                CheckBox box=new CheckBox(a);box.setContentDescription("Show "+labels[i]);box.setChecked(preview.show(i));
                box.setButtonTintList(android.content.res.ColorStateList.valueOf(a.c.signal));
                box.setOnCheckedChangeListener((v,on)->{a.prefs.edit().putBoolean("print"+k,on).apply();preview.invalidate();});line.addView(box);
            }
        }
        a.description(a.body,"Choose a row to edit. Check the details to include. Changing boards clears placement, league and score.");
    }
    void field(int k,String[] data,Poster preview){
        LinearLayout l=a.panel(labels[k]);EditText e=h.entry(l,k==0?"Name#0000":labels[k],data[k],k==7?200:k==0?90:k==4?55:32);
        if(k==0||k==2||k==3){
            a.space(l,10);MainActivity.Flow flow=a.new Flow();l.addView(flow);
            for(String value:k==0?new String[]{h.me()}:PRESETS[k==2?3:6])if(!value.isEmpty())flow.addView(a.chip(value,false,()->e.setText(value)));
        }
        a.space(l,12);l.addView(a.button("Apply",CHECK,true,()->{
            if(k==0&&!Explorer.exact(a.value(e))){e.setError("Use Name#0000");return;}
            a.prefs.edit().putString("art"+k,a.value(e)).putBoolean("print"+k,true).apply();a.close();a.render(true);
        }));a.show();
    }
    final class Poster extends View {
        final String[] values;final int[] style;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final Bitmap[] art=new Bitmap[2];
        Poster(String[] v,int[] s){super(a);values=v;style=s;setBackground(a.shape(0xff19171d,15,0));setClipToOutline(true);setWillNotDraw(false);
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;
            art[0]=BitmapFactory.decodeResource(getResources(),R.drawable.champion,opts);art[1]=BitmapFactory.decodeResource(getResources(),R.drawable.runner,opts);}
        @Override protected void onMeasure(int w,int h){int x=MeasureSpec.getSize(w);setMeasuredDimension(x,x*660/1080);}
        @Override protected void onDraw(Canvas canvas){canvas.save();canvas.scale(getWidth()/1080f,getWidth()/1080f);paint(canvas);canvas.restore();}
        void line(Canvas c,String text,float x,float y,float size,float width,int color,boolean display){
            pen.setTypeface(display?a.arena:a.weighted(a.family,670));pen.setColor(color);pen.setTextSize(size);
            float span=pen.measureText(text);if(span>width)pen.setTextSize(Math.max(22,size*width/span));
            if(pen.measureText(text)>width)text=TextUtils.ellipsize(text,new TextPaint(pen),width,TextUtils.TruncateAt.END).toString();
            c.drawText(text,x,y,pen);
        }
        boolean show(int index){return index==0||a.prefs.getBoolean("print"+index,index!=7);}
        String val(int i){return show(i)?values[i]:"";}
        void paint(Canvas c){
            int hue=colors[style[1]];c.drawColor(0xff17151a);
            c.save();c.skew(-.29f,0);pen.setColor(hue);c.drawRect(614,0,1400,660,pen);c.drawRect(585,0,596,660,pen);
            pen.setColor(0x21ffffff);for(int i=0;i<8;i++)c.drawRect(970+i*26,0,981+i*26,660,pen);c.restore();
            Bitmap figure=art[style[0]];int width=style[0]==0?670:805;
            pen.setColor(Color.WHITE);c.drawBitmap(figure,null,new Rect(style[0]==0?493:369,18,(style[0]==0?493:369)+width,18+width*figure.getHeight()/figure.getWidth()),pen);
            pen.setShader(new LinearGradient(260,0,790,0,0xdd17151a,0,Shader.TileMode.CLAMP));c.drawRect(0,0,1080,660,pen);pen.setShader(null);
            pen.setColor(0xf217151a);c.drawRect(0,423,1080,660,pen);
            line(c,caption().toUpperCase(Locale.ROOT),52,77,32,665,0xffe8dce3,false);
            line(c,val(1).toUpperCase(Locale.ROOT),52,195,39,465,0xffeee4eb,true);
            String name=values[0].isEmpty()?"CONTESTANT":values[0];int hash=name.lastIndexOf('#');
            line(c,(hash>0?name.substring(0,hash):name).toUpperCase(Locale.ROOT),46,318,112,570,Color.WHITE,true);
            if(hash>0)line(c,name.substring(hash),55,378,42,440,0xffeee4eb,false);
            String[] titles={"Place","League","Score","Contestant"};int n=0;
            for(int i:new int[]{5,3,6,2})if(!val(i).isEmpty())n++;
            int j=0,k=0;
            for(int i:new int[]{5,3,6,2}){
                if(!val(i).isEmpty()){
                    float w=975f/n,x=52+w*j++;
                    line(c,titles[k].toUpperCase(Locale.ROOT),x,474,24,w-16,0xffc1bac9,false);
                    line(c,val(i).toUpperCase(Locale.ROOT),x,539,57,w-22,Color.WHITE,true);
                }k++;
            }
            line(c,val(7),52,583,24,970,0xffb6b5cb,false);
            line(c,val(4),52,632,32,734,Color.WHITE,false);
            line(c,"TF TRACK   ///",835,632,31,198,0xffff607c,true);
        }
    }
}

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
    final String[] labels={"Display name or Embark ID","Club or team","Build or role","League or achievement","Signature line"};
    static final int[] colors={0xffce1035,0xffed9c0b,0xff236acd,0xff7841cc,0xff017b68,0xff383341};
    Studio(Hub h){this.h=h;a=h.a;}
    void render(){
        String[] data=new String[labels.length];
        for(int i=0;i<data.length;i++)data[i]=a.prefs.getString("art"+i,i==0?h.me():"");
        int[] style={a.prefs.getInt("pose",0),a.prefs.getInt("paint",0)};
        Poster preview=new Poster(data,style);a.body.addView(preview,a.lp(W,H));a.space(a.body,12);
        a.body.addView(a.segments(new String[]{"Champion","Runner"},style[0],i->{style[0]=i;a.prefs.edit().putInt("pose",i).apply();preview.invalidate();Motion.enter(preview,a.d(8));}));
        a.space(a.body,10);LinearLayout swatches=a.box(true);a.body.addView(swatches);
        for(int i=0;i<colors.length;i++){
            int k=i;TextView v=a.center(k==style[1]?"✓":"",19,750,Color.WHITE);v.setContentDescription(new String[]{"Arena","Gold","Blue","Violet","Teal","Graphite"}[i]);
            a.touch(v,colors[i],11,0,()->{
                ((TextView)swatches.getChildAt(style[1])).setText("");style[1]=k;v.setText("✓");Motion.pulse(v);
                a.prefs.edit().putInt("paint",k).apply();preview.invalidate();
            });LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,a.d(42),1);lp.setMargins(a.d(3),0,a.d(3),0);swatches.addView(v,lp);
        }
        a.heading("Card details");
        LinearLayout fields=a.card(a.body);EditText[] entries=new EditText[labels.length];
        for(int i=0;i<data.length;i++){
            int k=i;if(i>0)a.rule(fields);
            EditText e=a.input(labels[i],data[i],InputType.TYPE_CLASS_TEXT,k==0?90:k==4?55:28);e.setContentDescription(labels[i]);e.setSingleLine();fields.addView(e);entries[i]=e;
            e.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int i,int n,int m){}
                public void onTextChanged(CharSequence s,int i,int n,int m){}
                public void afterTextChanged(Editable s){data[k]=s.toString().trim();a.prefs.edit().putString("art"+k,data[k]).apply();preview.invalidate();}
            });
        }
        MainActivity.Flow flow=a.new Flow();a.body.addView(flow);
        if(!h.me().isEmpty())flow.addView(a.chip("My ID",false,()->entries[0].setText(h.me())));
        for(String build:PRESETS[3])flow.addView(a.chip(build,false,()->entries[2].setText(build)));
        flow.addView(a.chip("League",false,()->a.choice("League",PRESETS[6],-1,i->entries[3].setText(PRESETS[6][i]))));
        a.description(a.body,"Draft saved here. Clear any field to leave it off the image.");
        a.body.addView(a.button("Share PNG",SHARE,true,()->{
            if(data[0].isEmpty()){entries[0].setError("Add a display name or nickname");return;}
            Bitmap image=Bitmap.createBitmap(1080,660,Bitmap.Config.ARGB_8888);preview.paint(new Canvas(image));a.sendImage(image);
        }));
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
        void paint(Canvas c){
            int hue=colors[style[1]];c.drawColor(0xff17151a);
            c.save();c.skew(-.29f,0);pen.setColor(hue);c.drawRect(614,0,1400,660,pen);c.drawRect(585,0,596,660,pen);
            pen.setColor(0x21ffffff);for(int i=0;i<8;i++)c.drawRect(970+i*26,0,981+i*26,660,pen);c.restore();
            Bitmap figure=art[style[0]];int width=style[0]==0?670:805;
            pen.setColor(Color.WHITE);c.drawBitmap(figure,null,new Rect(style[0]==0?493:369,18,(style[0]==0?493:369)+width,18+width*figure.getHeight()/figure.getWidth()),pen);
            pen.setShader(new LinearGradient(260,0,790,0,0xdd17151a,0,Shader.TileMode.CLAMP));c.drawRect(0,0,1080,660,pen);pen.setShader(null);
            pen.setColor(0xf217151a);c.drawRect(0,552,1080,660,pen);
            line(c,"TF TRACK   /   THE FINALS",52,77,29,520,0xffe8dce3,false);
            line(c,values[1].toUpperCase(Locale.ROOT),52,195,39,465,0xffeee4eb,true);
            String name=values[0].isEmpty()?"CONTESTANT":values[0];int hash=name.lastIndexOf('#');
            line(c,(hash>0?name.substring(0,hash):name).toUpperCase(Locale.ROOT),46,318,112,570,Color.WHITE,true);
            if(hash>0)line(c,name.substring(hash),55,378,42,440,0xffeee4eb,false);
            String sub=values[2]+(!values[2].isEmpty()&&!values[3].isEmpty()?"   /   ":"")+values[3];
            line(c,sub,52,490,42,510,Color.WHITE,false);
            line(c,values[4],52,620,35,885,Color.WHITE,false);
            c.save();c.skew(-.3f,0);pen.setColor(hue);for(int i=0;i<3;i++)c.drawRect(1140+i*26,584,1156+i*26,632,pen);c.restore();
        }
    }
}

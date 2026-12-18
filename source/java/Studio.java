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
    static final class Sample {
        JSONObject row;
        long fetched=android.os.SystemClock.elapsedRealtime();
        Sample(JSONObject row){this.row=row;}
        boolean fresh(){return android.os.SystemClock.elapsedRealtime()-fetched<600000;}
    }
    final android.util.LruCache<String,Sample> recent=new android.util.LruCache<>(60);
    String key(String id,int season,String board){return season+"/"+board+"/"+id.toLowerCase(Locale.ROOT);}
    String currentId(){return a.prefs.getString("art0",h.me());}
    int generation;
    boolean force;
    void importRow(JSONObject row,int year,String mode){
        String id=Stats.value(row,"name");
        a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode).putString("art0",id).remove("art2").remove("art4").apply();
        recent.put(key(id,year,mode),new Sample(row));h.visit(Hub.CARD);
    }
    void change(int year,String mode){
        if(year==year()&&mode.equals(mode()))return;
        a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode).apply();h.redraw();
    }
    static String[] details(JSONObject row,String mode){
        String tag=Stats.value(row,"clubTag"),club=Stats.value(row,"officialClubName");
        return new String[]{Stats.value(row,"name"),((tag.isEmpty()?"":"["+tag+"] ")+club).trim(),"",mode.isEmpty()?Stats.value(row,"league"):"","",
                "#"+Stats.number(row.optInt("rank")),Stats.metric(row,false),Directory.identity(row)};
    }
    void lookup(String id,int year,String board,int ticket,boolean refresh,Runnable complete){
        String k=key(id,year,board);
        Explorer.pool.execute(()->{
            if(ticket!=generation)return;
            Sample sample=null;
            try{
                Ladder.Page p=Ladder.players(a.getCacheDir(),year,board,id,1,true,refresh);
                if(!p.capped||!p.players.isEmpty())sample=new Sample(p.players.isEmpty()?null:p.players.get(0));
            }catch(Exception ignored){}
            Sample out=sample;
            a.main.post(()->{
                if(ticket!=generation||a.isDestroyed()||a.page!=9||h.screen!=Hub.CARD)return;
                if(out!=null)recent.put(k,out);complete.run();
            });
        });
    }
    void render(){
        int ticket=++generation,year=year();String id=currentId(),board=mode();boolean refresh=force;force=false;
        LinearLayout who=a.card(a.body);
        LinearLayout line=a.row(who,PERSON,id.isEmpty()?"Enter Embark ID":id,id.isEmpty()?"Name#0000":caption(),EDIT,()->field(0,id));
        if(!id.isEmpty())line.addView(a.tool(REFRESH,"Refresh board",()->{force=true;h.redraw();}));
        a.space(a.body,9);
        LinearLayout panel=a.box(false);a.body.addView(panel);
        if(!Explorer.exact(id)){draw(panel,id,null,false);return;}
        String k=key(id,year,board);Sample hit=recent.get(k);
        if(!refresh&&hit!=null&&hit.fresh()){draw(panel,id,hit.row,false);return;}
        a.description(panel,"Checking "+caption()+"…");panel.addView(new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal));
        recent.remove(k);
        lookup(id,year,board,ticket,refresh,()->{
            Sample result=recent.get(k);panel.removeAllViews();draw(panel,id,result==null?null:result.row,result==null);
        });
    }
    void otherModes(LinearLayout panel,String id){
        int ticket=generation,year=year();
        TextView status=a.text("Looking for other boards…",13,560,a.c.muted);panel.addView(status);
        MainActivity.Flow found=a.new Flow();panel.addView(found);
        int[] left={Stats.boards[year].length-1},missed={0};
        for(String board:Stats.boards[year]){
            if(board.equals(mode()))continue;
            String k=key(id,year,board);
            Runnable render=()->{
                Sample s=recent.get(k);
                if(s==null)missed[0]++;
                else if(s.row!=null)found.addView(a.chip(Stats.title(board)+"  #"+Stats.number(s.row.optLong("rank")),false,()->change(year,board)));
                if(--left[0]==0)status.setText((found.getChildCount()==0?"No other results":"Available boards")+(missed[0]>0?"  ·  "+missed[0]+" unavailable":""));
            };
            Sample hit=recent.get(k);if(hit!=null&&hit.fresh())render.run();else{recent.remove(k);lookup(id,year,board,ticket,false,render);}
        }
        a.space(panel,9);
    }
    static final int[] colors={0xffce1035,0xffed9c0b,0xff236acd,0xff7841cc,0xff017b68,0xff383341};
    Studio(Hub h){this.h=h;a=h.a;}
    void draw(LinearLayout panel,String id,JSONObject record,boolean failed){
        String[] data=record==null?new String[]{id,"","","","","","",""}:details(record,mode());
        data[2]=a.prefs.getString("art2","");data[4]=a.prefs.getString("art4","");
        int[] style={a.prefs.getInt("pose",0),a.prefs.getInt("paint",0)};
        Poster preview=new Poster(data,style);panel.addView(preview,a.lp(W,H));a.space(panel,12);
        LinearLayout controls=a.box(true);panel.addView(controls);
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
        a.space(panel,10);LinearLayout modes=a.box(true);panel.addView(modes);
        modes.addView(h.directory.selector(Stats.seasons[Stats.CURRENT-year()],()->a.choice("Season",Stats.seasons,Stats.CURRENT-year(),i->{
            int y=Stats.CURRENT-i;change(y,Arrays.asList(Stats.boards[y]).contains(mode())?mode():Stats.boards[y][0]);
        })),a.weight());a.gap(modes,8);
        String[] ids=Stats.boards[year()],titles=new String[ids.length];for(int i=0;i<ids.length;i++)titles[i]=Stats.title(ids[i]);
        modes.addView(h.directory.selector(Stats.title(mode()),()->a.choice("Mode",titles,Arrays.asList(ids).indexOf(mode()),i->change(year(),ids[i]))),a.weight());
        a.space(panel,10);
        if(record==null){
            if(failed)a.description(panel,"Couldn’t check this board. Tap refresh to retry.");
            else if(Explorer.exact(id)){
                a.description(panel,"No published "+Stats.title(mode())+" entry for this ID.");
                if(Stats.boards[year()].length>1)otherModes(panel,id);
            }else a.description(panel,"Enter a full ID to load published stats and enable export.");
            return;
        }
        LinearLayout actions=a.box(true);panel.addView(actions);
        actions.addView(a.button("Save PNG",null,false,()->export(preview,false)),a.weight());a.gap(actions,8);
        actions.addView(a.button("Share",SHARE,true,()->export(preview,true)),a.weight());
        a.description(panel,"From the leaderboard   /   Show on card");
        LinearLayout fields=a.card(panel);
        for(int i:new int[]{1,3,5,6,7}){
            int k=i;if(data[i].isEmpty())continue;
            if(fields.getChildCount()>0)a.rule(fields);
            CheckBox box=new CheckBox(a);box.setContentDescription("Show "+labels[i]);box.setChecked(preview.show(i));
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(a.c.signal));
            box.setOnCheckedChangeListener((v,on)->{a.prefs.edit().putBoolean("print"+k,on).apply();preview.invalidate();});
            LinearLayout line=a.box(true);fields.addView(line);a.pad(line,12,3);
            line.addView(a.text(labels[i],13,530,a.c.muted),a.lp(a.d(83),H));
            line.addView(a.text(data[i],14,670,a.c.ink),a.weight());line.addView(box);line.setOnClickListener(v->box.toggle());
        }
        a.description(panel,"Your details   /   Editable");
        LinearLayout custom=a.card(panel);
        for(int k:new int[]{2,4})a.row(custom,null,labels[k],data[k].isEmpty()?"Optional":data[k],EDIT,()->field(k,data[k]));
    }
    void field(int k,String seed){
        LinearLayout l=a.panel(labels[k]);EditText e=h.entry(l,k==0?"Name#0000":labels[k],seed,k==0?90:k==4?55:32);
        if(k==0||k==2){
            a.space(l,10);MainActivity.Flow flow=a.new Flow();l.addView(flow);
            for(String value:k==0?new String[]{h.me()}:PRESETS[3])if(!value.isEmpty())flow.addView(a.chip(value,false,()->e.setText(value)));
        }
        a.space(l,12);l.addView(a.button(k==0?"Find player":"Apply",CHECK,true,()->{
            String value=a.value(e);if(k==0&&!Explorer.exact(value)){e.setError("Use Name#0000");return;}
            android.content.SharedPreferences.Editor prefs=a.prefs.edit();
            if(k==0&&!value.equalsIgnoreCase(seed))prefs.remove("art4").remove("art2");
            prefs.putString("art"+k,value).putBoolean("print"+k,true).apply();a.close();h.redraw();
        }));a.show();
    }
    Bitmap pending;
    void export(Poster preview,boolean share){
        Sample sample=recent.get(key(currentId(),year(),mode()));
        if(sample==null||!sample.fresh()){a.message("Refreshing. Review the updated card before export.");h.redraw();return;}
        Bitmap image=Bitmap.createBitmap(1080,660,Bitmap.Config.ARGB_8888);preview.paint(new Canvas(image));
        if(share){a.sendImage(image);return;}
        pending=image;
        try{
            a.startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .setType("image/png").addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .putExtra(android.content.Intent.EXTRA_TITLE,"TF-TRACK-S"+year()+"-"+Stats.title(mode())+".png"),17);
        }catch(Exception e){pending=null;a.message("No file picker available");}
    }
    void saveTo(android.net.Uri uri){
        Bitmap image=pending;pending=null;
        if(image==null){a.message("Reopen your card and save again");return;}
        new Thread(()->{
            try(java.io.OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null||!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException();
            }catch(Exception ex){a.main.post(()->a.message("Couldn’t save card"));return;}
            a.main.post(()->a.message("PNG saved"));
        }).start();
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
            if(!val(1).isEmpty())line(c,"CLUB   "+val(1).toUpperCase(Locale.ROOT),52,195,37,525,0xffeee4eb,true);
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
                    int badge=i==3?a.badge(val(i).split(" ")[0]):0;
                    if(badge!=0){
                        android.graphics.drawable.Drawable medal=a.getDrawable(badge);
                        medal.setBounds((int)x,487,(int)x+58,545);medal.draw(c);
                    }
                    int offset=badge!=0?64:0;
                    line(c,val(i).toUpperCase(Locale.ROOT),x+offset,539,57,w-20-offset,Color.WHITE,true);
                }k++;
            }
            line(c,val(7),52,583,24,970,0xffb6b5cb,false);
            line(c,val(4),52,632,32,734,Color.WHITE,false);
            line(c,"TF TRACK   ///",835,632,31,198,0xffff607c,true);
        }
    }
}

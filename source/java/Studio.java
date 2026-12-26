package com.wrakeeb.tftrack;

import android.view.*;
import android.widget.*;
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
    final String[] labels={"Embark ID","Club name","Contestant","League","Signature line","Placement","Score","Platforms","Sponsor"};
    boolean hasDraft(){
        for(int index:new int[]{0,2,4})if(!a.prefs.getString("art"+index,"").isEmpty())return true;
        for(int index:new int[]{1,3,5,6,8})if(!manualValue(index).isEmpty())return true;
        return false;
    }
    static boolean supportsCustom(String board){return board.isEmpty()||"sponsor".equals(board);}
    boolean custom(){return supportsCustom(mode())&&a.prefs.getBoolean("studioCustom",true);}
    static String[] manualDetails(String id,String mode,String club,String league,String position,String score,String sponsor){
        if(!supportsCustom(mode))throw new IllegalArgumentException("Unsupported card");
        return new String[]{id,club,"",mode.isEmpty()?league:"","",
            position.isEmpty()?"":"#"+Stats.number(Long.parseLong(position)),
            score.isEmpty()?"":Stats.number(Long.parseLong(score))+(mode.isEmpty()?" RS":" fans"),
            "",mode.equals("sponsor")?sponsor:""};
    }
    String localKey(String id){return "customCard."+year()+"."+mode()+"."+id.toLowerCase(Locale.ROOT)+".";}
    String manualValue(int index){return a.prefs.getString(localKey(currentId())+index,"");}
    String visibilityKey(int index){return (custom()?"customPrint":"print")+index;}
    void switchSource(boolean manual){
        String board=mode();int y=year();
        if(manual&&!supportsCustom(board)){board="";if(y<1)y=Stats.CURRENT;}
        a.prefs.edit().putBoolean("studioCustom",manual).putString("studioMode",board).putInt("studioYear",y).apply();
        a.render(true);
    }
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
        a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode).putString("art0",id).putBoolean("studioCustom",false).remove("art2").remove("art4").apply();
        recent.put(key(id,year,mode),new Sample(row));h.visit(Hub.CARD);
    }
    void change(int year,String mode){
        if(year==year()&&mode.equals(mode()))return;
        a.prefs.edit().putInt("studioYear",year).putString("studioMode",mode).apply();h.redraw();
    }
    static String[] details(JSONObject row,String mode){
        String tag=Stats.value(row,"clubTag"),club=Stats.value(row,"officialClubName");
        return new String[]{Stats.value(row,"name"),((tag.isEmpty()?"":"["+tag+"] ")+club).trim(),"",mode.isEmpty()?Stats.value(row,"league"):"","",
                "#"+Stats.number(row.optInt("rank")),Stats.metric(row,false),Directory.identity(row),mode.equals("sponsor")?Stats.value(row,"sponsor"):""};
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
        boolean manual=custom();
        LinearLayout controls=a.box(false);a.body.addView(controls);
        controls.addView(a.segments(new String[]{"Custom","Leaderboard"},manual?0:1,index->switchSource(index==0)));
        a.space(controls,9);
        LinearLayout selectors=a.box(true);controls.addView(selectors);selectors.setBaselineAligned(false);
        int last=manual?(board.equals("sponsor")?4:1):0;
        String[] years=Arrays.copyOf(Stats.seasons,Stats.CURRENT-last+1);
        selectors.addView(h.directory.selector(Stats.seasons[Stats.CURRENT-year],()->a.choice("Season",years,Stats.CURRENT-year,i->{
            int y=Stats.CURRENT-i;change(y,Arrays.asList(Stats.boards[y]).contains(board)?board:Stats.boards[y][0]);
        })),a.weight());a.gap(selectors,8);
        String[] ids=manual?new String[]{"","sponsor"}:Stats.boards[year],titles=new String[ids.length];
        for(int i=0;i<ids.length;i++)titles[i]=Stats.title(ids[i]);
        selectors.addView(h.directory.selector(Stats.title(board),()->a.choice("Mode",titles,Arrays.asList(ids).indexOf(board),i->{
            String next=ids[i];change(manual&&next.equals("sponsor")&&year<4?Stats.CURRENT:year,next);
        })),a.weight());
        a.space(controls,9);LinearLayout who=a.card(controls);
        LinearLayout line=a.row(who,PERSON,id.isEmpty()?"Enter Embark ID":id,null,EDIT,()->field(0,id));
        if(!manual&&!id.isEmpty())line.addView(a.tool(REFRESH,"Refresh board",()->{force=true;h.redraw();}));
        a.space(a.body,10);
        LinearLayout panel=a.box(false);a.body.addView(panel);
        if(manual||!Explorer.exact(id)){draw(panel,id,null,false);return;}
        String k=key(id,year,board);Sample hit=recent.get(k);
        if(!refresh&&hit!=null&&hit.fresh()){draw(panel,id,hit.row,false);return;}
        a.description(panel,"Checking "+caption()+"…");panel.addView(new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal));
        recent.remove(k);
        lookup(id,year,board,ticket,refresh,()->{
            Sample result=recent.get(k);panel.removeAllViews();draw(panel,id,result==null?null:result.row,result==null);
        });
    }
    static final int[] colors={0xffce1035,0xffed9c0b,0xff236acd,0xff7841cc,0xff017b68,0xff383341};
    Studio(Hub h){this.h=h;a=h.a;}
    String label(int index){
        return index==6&&custom()?(mode().isEmpty()?"Rank score":"Fans"):labels[index];
    }
    void draw(LinearLayout panel,String id,JSONObject record,boolean failed){
        boolean manual=custom();
        String[] data=manual?manualDetails(id,mode(),manualValue(1),manualValue(3),manualValue(5),manualValue(6),manualValue(8)):
                record==null?new String[]{id,"","","","","","","",""}:details(record,mode());
        data[2]=a.prefs.getString("art2","");data[4]=a.prefs.getString("art4","");
        int[] style={a.prefs.getInt("pose",0),a.prefs.getInt("paint",0)};
        Poster preview=new Poster(data,style);panel.addView(preview,a.lp(W,H));a.space(panel,10);
        if(!manual&&record==null){
            if(failed)a.description(panel,"Couldn’t check this board. Refresh or use a custom card.");
            else if(Explorer.exact(id))a.description(panel,"No published "+Stats.title(mode())+" result for this ID.");
            else a.description(panel,"Enter a full Embark ID to load published results.");
            panel.addView(a.button("Make a custom card",EDIT,false,()->switchSource(true)));
            return;
        }
        if(Explorer.exact(id)){
            LinearLayout actions=a.box(true);panel.addView(actions);
            actions.addView(a.button("Save PNG",null,false,()->export(preview,false)),a.weight());a.gap(actions,8);
            actions.addView(a.button("Share",SHARE,true,()->export(preview,true)),a.weight());
        }else panel.addView(a.button("Add Embark ID to export",PERSON,true,()->field(0,id)));
        a.space(panel,11);
        LinearLayout design=a.card(panel);
        a.row(design,PALETTE,"Artwork",style[0]==0?"Champion":"Runner",CHEVRON,()->a.choice("Artwork",new String[]{"Champion","Runner"},style[0],i->{
            a.prefs.edit().putInt("pose",i).apply();a.render(true);
        }));
        LinearLayout swatches=a.box(true);a.pad(swatches,6,4);design.addView(swatches);
        for(int i=0;i<colors.length;i++){
            int k=i;FrameLayout cell=new FrameLayout(a);
            cell.setContentDescription(new String[]{"Arena","Gold","Blue","Violet","Teal","Graphite"}[i]);
            cell.setSelected(i==style[1]);
            TextView dot=a.center(k==style[1]?"✓":"",17,750,k==1?Color.BLACK:Color.WHITE);
            dot.setBackground(a.shape(colors[i],16,0));dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            cell.addView(dot,new FrameLayout.LayoutParams(a.d(32),a.d(32),Gravity.CENTER));
            a.touch(cell,0,12,0,()->{
                FrameLayout last=(FrameLayout)swatches.getChildAt(style[1]);
                ((TextView)last.getChildAt(0)).setText("");last.setSelected(false);
                style[1]=k;dot.setText("✓");cell.setSelected(true);Motion.pulse(dot);
                a.prefs.edit().putInt("paint",k).apply();preview.invalidate();
            });
            swatches.addView(cell,new LinearLayout.LayoutParams(0,a.d(44),1));
        }
        a.description(panel,manual?"Card details  /  Tap to edit":"Leaderboard  /  Show on card");
        LinearLayout fields=a.card(panel);
        for(int index:new int[]{1,3,8,5,6,7,2,4}){
            int k=index;
            if(manual&&(k==7||k==3&&!mode().isEmpty()||k==8&&!mode().equals("sponsor")))continue;
            boolean editable=manual||k==2||k==4;
            if(!editable&&data[k].isEmpty())continue;
            if(fields.getChildCount()>0)a.rule(fields);
            LinearLayout line=a.box(true);fields.addView(line);a.pad(line,12,4);line.setMinimumHeight(a.d(50));
            android.content.res.Configuration config=a.getResources().getConfiguration();
            boolean stacked=config.screenWidthDp<350||config.fontScale>1.15f||data[k].length()>16;
            LinearLayout pair=a.box(!stacked);line.addView(pair,a.weight());a.gap(line,6);
            if(stacked)a.pad(pair,0,6);
            TextView title=a.text(label(k),stacked?13:14,560,a.c.muted);
            if(stacked){pair.addView(title);a.space(pair,1);}
            else {pair.addView(title,new LinearLayout.LayoutParams(0,H,.92f));a.gap(pair,5);}
            String raw=manual&&k!=2&&k!=4?manualValue(k):data[k];
            TextView detail=a.text(data[k].isEmpty()?"Add":data[k],14,650,data[k].isEmpty()?a.c.signal:a.c.ink);
            detail.setGravity(stacked?Gravity.START:Gravity.END);detail.setMaxLines(stacked?3:2);detail.setEllipsize(TextUtils.TruncateAt.END);
            pair.addView(detail,stacked?a.lp(W,H):a.weight());
            if(editable){
                line.addView(a.icon(EDIT,a.c.muted,16));
                a.touch(line,0,10,0,()->field(k,raw));
            }
            if(!data[k].isEmpty()){
                CheckBox show=new CheckBox(a);show.setContentDescription("Show "+label(k));show.setChecked(preview.show(k));
                show.setMinHeight(a.d(43));show.setMinWidth(a.d(42));
                show.setButtonTintList(android.content.res.ColorStateList.valueOf(a.c.signal));
                show.setOnCheckedChangeListener((v,on)->{a.prefs.edit().putBoolean(visibilityKey(k),on).apply();preview.invalidate();});
                line.addView(show);if(!editable)line.setOnClickListener(v->show.toggle());
            }
        }
    }
    void field(int k,String seed){
        boolean numeric=k==5||k==6;
        LinearLayout l=a.panel(label(k));
        EditText e=h.entry(l,k==0?"Name#0000":k==3?"Diamond 2":label(k),seed,k==0?90:k==4?55:numeric?12:32);
        if(numeric)e.setInputType(InputType.TYPE_CLASS_NUMBER);
        if(k==0||k==2||k==3){
            MainActivity.Flow flow=a.new Flow();
            for(String value:k==0?new String[]{h.me()}:PRESETS[k==2?3:6])if(!value.isEmpty())flow.addView(a.chip(value,false,()->{e.setText(value);e.setSelection(value.length());}));
            if(flow.getChildCount()>0){a.space(l,10);l.addView(flow);}
        }
        a.space(l,12);
        Runnable apply=()->{
            String value=a.value(e);
            if(k==0&&!Explorer.exact(value)){e.setError("Use Name#0000");return;}
            if(numeric&&!value.isEmpty()&&(!value.matches("[0-9]{1,12}")||k==5&&Long.parseLong(value)==0)){
                e.setError(k==5?"Use a placement of 1 or higher":"Enter a whole number");return;
            }
            android.content.SharedPreferences.Editor prefs=a.prefs.edit();
            if(k==0||k==2||k==4){
                if(k==0&&!value.equalsIgnoreCase(seed)){
                    if(!seed.isEmpty())prefs.remove("art4").remove("art2");
                    else if(custom()){
                        // Bind a card started without an ID only to the first full ID entered.
                        for(int n:new int[]{1,3,5,6,8}){
                            String temp=localKey("")+n;
                            if(a.prefs.contains(temp))prefs.putString(localKey(value)+n,a.prefs.getString(temp,"")).remove(temp);
                        }
                    }
                }
                prefs.putString("art"+k,value);
            }else prefs.putString(localKey(currentId())+k,value);
            prefs.putBoolean(visibilityKey(k),true).apply();a.close();a.render(k!=0);
        };
        l.addView(a.button(k==0&&!custom()?"Find player":"Apply",CHECK,true,apply));
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setOnEditorActionListener((v,action,event)->{if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;apply.run();return true;});
        a.show();
    }
    Bitmap pending;
    void export(Poster preview,boolean share){
        Sample sample=recent.get(key(currentId(),year(),mode()));
        if(!Explorer.exact(currentId())){a.message("Add your full Embark ID");return;}
        if(!custom()&&(sample==null||sample.row==null||!sample.fresh())){a.message("Refreshing. Review the updated card before export.");h.redraw();return;}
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
        boolean show(int index){return index==0||a.prefs.getBoolean(visibilityKey(index),index!=7);}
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
            if(custom()){
                pen.setColor(0xfff4e9ef);c.drawRoundRect(51,99,196,140,7,7,pen);
                line(c,"CUSTOM",66,130,26,116,0xff17151a,true);
            }
            if(!val(1).isEmpty())line(c,"CLUB   "+val(1).toUpperCase(Locale.ROOT),52,195,37,525,0xffeee4eb,true);
            String name=values[0].isEmpty()?"CONTESTANT":values[0];int hash=name.lastIndexOf('#');
            line(c,(hash>0?name.substring(0,hash):name).toUpperCase(Locale.ROOT),46,318,112,570,Color.WHITE,true);
            if(hash>0)line(c,name.substring(hash),55,378,42,440,0xffeee4eb,false);
            boolean sponsor=mode().equals("sponsor");
            String[] titles={"Place",sponsor?"Sponsor":"League",sponsor?"Fans":"Score","Contestant"};int n=0;
            for(int i:new int[]{5,sponsor?8:3,6,2})if(!val(i).isEmpty())n++;
            int j=0,k=0;float left=52;
            int[] fourWidths={208,292,260,215};
            for(int i:new int[]{5,sponsor?8:3,6,2}){
                if(!val(i).isEmpty()){
                    float w=n==4?fourWidths[j]:975f/n,x=left;left+=w;
                    if(j++>0){pen.setColor(0x22ffffff);c.drawRect(x-15,452,x-13,546,pen);}
                    line(c,titles[k].toUpperCase(Locale.ROOT),x,474,24,w-16,0xffc1bac9,false);
                    int badge=i==3?a.badge(val(i).split(" ")[0]):0;
                    if(badge!=0){
                        android.graphics.drawable.Drawable medal=a.getDrawable(badge);
                        medal.setBounds((int)x,490,(int)x+52,542);medal.draw(c);
                    }
                    int offset=badge!=0?60:0;
                    String value=val(i);
                    if(sponsor&&i==6)value=value.replaceFirst(" fans$","");
                    line(c,value.toUpperCase(Locale.ROOT),x+offset,539,n==4?45:54,w-27-offset,Color.WHITE,true);
                }k++;
            }
            line(c,val(7),52,583,24,970,0xffb6b5cb,false);
            line(c,val(4),52,632,32,734,Color.WHITE,false);
            line(c,"TF TRACK   ///",835,632,31,198,0xffff607c,true);
        }
    }
}

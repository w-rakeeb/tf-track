package com.wrakeeb.tftrack;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import org.json.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;
import static com.wrakeeb.tftrack.Roster.*;

public final class MainActivity extends Activity {
    static final int W=-1,H=-2;
    SharedPreferences prefs;
    Palette.Colors c;
    int theme,page,tab,mode,sort,limit=36,scrollHome;
    boolean dark,star,foreground,syncing,dirty;
    String query="",focusId="",filter="",room="",syncState="";
    LinearLayout root,body,list;ScrollView scroller;Dialog sheet;
    Player draft;Roster data;
    Typeface arena,family;
    final Handler main=new Handler(Looper.getMainLooper());
    final Runnable auto=()->sync(false);
    final LinkedHashMap<String,EditText> inputs=new LinkedHashMap<>();
    final int[] medals={R.drawable.bronze,R.drawable.silver,R.drawable.gold,R.drawable.platinum,R.drawable.diamond,R.drawable.ruby};
    static final String[] sorts={"Recently updated","Embark ID","Most games","Rank points"};
    static final String[] pages={"Roster","New player","Player","Settings","Appearance","Storage & sync","About","Field guide"};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().getDecorView();
        prefs=getSharedPreferences("track",MODE_PRIVATE);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        arena=getResources().getFont(R.font.arena);
        try{data=Roster.decode(prefs.getString("db",new Roster().encode()));}
        catch(Exception e){message("Cannot read storage. Local records preserved.");finish();return;}
        room=prefs.getString("room","");mode=prefs.getInt("view",0);sort=prefs.getInt("sort",0);
        if(state!=null)try{
            tab=state.getInt("tab");page=state.getInt("page");focusId=state.getString("id","");
            query=state.getString("query","");filter=state.getString("filter","");star=state.getBoolean("star");
            if(page==1){
                draft=Player.parse(new JSONObject(state.getString("draft")));draft.put("tag",state.getString("tag",""));
            }
        }catch(Exception ignored){page=0;}
        render(false);
        if(state!=null)scroller.post(()->scroller.scrollTo(0,state.getInt("y")));
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);capture();b.putInt("page",page);b.putInt("tab",tab);b.putString("id",focusId);
        b.putString("query",query);b.putString("filter",filter);b.putBoolean("star",star);b.putInt("y",scroller.getScrollY());
        if(draft!=null)try{Player x=draft.copy();b.putString("tag",x.tag());if(x.tag().isEmpty())x.put("tag","_");b.putString("draft",x.json().toString());}catch(Exception ignored){}
    }
    @Override protected void onResume(){super.onResume();foreground=true;schedule(900);}
    @Override protected void onPause(){foreground=false;main.removeCallbacks(auto);super.onPause();}
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){back();}
    void back(){
        if(page==1){
            capture();Player old=data.all.get(draft.id);
            for(String k:draft.fields.keySet())if(!draft.get(k).equals(old==null?"":old.get(k))){
                confirm("Discard changes?","Your edits haven’t been saved.","Discard",this::leaveEditor);return;
            }
            leaveEditor();
        }else if(page>3)go(3);
        else if(page!=0)go(0);
        else if(tab!=0||!query.isEmpty()||star||!filter.isEmpty()){reset();render(false);}
        else finish();
    }
    void reset(){query="";star=false;filter="";tab=0;limit=36;scrollHome=0;}
    void leaveEditor(){draft=null;go(focusId.isEmpty()?0:2);}
    void go(int target){
        if(page==0&&target!=0)scrollHome=scroller.getScrollY();
        page=target;render(false);if(page==0&&scrollHome>0)scroller.post(()->scroller.scrollTo(0,scrollHome));
    }
    void capture(){if(page==1&&draft!=null)inputs.forEach((k,e)->draft.put(k,value(e)));}
    void saveLocal(){
        prefs.edit().putString("db",data.encode()).apply();
        dirty=true;schedule(400);
    }
    void save(Player p){data.save(p);saveLocal();}
    void copy(String s){ClipData clip=ClipData.newPlainText("TF TRACK",s);
        if(s.matches("[a-f0-9]{32}")){PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(flags);}
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);if(Build.VERSION.SDK_INT<33)message("Copied");}
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){message("No browser available");}}
    void share(String s){if(s.length()>150000){message("Use a file backup for a list this large");return;}startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Share roster"));}
    String value(EditText e){return e.getText().toString().trim();}
    int d(float dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,H,1);}
    LinearLayout box(boolean horizontal){
        LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal)l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void pad(View v,int x,int y){v.setPadding(d(x),d(y),d(x),d(y));}
    void space(LinearLayout parent,int height){parent.addView(new Space(this),lp(1,d(height)));}
    void gap(LinearLayout parent,int width){parent.addView(new Space(this),lp(d(width),1));}
    GradientDrawable shape(int fill,int r,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(r));
        if(border!=0)g.setStroke(Math.max(1,d(.8f)),border);return g;
    }
    void touch(View v,int fill,int r,int border,Runnable action){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf((c.ink&0xffffff)|0x22000000),shape(fill,r,border),shape(Color.WHITE,r,0)));
        v.setFocusable(true);v.setOnClickListener(x->action.run());
    }
    Typeface weighted(Typeface family,int weight){
        return Build.VERSION.SDK_INT>=28?Typeface.create(family,weight,false):Typeface.create(family,weight>=600?Typeface.BOLD:Typeface.NORMAL);
    }
    Typeface font(int ignored,int weight,boolean display){return theme==2?family:weighted(family,weight);}
    TextView title(String name,int size,int color){
        TextView t=text(name.toUpperCase(Locale.ROOT),size,800,color);t.setTypeface(arena);t.setPadding(0,0,d(4),0);return t;
    }
    TextView text(String s,int size,int weight,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTypeface(font(theme,weight,size>=21));
        t.setTextColor(color);t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(0,1.07f);return t;
    }
    void single(TextView t){t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);}
    TextView center(String s,int size,int weight,int color){
        TextView t=text(s,size,weight,color);t.setGravity(Gravity.CENTER);return t;
    }
    ImageView icon(Glyph.Mark m,int color,int size){
        ImageView i=new ImageView(this);if(m==GITHUB){i.setImageResource(R.drawable.github);i.setImageTintList(ColorStateList.valueOf(color));}else i.setImageDrawable(new Glyph(m,color));i.setLayoutParams(lp(d(size),d(size)));return i;
    }
    ImageView tool(Glyph.Mark m,String title,Runnable act){
        ImageView v=icon(m,c.ink,48);pad(v,11,11);v.setContentDescription(title);touch(v,0,23,0,act);return v;
    }
    TextView button(String title,Glyph.Mark m,boolean primary,Runnable act){
        int fg=primary?c.onAccent:c.ink;
        TextView b=center(title,16,620,fg);b.setMinHeight(d(54));pad(b,14,12);
        if(m!=null){
            Glyph g=new Glyph(m,fg);g.setBounds(0,0,d(21),d(21));b.setCompoundDrawables(g,null,null,null);
            b.setCompoundDrawablePadding(d(8));b.setGravity(Gravity.CENTER);
        }
        touch(b,primary?c.accent:c.raised,12,primary?0:c.border,act);return b;
    }
    LinearLayout card(LinearLayout parent){
        LinearLayout l=box(false);l.setBackground(shape(c.surface,14,c.border));parent.addView(l,lp(W,H));return l;
    }
    void rule(LinearLayout l){View v=new View(this);v.setBackgroundColor(c.border);LinearLayout.LayoutParams params=lp(W,Math.max(1,d(.6f)));params.setMargins(d(16),0,d(16),0);l.addView(v,params);}
    void heading(String title){
        space(body,19);TextView t=text(title,14,600,c.signal);pad(t,3,0);body.addView(t);space(body,9);
    }
    void description(LinearLayout l,String s){TextView t=text(s,13,420,c.muted);pad(t,4,10);l.addView(t);}
    LinearLayout row(LinearLayout l,Glyph.Mark m,String title,String detail,Glyph.Mark end,Runnable click){
        LinearLayout r=box(true);pad(r,15,14);r.setMinimumHeight(d(56));
        if(m!=null){r.addView(icon(m,c.signal,21));gap(r,13);}
        LinearLayout labels=box(false);TextView main=text(title,16,550,c.ink);
        main.setMaxLines(2);main.setEllipsize(TextUtils.TruncateAt.END);labels.addView(main);
        if(detail!=null&&!detail.isEmpty()){space(labels,4);TextView t=text(detail,13,430,c.muted);t.setMaxLines(3);t.setEllipsize(TextUtils.TruncateAt.END);labels.addView(t);r.setTag(t);}
        r.addView(labels,weight());
        if(end!=null){gap(r,8);r.addView(icon(end,end==CHECK?c.signal:c.muted,19));}
        if(click!=null)touch(r,0,17,0,click);l.addView(r,lp(W,H));return r;
    }
    LinearLayout segments(String[] labels,int index,IntConsumer cb){return new Motion.Slider(this,labels,index,cb);}
    EditText input(String hint,String value,int type,int max){
        EditText e=new EditText(this);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);e.setInputType(type);e.setHint(hint);e.setHintTextColor(c.muted);
        e.setTextColor(c.ink);e.setTextSize(16);e.setTypeface(font(theme,460,false));e.setBackground(null);
        e.setMinHeight(d(53));pad(e,15,9);e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        e.setText(value);e.setSelection(e.length());return e;
    }
    void keyboardOff(){
        View v=getCurrentFocus();if(v!=null)getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    int dialogStyle(){return dark?android.R.style.Theme_Material_Dialog_NoActionBar:android.R.style.Theme_Material_Light_Dialog_NoActionBar;}
    void close(){if(sheet!=null)sheet.dismiss();sheet=null;}
    LinearLayout panel(String title){
        capture();keyboardOff();close();sheet=new Dialog(this,dialogStyle());sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout l=box(false);pad(l,18,18);l.setBackground(shape(c.surface,23,c.border));
        LinearLayout top=box(true);TextView h=text(title,21,620,c.ink);h.setMaxLines(2);h.setEllipsize(TextUtils.TruncateAt.END);top.addView(h,weight());
        top.addView(tool(CLOSE,"Close",this::close));l.addView(top);space(l,8);
        ScrollView scroll=new ScrollView(this);scroll.addView(l);sheet.setContentView(scroll);sheet.setCanceledOnTouchOutside(true);
        sheet.getWindow().setBackgroundDrawable(new ColorDrawable(0));return l;
    }
    void show(){
        sheet.show();Window w=sheet.getWindow();w.setGravity(Gravity.BOTTOM);
        WindowManager.LayoutParams p=w.getAttributes();p.width=Math.min(d(520),getResources().getDisplayMetrics().widthPixels-d(22));
        p.height=H;p.y=d(12);p.dimAmount=.58f;w.setAttributes(p);
    }
    void choice(String title,String[] options,int selected,IntConsumer change){
        LinearLayout l=panel(title);
        for(int i=0;i<options.length;i++){
            int k=i;row(l,null,options[i],null,i==selected?CHECK:null,()->{close();change.accept(k);});
        }show();
    }
    void confirm(String title,String message,String yes,Runnable act){
        LinearLayout l=panel(title);description(l,message);space(l,12);
        LinearLayout r=box(true);r.addView(button("Cancel",null,false,this::close),weight());gap(r,10);
        r.addView(button(yes,null,true,()->{close();act.run();}),weight());l.addView(r);show();
    }

    void render(boolean retain){
        keyboardOff();int y=retain&&scroller!=null?scroller.getScrollY():0;
        inputs.clear();theme=prefs.getInt("font",0);
        family=getResources().getFont(new int[]{R.font.geist,R.font.inter,R.font.cal_sans}[theme]);
        int lightMode=prefs.getInt("mode",2);dark=lightMode==2||lightMode==0&&(getResources().getConfiguration().uiMode&48)==32;
        c=new Palette.Colors(dark,prefs.getInt("hue",0));
        root=box(false);root.setBackgroundColor(c.background);root.setFocusableInTouchMode(true);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,in)->{
            Insets x=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            int inset=Math.max(0,(v.getResources().getDisplayMetrics().widthPixels-x.left-x.right-d(640))/2);
            v.setPadding(x.left+inset,x.top,x.right+inset,x.bottom);return in;
        });
        getWindow().setBackgroundDrawable(new ColorDrawable(c.background));
        if(Build.VERSION.SDK_INT>=30){
            int light=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS|WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(dark?0:light,light);
        }
        else{
            getWindow().setStatusBarColor(c.background);getWindow().setNavigationBarColor(c.background);
            getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        if(page==2&&(!data.all.containsKey(focusId)||data.all.get(focusId).gone()))page=0;
        root.requestFocus();
        LinearLayout header=box(true);header.setPadding(d(page==0?16:4),d(4),d(8),d(4));
        if(page==0){
            ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.mark);logo.setBackground(shape(0xffd71538,10,0));
            logo.setScaleType(ImageView.ScaleType.CENTER_CROP);logo.setScaleX(1.04f);logo.setScaleY(1.04f);
            header.addView(logo,lp(d(36),d(36)));gap(header,10);
            header.addView(title("TF TRACK",26,c.ink),weight());
            header.addView(tool(CLOUD,"Storage and sync",()->go(5)));
            header.addView(tool(SETTINGS,"Settings",()->go(3)));
        }else{
            header.addView(tool(BACK,"Back",this::back));
            header.addView(text(page==1&&data.all.containsKey(draft.id)?"Edit player":pages[page],21,720,c.ink),weight());
            if(page==2){header.addView(tool(SHARE,"Share player",()->share(data.all.get(focusId).report())));header.addView(tool(EDIT,"Edit player",()->edit(data.all.get(focusId))));}
            if(page==1){TextView done=center("Save",16,700,c.signal);pad(done,15,12);touch(done,c.wash,12,0,this::commit);header.addView(done);}
        }
        root.addView(header);
        scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);
        body=box(false);body.setPadding(d(15),d(5),d(15),d(24));scroller.addView(body,new ScrollView.LayoutParams(W,H));
        root.addView(scroller,new LinearLayout.LayoutParams(W,0,1));
        if(page==0)home();else if(page==1)editor();else if(page==2)profile(data.all.get(focusId));
        else if(page==3)settings();else if(page==4)appearance();else if(page==5)storage();else if(page==6)about();else guide();
        setContentView(root);root.requestFocus();
        if(y>0)scroller.post(()->scroller.scrollTo(0,y));
        if(!retain)Motion.enter(body,d(11));
    }


    FrameLayout banner(String heading,String subtitle,boolean profile){
        FrameLayout frame=new FrameLayout(this);frame.setBackground(shape(0xffbd1030,16,0));frame.setClipToOutline(true);
        ImageView stage=new ImageView(this);stage.setImageResource(R.drawable.stage);stage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(stage,new FrameLayout.LayoutParams(W,W));
        ImageView runner=new ImageView(this);runner.setImageResource(profile?R.drawable.champion:R.drawable.runner);
        runner.setScaleType(ImageView.ScaleType.FIT_START);
        FrameLayout.LayoutParams pose=new FrameLayout.LayoutParams(d(profile?170:212),d(200),Gravity.END|Gravity.TOP);
        pose.rightMargin=d(profile?-14:-26);pose.topMargin=d(2);frame.addView(runner,pose);
        View fade=new View(this);fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xffa90c28,0xbfc40d29,0x00ba1025,0x00000000}));
        frame.addView(fade,new FrameLayout.LayoutParams(W,W));
        LinearLayout label=box(false);label.setGravity(Gravity.CENTER_VERTICAL);label.setPadding(d(16),d(6),d(4),d(6));
        TextView eyebrow=text(profile?"CONTESTANT":"THE FINALS",11,800,0xffffe0e6);eyebrow.setLetterSpacing(.16f);label.addView(eyebrow);
        TextView head=title(heading,profile?32:42,Color.WHITE);single(head);head.setAutoSizeTextTypeUniformWithConfiguration(16,profile?32:42,1,2);
        label.addView(head,lp(W,d(profile?44:51)));space(label,3);
        TextView sub=text(subtitle,13,600,Color.WHITE);single(sub);label.addView(sub);
        frame.addView(label,new FrameLayout.LayoutParams(d(199),W));return frame;
    }
    void home(){
        int fav=0;for(Player p:data.active())if(p.favorite())fav++;
        body.addView(banner(tab==0?"Roster":"History",data.active().size()+(data.active().size()==1?" player   /   ":" players   /   ")+fav+" starred",false),lp(W,d(113)));
        space(body,13);
        LinearLayout search=box(true);search.setBackground(shape(c.surface,12,c.border));gap(search,12);search.addView(icon(SEARCH,c.muted,21));
        EditText e=input("Search players and tags",query,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,90);
        e.setTextSize(14);e.setMinHeight(d(47));pad(e,9,6);e.setSingleLine(true);e.setImeOptions(6);
        search.addView(e,weight());
        ImageView x=tool(CLOSE,"Clear search",()->e.setText(""));x.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);search.addView(x);
        search.addView(tool(SLIDERS,"Filters and sorting",this::filters));body.addView(search);
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){query=s.toString();limit=36;x.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);refresh();}
            public void afterTextChanged(Editable s){}
        });
        LinearLayout bar=box(true);
        TextView all=text(star?"Starred":filter.isEmpty()?tab==1?"Latest sessions":sorts[sort]:filter,14,650,c.ink);single(all);
        touch(all,0,8,0,this::filters);all.setMinHeight(d(46));bar.addView(all,weight());
        ImageView favButton=tool(star?SAVED:STAR,"Starred only",()->{star=!star;render(true);});if(star)favButton.setColorFilter(0xffffbd3d);
        bar.addView(favButton);
        if(tab==0){
            Glyph.Mark[] m={CARDS,APPS,LIST};
            for(int i=0;i<3;i++){
                int k=i;ImageView btn=tool(m[i],new String[]{"Cards","Grid","List"}[i],()->{mode=k;prefs.edit().putInt("view",k).apply();render(true);Motion.enter(list,d(6));});
                btn.setLayoutParams(lp(d(40),d(44)));pad(btn,10,12);
                btn.setColorFilter(mode==i?c.signal:c.muted);btn.setSelected(mode==i);bar.addView(btn);
            }
        }
        body.addView(bar);list=box(false);body.addView(list);refresh();
        LinearLayout nav=box(true);pad(nav,13,9);nav.setBackground(shape(c.surface,0,0));
        for(int i=0;i<2;i++){
            int k=i;int color=tab==i?c.signal:c.muted;
            LinearLayout b=box(false);b.setGravity(Gravity.CENTER);b.addView(icon(i==0?TEAM:CLOCK,color,22));space(b,3);
            b.addView(center(i==0?"Roster":"History",12,660,color));b.setMinimumHeight(d(48));
            touch(b,0,10,0,()->{if(tab!=k){tab=k;limit=36;render(false);}else scroller.smoothScrollTo(0,0);});
            nav.addView(b,weight());
        }
        gap(nav,6);nav.addView(button("Add player",PLUS,true,()->edit(null)),lp(H,H));root.addView(nav);
    }
    void filters(){
        LinearLayout l=panel("Filter roster");
        if(tab==0)row(l,LIST,"Sort by",sorts[sort],CHEVRON,()->choice("Sort by",sorts,sort,k->{sort=k;prefs.edit().putInt("sort",k).apply();render(true);}));
        LinkedHashSet<String> options=new LinkedHashSet<>();for(Player p:data.active())for(int i:new int[]{6,3,0,1,2,4,5})options.addAll(p.tags(i));
        if(!options.isEmpty()){
            description(l,"Show players with this tag");Flow flow=new Flow();l.addView(flow);
            for(String option:options)flow.addView(chip(option,option.equals(filter),()->{filter=option.equals(filter)?"":option;close();render(true);}));
        }
        space(l,14);l.addView(button("Clear filters",REFRESH,false,()->{star=false;query="";filter="";close();render(false);}));show();
    }
    ArrayList<Player> matches(){
        ArrayList<Player> rows=data.active();
        String q=query.trim().toLowerCase(Locale.ROOT).replaceFirst("^@","");
        rows.removeIf(p->star&&!p.favorite()||!String.join("\n",p.fields.values()).toLowerCase(Locale.ROOT).contains(q)
            ||!filter.isEmpty()&&!has(p,filter));
        rows.sort((a,b)->sort==1?a.tag().compareToIgnoreCase(b.tag()):sort==2?Integer.compare(b.games(),a.games()):
            sort==3?Integer.compare(number(b.get("points")),number(a.get("points"))):Long.compare(b.time(),a.time()));
        return rows;
    }
    boolean has(Player p,String tag){for(int i=0;i<7;i++)if(p.tags(i).contains(tag))return true;return false;}
    void refresh(){
        if(list==null)return;list.removeAllViews();
        ArrayList<Player> rows=matches();
        if(tab==1){
            TreeMap<String,Player> timeline=new TreeMap<>(Collections.reverseOrder());
            for(Player p:rows)for(String k:p.logs())timeline.put(k,p);
            int n=0;for(String k:timeline.keySet()){if(++n>limit)break;historyRow(list,timeline.get(k),k,true);}
            if(n==0)empty("No sessions yet","Open a player and tap Log games to record a session.");more(timeline.size());return;
        }
        if(rows.isEmpty()){
            if(data.active().isEmpty()){
                empty("Start your roster","Add a player or paste your old notes to import a list.");
                list.addView(button("Paste player notes",COPY,false,this::pasteNotes));
            }else{empty("No matches","Try another name or clear your filters.");list.addView(button("Clear filters",REFRESH,false,()->{reset();render(false);}));}
            return;
        }
        LinearLayout pair=null;
        for(int i=0;i<Math.min(limit,rows.size());i++){
            Player p=rows.get(i);
            if(mode==1){
                if(i%2==0){pair=box(true);pair.setGravity(Gravity.TOP);list.addView(pair);space(list,10);}else gap(pair,9);
                pair.addView(playerCard(p),weight());if(i==rows.size()-1&&i%2==0){gap(pair,9);pair.addView(new Space(this),weight());}
            }else{list.addView(playerCard(p));space(list,mode==0?10:6);}
        }
        more(rows.size());
    }
    void more(int n){if(n>limit)list.addView(button("Show more",PLUS,false,()->{limit+=36;refresh();}));}
    void empty(String title,String sub){space(list,24);list.addView(center(title,20,700,c.ink));TextView t=center(sub,14,440,c.muted);pad(t,18,12);list.addView(t);space(list,12);}
    int badge(String name){for(int i=0;i<6;i++)if(PRESETS[6][i].equalsIgnoreCase(name))return medals[i];return 0;}
    View avatar(Player p,int size){
        int rank=badge(p.tags(6).isEmpty()?"":p.tags(6).get(0));
        if(rank!=0){ImageView i=new ImageView(this);i.setImageResource(rank);i.setContentDescription(p.tags(6).get(0));return i;}
        int index=Math.floorMod(p.tag().hashCode(),6);int color=dark?new int[]{0xffff7688,0xffffca60,0xff6ec9ff,0xffc2a1ff,0xff84e2b8,0xffffa073}[index]:Palette.day[index];
        TextView letter=title(p.tag().substring(0,p.tag().offsetByCodePoints(0,1)),size*2/3,color);letter.setGravity(Gravity.CENTER);
        letter.setBackground(shape(Motion.blend(c.surface,color,.14f),11,0));return letter;
    }
    String discord(Player p){String u=p.get("user");return u.isEmpty()?p.get("display").isEmpty()?"No Discord":p.get("display"):"@"+u;}
    void favorite(Player p){Player v=p.copy();v.put("favorite",v.favorite()?"":"yes");save(v);render(true);}
    LinearLayout playerCard(Player p){
        boolean grid=mode==1,compact=mode==2;
        LinearLayout tile=box(false);tile.setPadding(d(13),d(compact?7:12),d(7),d(compact?7:13));
        touch(tile,c.surface,14,c.border,()->view(p));
        LinearLayout top=box(true);int size=compact?35:43;top.addView(avatar(p,size),lp(d(size),d(size)));gap(top,11);
        LinearLayout who=box(false);TextView name=text(p.tag(),grid?15:17,720,c.ink);single(name);
        who.addView(name);space(who,3);TextView user=text(discord(p),13,470,c.muted);single(user);who.addView(user);
        if(!grid)top.addView(who,weight());else top.addView(new Space(this),weight());
        ImageView fav=tool(p.favorite()?SAVED:STAR,p.favorite()?"Unstar":"Star",()->favorite(p));
        fav.setColorFilter(p.favorite()?0xffffbb36:c.muted);pad(fav,12,12);fav.setLayoutParams(lp(d(44),d(44)));top.addView(fav);
        tile.addView(top);if(grid){space(tile,7);tile.addView(who);}
        if(!compact){
            Flow f=new Flow();int count=0;
            for(int i:new int[]{0,1,3,6,2,4,5})for(String v:p.tags(i))if(count++<(grid?2:4))f.addView(tag(v,i));
            if(count>0){space(tile,10);tile.addView(f);}
            if(p.games()>0||!p.get("points").isEmpty()){
                space(tile,6);tile.addView(text(p.games()+" games"+(p.get("points").isEmpty()?"":"   /   "+p.get("points")+" RP"),12,600,c.muted));
            }
        }
        return tile;
    }
    TextView tag(String v,int group){
        int color=dark?new int[]{0xff75e9c1,0xff91bfff,0xffcaadff,0xffffd170,0xfff8aab7,0xffffaa84,0xffd2b3ff}[group]:
            new int[]{0xff006345,0xff18519c,0xff723eb8,0xff805400,0xffb51b40,0xff9b4012,0xff6835b1}[group];
        if(v.matches("(?i)bad|.*trash|toxic|ego"))color=c.signal;
        TextView t=text(v,12,630,color);pad(t,9,5);t.setBackground(shape(Motion.blend(c.surface,color,.12f),7,0));return t;
    }
    final class Flow extends ViewGroup{
        Flow(){super(MainActivity.this);}
        int arrange(int width,boolean layout){
            int x=0,y=0,h=0;
            for(int i=0;i<getChildCount();i++){
                View v=getChildAt(i);
                if(!layout)v.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                int w=v.getMeasuredWidth(),vh=v.getMeasuredHeight();
                if(x>0&&x+w>width){x=0;y+=h+d(7);h=0;}
                if(layout)v.layout(x,y,x+w,y+vh);x+=w+d(7);h=Math.max(h,vh);
            }
            return y+h;
        }
        protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);setMeasuredDimension(width,arrange(width,false));}
        protected void onLayout(boolean changed,int l,int t,int r,int b){arrange(r-l,true);}
    }


    void view(Player p){focusId=p.id;go(2);}
    void edit(Player p){draft=p==null?new Player():p.copy();focusId=p==null?"":p.id;go(1);}
    TextView chip(String label,boolean selected,Runnable click){
        TextView v=text(label,14,600,selected?c.onAccent:c.ink);
        v.setMinHeight(d(43));pad(v,12,8);v.setSelected(selected);
        int res=badge(label);
        if(res!=0){Drawable medal=getDrawable(res);medal.setBounds(0,0,d(25),d(25));v.setCompoundDrawables(medal,null,null,null);v.setCompoundDrawablePadding(d(6));}
        touch(v,selected?c.accent:c.raised,10,selected?0:c.border,click);return v;
    }
    void group(LinearLayout parent,int i){
        LinearLayout title=box(true);title.addView(text(GROUPS[i],16,670,c.ink),weight());
        Flow flow=new Flow();
        Runnable custom=()->{
            LinearLayout l=panel("Custom · "+GROUPS[i]);
            EditText e=input("Your label","",InputType.TYPE_CLASS_TEXT,70);e.setBackground(shape(c.raised,11,0));l.addView(e);space(l,14);
            l.addView(button("Add tag",PLUS,true,()->{
                String v=value(e);if(v.isEmpty())return;
                List<String> tags=draft.tags(i);if(!tags.contains(v))tags.add(v);
                draft.put(key(i),String.join(SEP,tags));close();fill(flow,i);
            }));show();e.requestFocus();sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        };
        TextView add=text("+ Custom",14,650,c.signal);pad(add,6,11);touch(add,0,8,0,custom);title.addView(add);
        parent.addView(title);fill(flow,i);parent.addView(flow);space(parent,13);
    }
    void fill(Flow flow,int i){
        flow.removeAllViews();LinkedHashSet<String> options=new LinkedHashSet<>(Arrays.asList(PRESETS[i]));
        options.addAll(draft.tags(i));
        for(Player saved:data.active()){
            for(String label:saved.tags(i))if(options.size()<PRESETS[i].length+5&&label.length()<=35)options.add(label);
        }
        for(String label:options){
            TextView t=chip(label,draft.tags(i).contains(label),()->{});
            t.setOnClickListener(v->{
                List<String> active=draft.tags(i);boolean on=!active.remove(label);
                if(on)active.add(label);
                draft.put(key(i),String.join(SEP,active));v.setSelected(on);
                int from=on?c.raised:c.accent,to=on?c.accent:c.raised;
                GradientDrawable g=shape(from,10,0);v.setBackground(g);
                t.setTextColor(on?c.onAccent:c.ink);
                android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofArgb(from,to);
                anim.addUpdateListener(a->g.setColor((int)a.getAnimatedValue()));anim.setDuration(165);anim.start();
                v.animate().cancel();v.setScaleX(.95f);v.setScaleY(.95f);v.animate().scaleX(1).scaleY(1).setInterpolator(Motion.EASE).setDuration(195).start();
            });
            flow.addView(t);
        }
    }
    EditText field(LinearLayout l,String k,String hint,int max){
        boolean number=k.equals("games")||k.equals("points");
        int type=number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        if(k.equals("notes"))type|=InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        EditText e=input(hint,draft.get(k),type,max);e.setTextSize(15);e.setMinHeight(d(49));
        e.setBackground(shape(c.raised,10,0));e.setContentDescription(hint);
        if(k.equals("notes")){e.setMinLines(3);e.setGravity(Gravity.TOP);}
        if(!number&&!k.equals("notes")&&!draft.get(k).isEmpty()){
            l.addView(text(hint.replace("  ·  required",""),12,580,c.muted));space(l,4);
        }
        l.addView(e,lp(W,H));inputs.put(k,e);space(l,8);return e;
    }
    LinearLayout block(String title){
        space(body,9);LinearLayout l=card(body);pad(l,13,10);
        if(title!=null){TextView t=this.title(title,22,c.ink);pad(t,1,4);l.addView(t);space(l,7);}return l;
    }
    void editor(){
        LinearLayout info=block("Identity");
        field(info,"tag","Embark ID  ·  required",90);
        field(info,"display","Discord name",100);
        field(info,"user","Discord username",100);
        LinearLayout discord=box(true);info.addView(discord);
        LinearLayout col=box(false);discord.addView(col,weight());field(col,"discord","Profile link or user ID",190);
        gap(discord,6);TextView find=text("Fetch",14,700,c.signal);pad(find,8,14);touch(find,0,10,0,this::fetch);discord.addView(find);
        LinearLayout review=block(null);for(int i=0;i<3;i++)group(review,i);
        LinearLayout stats=block(null);for(int i=3;i<7;i++)group(stats,i);
        LinearLayout metrics=box(true);stats.addView(metrics);
        for(String k:new String[]{"games","points"}){
            LinearLayout part=box(false);metrics.addView(part,weight());part.addView(text(k.equals("games")?"Prior games":"Rank points",13,550,c.muted));space(part,6);
            field(part,k,"0",7);if(k.equals("games"))gap(metrics,9);
        }
        if(draft.logs().size()>0)description(stats,"Logged sessions count separately.");
        field(block("Notes"),"notes","Anything worth remembering?",1500);
        space(body,14);body.addView(button("Save player",CHECK,true,this::commit));
    }
    void fetch(){
        capture();String raw=draft.get("discord");String id=discordId(raw);
        if(id.isEmpty()){
            if(raw.matches("@?[a-zA-Z0-9_.]{2,32}")){inputs.get("user").setText(raw.replaceFirst("^@",""));inputs.get("discord").setText("");}
            message("For lookup, paste a Discord profile link or numeric ID");return;
        }
        Player target=draft;
        confirm("Look up Discord?","Only the numeric ID goes to Lanyard. It can find users who opted in. You can always type the names yourself.","Fetch",()->{
            message("Looking up profile…");
            new Thread(()->{
                try{
                    JSONObject u=Cloud.request("https://api.lanyard.rest/v1/users/"+id,null).getJSONObject("data").getJSONObject("discord_user");
                    if(!u.getString("id").equals(id))throw new IOException();
                    String name=u.getString("username"),display=u.isNull("global_name")?name:u.getString("global_name");
                    main.post(()->{if(page==1&&target==draft&&!isDestroyed()&&discordId(value(inputs.get("discord"))).equals(id)){
                        inputs.get("user").setText(name);inputs.get("display").setText(display);message("Discord names added");
                    }});
                }catch(Exception e){main.post(()->message("Profile unavailable. Enter the names manually."));}
            }).start();
        });
    }
    void commit(){
        capture();if(draft.tag().isEmpty()){inputs.get("tag").setError("Enter an Embark ID");scroller.smoothScrollTo(0,0);return;}
        Player other=data.byTag(draft.tag());
        if(other!=null&&!draft.id.equals(other.id)){message("This Embark ID is already saved");return;}
        for(String v:draft.fields.values())if(v.length()>5000){message("Too many tags in one field");return;}
        draft.put("user",draft.get("user").replaceFirst("^@",""));
        for(String k:new String[]{"games","points"})if(!draft.get(k).matches("[0-9]{0,7}")){message("Use digits for games and points");return;}
        save(draft);boolean fresh=focusId.isEmpty();focusId=draft.id;draft=null;
        if(fresh){reset();go(0);}else go(2);message("Player saved");
    }
    String date(long millis){return DateTimeFormatter.ofPattern("MMM d, yyyy  ·  HH:mm",Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));}
    void historyRow(LinearLayout parent,Player p,String k,boolean timeline){
        String[] parts=p.get(k).split(SEP,2);
        String note=(parts.length>1?parts[1]+"\n":"")+date(Long.parseLong(k.split(":")[1]));
        String games=parts[0]+(parts[0].equals("1")?" game":" games");
        LinearLayout r=row(card(parent),CALENDAR,timeline?p.tag()+"  /  "+games:games,note,timeline?CHEVRON:MORE,()->{
            if(timeline)view(p);else{
                LinearLayout l=panel(games);description(l,note);
                row(l,TRASH,"Remove session",null,null,()->confirm("Remove session?",games+" will be subtracted from the total.","Remove",()->{
                    Player x=p.copy();x.put(k,"");save(x);render(true);
                }));show();
            }
        });space(parent,8);
    }
    void log(Player p){
        LinearLayout l=panel("Log games");
        EditText count=input("Number of games","1",InputType.TYPE_CLASS_NUMBER,4);count.setBackground(shape(c.raised,11,0));count.selectAll();l.addView(count);space(l,9);
        EditText note=input("Session notes","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,600);note.setBackground(shape(c.raised,11,0));l.addView(note);space(l,14);
        ZonedDateTime[] when={ZonedDateTime.now()};
        TextView date=button(date(System.currentTimeMillis()),CALENDAR,false,()->{});
        date.setOnClickListener(v->{LocalDate today=when[0].toLocalDate();
            DatePickerDialog dialog=new DatePickerDialog(this,dialogStyle(),(picker,y,m,d)->{
                when[0]=ZonedDateTime.of(LocalDate.of(y,m+1,d),when[0].toLocalTime(),ZoneId.systemDefault());
                date.setText(date(when[0].toInstant().toEpochMilli()));
            },today.getYear(),today.getMonthValue()-1,today.getDayOfMonth());dialog.getDatePicker().setMaxDate(System.currentTimeMillis());dialog.getDatePicker().setMinDate(1000000000000L);dialog.show();
        });
        l.addView(date);space(l,12);
        l.addView(button("Save session",CHECK,true,()->{
            int n=number(value(count));if(n<1){count.setError("Enter a positive number");return;}
            Player x=p.copy();x.put("log:"+when[0].toInstant().toEpochMilli()+":"+UUID.randomUUID(),n+SEP+value(note));save(x);close();render(true);
        }));show();
    }
    void profile(Player p){
        body.addView(banner(p.tag(),discord(p),true),lp(W,d(122)));
        LinearLayout name=box(true);name.addView(text(p.tag(),18,700,c.ink),weight());
        name.addView(tool(COPY,"Copy Embark ID",()->copy(p.tag())));name.addView(tool(p.favorite()?SAVED:STAR,"Toggle star",()->favorite(p)));body.addView(name);
        LinearLayout stats=box(true);stats.setBackground(shape(c.surface,14,c.border));pad(stats,11,12);body.addView(stats);
        for(String k:new String[]{"Games","RP","Rank"}){
            LinearLayout col=box(false);stats.addView(col,weight());
            String val=k.equals("Games")?""+p.games():k.equals("RP")?p.get("points"):p.tags(6).isEmpty()?"":p.tags(6).get(0);
            TextView t=center(val.isEmpty()?"—":val,16,700,c.ink);single(t);col.addView(t);space(col,3);col.addView(center(k,12,550,c.muted));
        }
        LinearLayout b=block(null);
        for(int i=0;i<7;i++)if(!p.tags(i).isEmpty()){
            space(b,5);b.addView(text(GROUPS[i],13,580,c.muted));space(b,6);Flow flow=new Flow();
            for(String label:p.tags(i)){TextView t=tag(label,i);if(i==6&&badge(label)!=0){Drawable badge=getDrawable(badge(label));badge.setBounds(0,0,d(24),d(24));t.setCompoundDrawables(badge,null,null,null);t.setCompoundDrawablePadding(d(5));}flow.addView(t);}
            b.addView(flow);space(b,6);
        }
        if(b.getChildCount()==0)b.setVisibility(View.GONE);
        if(!p.get("display").isEmpty()||!p.get("user").isEmpty()||!p.get("discord").isEmpty()){
            LinearLayout who=block(null);String id=discordId(p.get("discord"));
            row(who,PERSON,p.get("display").isEmpty()?"Discord":p.get("display"),p.get("user").isEmpty()?p.get("discord"):"@"+p.get("user"),COPY,()->copy(p.get("user").isEmpty()?discord(p):p.get("user")));
            if(!id.isEmpty())row(who,LINK,"Discord profile",id,OPEN,()->open("https://discord.com/users/"+id));
        }
        if(!p.get("notes").isEmpty())block("Notes").addView(text(p.get("notes"),15,460,c.ink));
        space(body,14);body.addView(button("Log games",PLUS,true,()->log(p)));
        heading("Session history");if(p.logs().isEmpty())description(body,"No sessions yet.");
        for(String k:p.logs())historyRow(body,p,k,false);
        row(body,TRASH,"Delete player",null,null,()->confirm("Delete player?","This removes "+p.tag()+" and their history from this roster and linked devices.","Delete",()->{
            Player x=p.copy();x.put("removed","yes");save(x);go(0);
        }));
    }


    void settings(){
        LinearLayout l=card(body);
        row(l,PALETTE,"Appearance",Palette.titles[prefs.getInt("hue",0)]+"  /  "+new String[]{"Geist","Inter","Cal Sans"}[theme],CHEVRON,()->go(4));
        rule(l);row(l,CLOUD,"Storage & sync",room.isEmpty()?"On this device":"Shared roster",CHEVRON,()->go(5));
        heading("Tools");l=card(body);
        row(l,COPY,"Paste player notes",null,CHEVRON,this::pasteNotes);
        rule(l);row(l,SHARE,"Share current list",matches().size()+" players",OPEN,this::shareList);
        heading("Support");l=card(body);
        row(l,NOTE,"Field guide",null,CHEVRON,()->go(7));rule(l);
        row(l,REFRESH,"Check for updates","TF TRACK 1.0.0",null,this::updates);rule(l);
        row(l,GITHUB,"About TF TRACK","Created by w-rakeeb",CHEVRON,()->go(6));
    }
    void appearance(){
        body.addView(banner("Arena","TF TRACK   /   Preview",false),lp(W,d(112)));
        heading("Display");body.addView(segments(new String[]{"System","Light","Dark"},prefs.getInt("mode",2),k->{prefs.edit().putInt("mode",k).apply();main.postDelayed(()->{if(page==4&&!isDestroyed())render(true);},210);}));
        heading("Accent");LinearLayout l=card(body);
        for(int i=0;i<6;i++){
            int k=i;LinearLayout r=row(l,null,Palette.titles[i],null,prefs.getInt("hue",0)==i?CHECK:null,()->{prefs.edit().putInt("hue",k).apply();render(true);});
            View swatch=new View(this);swatch.setBackground(shape(Palette.hues[i],9,0));r.addView(swatch,0,lp(d(23),d(23)));r.addView(new Space(this),1,lp(d(13),1));
        }
        heading("Typeface");body.addView(segments(new String[]{"Geist","Inter","Cal Sans"},theme,k->{prefs.edit().putInt("font",k).apply();main.postDelayed(()->{if(page==4&&!isDestroyed())render(true);},210);}));
    }
    void about(){
        body.addView(banner("TF Track","Android    /    v1.0.0",false),lp(W,d(112)));
        space(body,12);LinearLayout l=card(body);
        row(l,PERSON,"w-rakeeb","Creator",OPEN,()->open("https://github.com/w-rakeeb"));rule(l);
        row(l,GITHUB,"GitHub","Private repository",OPEN,()->open(Cloud.REPO));rule(l);
        row(l,REFRESH,"Check for updates",null,CHEVRON,this::updates);
        heading("Credits");l=card(body);
        row(l,LINK,"THE FINALS","Key art by Embark Studios",OPEN,()->open("https://www.reachthefinals.com/"));
        row(l,LINK,"THE FINALS Wiki","League emblems",OPEN,()->open("https://www.thefinals.wiki/wiki/Ranked_Leagues"));
        row(l,NOTE,"Font licenses","Barlow Condensed, Geist, Inter, Cal Sans",CHEVRON,()->{
            LinearLayout panel=panel("Font licenses");
            for(String name:new String[]{"BarlowCondensed","Geist","Inter","CalSans"})try{description(panel,Cloud.read(getAssets().open(name+"-OFL.txt"),20000));}catch(Exception ignored){}show();
        });
        description(body,"Independent fan project. Not affiliated with Embark Studios, Discord or GitHub.");
    }
    void guide(){
        body.addView(banner("Field guide","TF TRACK   /   Basics",false),lp(W,d(112)));
        for(String[] item:new String[][]{
            {"Add a player","Enter an Embark ID, then tap any number of tags. Tap again to remove one. Use + Custom for your own wording."},
            {"Bring over notes","Paste blocks that start with Embark ID. Use one labeled field per line. Existing IDs are skipped."},
            {"Find teammates","Search names, usernames and notes. Tap the sliders for tags and sorting. The star narrows the list to favorites."},
            {"Games & history","Prior games sets a starting count. Log games adds dated sessions. Tap a session on the player page to read or remove it."},
            {"Discord","A username works manually. Fetch uses the numeric ID from a profile link and finds only profiles available to Lanyard."},
            {"Move devices","Back up to a JSON file. Restore merges by record and keeps newer changes. Treat backup files and shared text as private."},
            {"Shared roster","Use the same private room code on each device. Sync merges the local roster, including notes and session history. While open it checks every 30 seconds. Latest edit to a field wins. Disconnect keeps a local copy."}
        }){LinearLayout l=block(item[0]);description(l,item[1]);}
    }
    void updates(){
        message("Checking for updates…");
        new Thread(()->{
            try{
                JSONObject v=Cloud.request(Cloud.HOST+"/version.json",null);int version=v.getInt("code");String label=v.getString("version");
                main.post(()->{if(!isDestroyed())confirm(version>1?"Update available":"You’re up to date","Latest release   /   "+label+"\nGitHub access is required to download the APK.","GitHub",()->open(Cloud.REPO+"/releases/latest"));});
            }catch(Exception e){main.post(()->{if(!isDestroyed())confirm("Check unavailable","Open GitHub Releases to check manually.","GitHub",()->open(Cloud.REPO+"/releases/latest"));});}
        }).start();
    }
    void pasteNotes(){
        LinearLayout l=panel("Paste player notes");EditText e=input("Embark ID: …\n- Gameplay: …\n- Behavior: …","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,95000);
        e.setMinLines(6);e.setMaxLines(11);e.setGravity(Gravity.TOP);e.setBackground(shape(c.raised,11,0));l.addView(e);space(l,14);
        l.addView(button("Review import",COPY,true,()->{
            Roster r=paste(value(e));int before=r.active().size();
            r.all.values().removeIf(p->data.byTag(p.tag())!=null);
            if(r.all.isEmpty()){message(before==0?"Start each player with Embark ID:":"Those players are already saved");return;}
            try{Roster.decode(r.encode());}catch(Exception ex){message("Check your input for oversized fields");return;}
            StringBuilder summary=new StringBuilder();for(Player p:r.active())if(summary.length()<300)summary.append(p.tag()).append("\n");
            confirm("Add "+r.all.size()+" players?",summary.toString().trim(),"Import",()->{data=data.merged(r);saveLocal();reset();go(0);});
        }));show();
    }
    void shareList(){
        ArrayList<String> reports=new ArrayList<>();for(Player p:matches())reports.add(p.report());
        if(reports.isEmpty()){message("No players to share");return;}
        confirm("Share "+reports.size()+" players?","Includes Discord names, ratings and notes. Check the recipient before sending.","Share",()->share(String.join("\n\n-----\n\n",reports)));
    }
    void storage(){
        heading("Shared roster");LinearLayout l=card(body);
        if(room.isEmpty()){
            if(prefs.contains("invite")){
                row(l,SYSTEM,"My private room","View your code or start syncing",CHEVRON,this::personal);rule(l);
            }
            row(l,CLOUD,"Connect with a code","Encrypted GitHub storage",CHEVRON,this::join);
            description(l,"Local only. Joining shares this roster with everyone who has the code.");
        }else{
            row(l,REFRESH,syncing?"Syncing…":"Sync now",syncState.isEmpty()?"Every 30 seconds while open":syncState,null,()->sync(true));
            rule(l);row(l,LINK,"Room code","Private · ending "+room.substring(room.length()-4),CHEVRON,()->{
                LinearLayout s=panel("Room code");sheet.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);description(s,"Anyone with this code can read and change your roster.");
                TextView t=text(room,16,650,c.ink);t.setTextIsSelectable(true);pad(t,8,14);s.addView(t);
                s.addView(button("Copy code",COPY,true,()->{copy(room);close();}));show();
            });
            rule(l);row(l,DISABLED,"Disconnect",null,null,()->confirm("Disconnect?","This device keeps its current copy. Other devices stay connected.","Disconnect",()->{
                room="";prefs.edit().remove("room").apply();main.removeCallbacks(auto);render(false);
            }));
        }
        heading("Backup & restore");l=card(body);
        row(l,NOTE,"Export backup","Save a JSON file",OPEN,()->file(true));rule(l);
        row(l,RESTORE,"Restore backup","Merge players and sessions",OPEN,()->file(false));
        description(body,"Backups are unencrypted. Keep them somewhere private. Room codes stay on this device.");
        heading("Transfer");l=card(body);
        row(l,COPY,"Paste player notes",null,CHEVRON,this::pasteNotes);rule(l);
        row(l,SHARE,"Share current list",matches().size()+" players",OPEN,this::shareList);
    }
    void file(boolean write){
        Intent i=new Intent(write?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(write?"application/json":"*/*");
        if(write)i.putExtra(Intent.EXTRA_TITLE,"TF-TRACK-"+LocalDate.now()+".json");
        try{startActivityForResult(i,write?10:11);}catch(Exception e){message("No file picker available");}
    }
    @Override protected void onActivityResult(int req,int result,Intent intent){
        super.onActivityResult(req,result,intent);if(result!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri file=intent.getData();if(!"content".equals(file.getScheme()))return;
        String backup=data.exportable().encode();
        new Thread(()->{
            try{
                if(req==10){
                    try(OutputStream o=getContentResolver().openOutputStream(file,"wt")){o.write(backup.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
                    main.post(()->message("Backup saved"));return;
                }
                Roster other=Roster.decode(Cloud.read(getContentResolver().openInputStream(file),16777216));
                main.post(()->{if(!isDestroyed())confirm("Restore "+other.active().size()+" players?","Newer edits win. Other players stay on this device.","Restore",()->{
                    data=data.restored(other);saveLocal();reset();go(0);message("Backup restored");
                });});
            }catch(Exception e){main.post(()->message(req==10?"Couldn’t write backup":"Cannot read a valid TF TRACK backup"));}
        }).start();
    }


    void personal(){
        LinearLayout l=panel("My private room");sheet.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        String invite=prefs.getString("invite","");
        description(l,"Keep this code safe. Enter it on another device to share the roster. Anyone with the code can edit all records.");
        TextView t=text(invite,16,650,c.ink);t.setTextIsSelectable(true);pad(t,7,15);l.addView(t);
        l.addView(button("Copy code",COPY,false,()->copy(invite)));space(l,12);
        l.addView(button("Start syncing",CLOUD,true,()->confirm("Share this roster?","This uploads all active players, notes and session history to your encrypted room.","Start",()->{
            if(!syncing){room=invite;sync(true);}
        })));show();
    }
    void join(){
        LinearLayout l=panel("Connect roster");sheet.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        description(l,"Use the same 32-character room code on each device. Everyone with it can edit all players. This merges and uploads your local records.");
        EditText code=input("Room code","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,80);
        code.setBackground(shape(c.raised,11,0));l.addView(code);space(l,12);
        l.addView(button("Connect & merge",CLOUD,true,()->{
            String s=value(code).replaceAll("[\\s-]","").toLowerCase(Locale.ROOT);
            if(!s.matches("[0-9a-f]{32}")){code.setError("Enter the full room code");return;}
            if(syncing){message("Please wait for sync");return;}
            room=s;close();sync(true);
        }));show();
    }
    void schedule(long ms){
        main.removeCallbacks(auto);if(foreground&&!room.isEmpty())main.postDelayed(auto,ms);
    }
    void sync(boolean manual){
        if(room.isEmpty()||syncing)return;
        if(page==1||sheet!=null&&sheet.isShowing()){schedule(4000);return;}
        String code=room;Roster snapshot=prefs.contains("room")?data.merged(new Roster()):data.exportable();
        syncing=true;dirty=false;
        if(page==5&&manual)render(true);
        new Thread(()->{
            try{
                Roster next=Cloud.sync(code,snapshot);
                main.post(()->{
                    syncing=false;if(isDestroyed()||!code.equals(room))return;
                    prefs.edit().putString("room",code).apply();
                    boolean changed=false;
                    if(page!=1&&(sheet==null||!sheet.isShowing())){
                        Roster merged=data.merged(next);
                        if(!merged.encode().equals(data.encode())){
                            data=merged;prefs.edit().putString("db",data.encode()).apply();changed=true;
                        }
                    }else dirty=true;
                    syncState="Synced  ·  "+LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
                    if(page==0&&changed&&getCurrentFocus() instanceof EditText)refresh();else if((page==5||changed&&page!=1)&&(sheet==null||!sheet.isShowing()))render(true);
                    if(manual)message("Roster synced");schedule(dirty?1500:30000);
                });
            }catch(Exception err){
                String cause=String.valueOf(err.getMessage());
                main.post(()->{
                    syncing=false;if(isDestroyed()||!code.equals(room))return;
                    boolean denied=cause.equals("HTTP 403");
                    if(!prefs.contains("room")||denied){room="";prefs.edit().remove("room").apply();}
                    syncState=denied?"Room code not recognized":cause.equals("Room full")?"Room full · export a backup":room.isEmpty()?"Connection failed. Check network.":"Pending · retrying automatically";
                    if(manual||denied)message(syncState);if(page==5)render(true);schedule(cause.equals("HTTP 409")?2000:30000);
                });
            }
        }).start();
    }
}

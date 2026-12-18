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
    String query="",focusId="",room="",syncState="";
    LinearLayout root,body,list;ScrollView scroller;Dialog sheet;
    Player draft;Roster data;
    Typeface arena,family;
    FrameLayout stage;
    int lastPage=-1;
    boolean previousBar;
    final int[] typeIds={R.font.geist,R.font.inter,R.font.cal_sans,R.font.manrope,R.font.outfit,R.font.spacegrotesk};
    final String[] typeNames={"Geist","Inter","Cal Sans","Manrope","Outfit","Space Grotesk"};
    final android.util.LruCache<String,Bitmap> photos=new android.util.LruCache<>(30);
    final Board board=new Board(this);
    final Hub hub=new Hub(this);
    final Filters filters=new Filters(this);
    boolean boardFromMore;
    boolean editingRank;
    String rankOrigin="";
    static final String VERSION="1.7.0";
    final Handler main=new Handler(Looper.getMainLooper());
    final Runnable auto=()->sync(false);
    final LinkedHashMap<String,EditText> inputs=new LinkedHashMap<>();
    final int[] medals={R.drawable.bronze,R.drawable.silver,R.drawable.gold,R.drawable.platinum,R.drawable.diamond,R.drawable.ruby};
    static final String[] sorts={"Recently updated","Embark ID","Most games","Rank score","Highest league","Fewest games","Last played"};
    static final String[] pages={"Roster","New player","Player","Settings","Appearance","Storage & sync","About","Field guide","Leaderboard","More"};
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
            board.query=state.getString("rankTerm","");board.offset=state.getInt("rankOffset");board.season=state.getInt("season",12);
            board.fromProfile=state.getBoolean("fromProfile");editingRank=state.getBoolean("editingRank");rankOrigin=state.getString("rankOrigin","");
            filters.restore(state);hub.restore(state);boardFromMore=state.getBoolean("boardFromMore");
            board.mode=state.getString("boardMode","");board.platform=state.getString("platform","crossplay");board.club=state.getBoolean("club");
            query=state.getString("query","");star=state.getBoolean("star");
            if(page==1){
                draft=Player.parse(new JSONObject(state.getString("draft")));draft.put("tag",state.getString("tag",""));
            }
        }catch(Exception ignored){page=0;}
        stage=new FrameLayout(this);setContentView(stage);
        render(false);
        if(state!=null)scroller.post(()->scroller.scrollTo(0,state.getInt("y")));
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);capture();b.putInt("page",page);b.putInt("tab",tab);b.putString("id",focusId);
        b.putString("rankTerm",page==8&&board.input!=null?value(board.input):board.query);b.putInt("season",board.season);b.putInt("rankOffset",board.offset);
        b.putBoolean("fromProfile",board.fromProfile);b.putBoolean("editingRank",editingRank);b.putString("rankOrigin",rankOrigin);
        filters.store(b);hub.store(b);b.putBoolean("boardFromMore",boardFromMore);
        b.putString("boardMode",board.mode);b.putString("platform",board.platform);b.putBoolean("club",board.club);
        b.putString("query",query);b.putBoolean("star",star);b.putInt("y",scroller.getScrollY());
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
        }else if(page==9)hub.back();else if(page==8)go(board.fromProfile?2:boardFromMore?9:0);else if(page>3)go(3);
        else if(page==3&&hub.settingsOrigin){hub.settingsOrigin=false;hub.home();}
        else if(page!=0)go(0);
        else if(tab!=0||!query.isEmpty()||star||filters.active()){reset();render(false);}
        else finish();
    }
    void reset(){query="";star=false;filters.clear();tab=0;limit=36;scrollHome=0;}
    void leaveEditor(){
        draft=null;
        if(editingRank){editingRank=false;focusId=rankOrigin;go(8);}else go(focusId.isEmpty()?0:2);
    }
    void go(int target){
        if(page==0&&target!=0)scrollHome=scroller.getScrollY();
        page=target;render(false);if(page==0&&scrollHome>0)scroller.post(()->scroller.scrollTo(0,scrollHome));
    }
    void capture(){if(page==1&&draft!=null)inputs.forEach((k,e)->draft.put(k,value(e)));}
    void saveLocal(){
        prefs.edit().putString("db",data.encode()).apply();
        dirty=true;schedule(1300);
    }
    void save(Player p){data.save(p);saveLocal();}
    void copy(String s){ClipData clip=ClipData.newPlainText("TF TRACK",s);
        if(s.matches("(?i)[a-f0-9]{32,64}")){PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(flags);}
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);if(Build.VERSION.SDK_INT<33)message("Copied");}
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){message("No browser available");}}
    String listedPlayers(){int n=matches().size();return n+(n==1?" player":" players");}
    void share(String s){if(s.length()>150000){message("Use a file backup for a list this large");return;}startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),s.matches("[0-9A-F]{32}([0-9A-F]{32})?")?"Share invitation":"Share roster"));}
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
        ImageView i=new ImageView(this);if(m==GITHUB||m==DISCORD){i.setImageResource(m==GITHUB?R.drawable.github:R.drawable.discord);i.setImageTintList(ColorStateList.valueOf(color));}else i.setImageDrawable(new Glyph(m,color));i.setLayoutParams(lp(d(size),d(size)));return i;
    }
    ImageView tool(Glyph.Mark m,String title,Runnable act){
        ImageView v=icon(m,c.ink,48);pad(v,11,11);v.setContentDescription(title);touch(v,0,23,0,act);return v;
    }
    TextView button(String title,Glyph.Mark m,boolean primary,Runnable act){
        int fg=primary?c.onAccent:c.ink;
        TextView b=center(title,15,620,fg);b.setMinHeight(d(46));pad(b,12,9);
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
        space(body,14);TextView t=text(title,14,600,c.signal);pad(t,3,0);body.addView(t);space(body,9);
    }
    void description(LinearLayout l,String s){TextView t=text(s,13,420,c.muted);pad(t,4,10);l.addView(t);}
    LinearLayout row(LinearLayout l,Glyph.Mark m,String title,String detail,Glyph.Mark end,Runnable click){
        return row(l,m,title,detail,end,click,null);
    }
    LinearLayout row(LinearLayout l,Glyph.Mark m,String title,String detail,Glyph.Mark end,Runnable click,View badge){
        LinearLayout r=box(true);pad(r,13,10);r.setMinimumHeight(d(49));
        if(m!=null){r.addView(icon(m,m==DISCORD?(dark?0xff99a5ff:0xff4954cc):m==TWITCH?(dark?0xffbc98ff:0xff772ce8):c.signal,21));gap(r,13);}
        LinearLayout labels=box(false);TextView main=text(title,16,550,c.ink);
        main.setMaxLines(2);main.setEllipsize(TextUtils.TruncateAt.END);labels.addView(main);
        if(badge!=null){space(labels,6);labels.addView(badge,lp(H,H));}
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
        p.height=H;p.y=d(12);p.dimAmount=.58f;w.setAttributes(p);Motion.enter(w.getDecorView(),d(36));
    }
    // A second sheet would dismiss the parent form and lose unsaved edits.
    void inlineChoice(LinearLayout parent,Glyph.Mark icon,String title,String[] labels,int selected,java.util.function.IntPredicate change){
        int[] current={selected};
        LinearLayout row=row(parent,icon,title,labels[selected],CHEVRON,null);
        LinearLayout menu=box(false);parent.addView(menu);menu.setVisibility(View.GONE);
        ImageView arrow=(ImageView)row.getChildAt(row.getChildCount()-1);
        touch(row,c.raised,12,0,()->{
            if(menu.getVisibility()==View.VISIBLE){menu.setVisibility(View.GONE);arrow.animate().rotation(0).start();return;}
            keyboardOff();menu.removeAllViews();menu.setVisibility(View.VISIBLE);arrow.animate().rotation(90).start();
            for(int i=0;i<labels.length;i++){
                int k=i;LinearLayout choice=row(menu,null,labels[k],null,k==current[0]?CHECK:null,()->{
                    if(!change.test(k))return;
                    current[0]=k;((TextView)row.getTag()).setText(labels[k]);menu.setVisibility(View.GONE);
                    arrow.animate().rotation(0).start();Motion.pulse(row);
                });
                pad(choice,15,7);choice.setMinimumHeight(d(45));
            }
            Motion.enter(menu,d(8));
        });
    }
    void choice(String title,String[] options,int selected,IntConsumer change){
        LinearLayout l=panel(title);
        if(options.length>=4){
            LinearLayout line=null;
            for(int i=0;i<options.length;i++){
                int k=i;
                if(i%2==0){line=box(true);line.setBaselineAligned(false);l.addView(line);space(l,8);}else gap(line,8);
                TextView cell=center(options[i],14,640,k==selected?c.onAccent:c.ink);cell.setMinHeight(d(49));pad(cell,7,9);
                touch(cell,k==selected?c.accent:c.raised,11,k==selected?0:c.border,()->{close();change.accept(k);});
                line.addView(cell,weight());if(i%2==0&&i==options.length-1)line.addView(new Space(this),weight());
            }
            show();return;
        }
        for(int i=0;i<options.length;i++){
            int k=i;row(l,null,options[i],null,i==selected?CHECK:null,()->{close();change.accept(k);});
        }show();
    }
    void confirm(String title,String message,String yes,Runnable act){
        LinearLayout l=panel(title);description(l,message);space(l,12);
        LinearLayout r=box(true);r.addView(button("Cancel",null,false,this::close),weight());gap(r,10);
        r.addView(button(yes,null,true,()->{close();act.run();}),weight());l.addView(r);show();
    }

    @Override protected void onDestroy(){hub.directory.dispose();hub.web.dispose();super.onDestroy();}
    void render(boolean retain){
        hub.directory.dispose();hub.web.dispose();
        hub.explorer.generation++;keyboardOff();int y=retain&&scroller!=null?scroller.getScrollY():0;
        inputs.clear();theme=prefs.getInt("font",0);
        family=getResources().getFont(typeIds[theme]);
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
            if(getWindow().getInsetsController()!=null)getWindow().getInsetsController().setSystemBarsAppearance(dark?0:light,light);
        }
        else{
            getWindow().setStatusBarColor(c.background);getWindow().setNavigationBarColor(c.background);
            getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        if((page==2||page==8&&board.fromProfile)&&(!data.all.containsKey(focusId)||data.all.get(focusId).gone()))page=0;
        root.requestFocus();
        LinearLayout header=box(true);header.setPadding(d(page==0?16:4),d(4),d(8),d(4));
        if(page==0){
            ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.mark);logo.setBackground(shape(0xffd71538,10,0));
            logo.setScaleType(ImageView.ScaleType.CENTER_CROP);logo.setScaleX(1.04f);logo.setScaleY(1.04f);
            header.addView(logo,lp(d(36),d(36)));gap(header,10);
            header.addView(title("TF TRACK",26,c.ink),weight());
            header.addView(tool(PERSON,"My profile",hub::myProfile));
            header.addView(tool(SETTINGS,"Settings",()->{hub.settingsOrigin=false;go(3);}));
        }else{
            header.addView(tool(BACK,"Back",this::back));
            TextView pageTitle=text(page==1&&data.all.containsKey(draft.id)?"Edit player":page==9?hub.title():pages[page],21,720,c.ink);
            header.addView(pageTitle,weight());
            if(page==8)header.addView(tool(APPS,"Explore players, clubs and more",()->hub.home()));
            if(page==9)hub.actions(header);
            if(page==2){header.addView(tool(SHARE,"Share player",()->shareImage(data.all.get(focusId))));header.addView(tool(EDIT,"Edit player",()->edit(data.all.get(focusId))));}
            if(page==1){TextView done=center("Save",16,700,c.signal);pad(done,15,12);touch(done,c.wash,12,0,this::commit);header.addView(done);}
        }
        root.addView(header);
        scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);
        body=box(false);body.setPadding(d(15),d(5),d(15),d(24));scroller.addView(body,new ScrollView.LayoutParams(W,H));
        root.addView(scroller,new LinearLayout.LayoutParams(W,0,1));
        if(page==0)home();else if(page==1)editor();else if(page==2)profile(data.all.get(focusId));
        else if(page==3)settings();else if(page==4)appearance();else if(page==5)storage();else if(page==6)about();else if(page==8)board.render();else if(page==9)hub.render();else guide();
        boolean bar=page==0||page==8&&!board.fromProfile||page==9&&hub.screen==0;
        if(bar)navigation();
        boolean tabs=bar||previousBar;
        Motion.present(stage,root,!tabs&&page!=lastPage,page<lastPage,d(1));
        if(tabs&&lastPage!=page)Motion.enter(scroller,d(10));
        previousBar=bar;lastPage=page;root.requestFocus();
        if(y>0)scroller.post(()->scroller.scrollTo(0,y));

    }


    FrameLayout banner(String heading,String subtitle,boolean profile){
        return banner(heading,subtitle,profile,profile?"CONTESTANT":"THE FINALS");
    }
    FrameLayout banner(String heading,String subtitle,boolean profile,String kicker){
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
        TextView eyebrow=text(kicker,11,800,0xffffe0e6);eyebrow.setLetterSpacing(.16f);label.addView(eyebrow);
        TextView head=title(heading,profile?32:42,Color.WHITE);single(head);head.setHorizontallyScrolling(false);head.setAutoSizeTextTypeUniformWithConfiguration(16,profile?32:42,1,2);
        label.addView(head,lp(W,d(profile?44:51)));space(label,3);
        TextView sub=text(subtitle,13,600,Color.WHITE);single(sub);label.addView(sub);
        frame.addView(label,new FrameLayout.LayoutParams(d(199),W));return frame;
    }
    void home(){
        int fav=0;for(Player p:data.active())if(p.favorite())fav++;
        body.addView(banner(tab==0?"Roster":"History",data.active().size()+(data.active().size()==1?" player   /   ":" players   /   ")+fav+" starred",false),lp(W,d(91)));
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
        TextView all=text(filters.active()?"Filters  ·  "+filters.count():star?"Starred":tab==1?"Latest sessions":sorts[sort],14,650,c.ink);single(all);
        touch(all,0,8,0,this::filters);all.setMinHeight(d(46));bar.addView(all,weight());
        LinearLayout tools=box(true);bar.addView(tools);
        Glyph.Mark[] icons={star?SAVED:STAR,CARDS,APPS,LIST};
        String[] actions={"Starred only","Cards","Grid","List"};
        for(int i=0;i<(tab==0?4:1);i++){
            int index=i;
            ImageView b=tool(icons[i],actions[i],()->{
                if(index==0)star=!star;else {mode=index-1;prefs.edit().putInt("view",mode).apply();}
                render(true);Motion.enter(list,d(10));
            });
            boolean selected=i==0?star:mode==i-1;
            b.setSelected(selected);pad(b,11,11);b.setColorFilter(selected?(i==0?0xffffb93d:c.signal):c.muted);
            b.setBackground(null);
            if(i==1){View rule=new View(this);rule.setBackgroundColor(c.border);tools.addView(rule,lp(d(1),d(21)));}tools.addView(b,lp(d(40),d(40)));
        }
        bar.setMinimumHeight(d(48));
        body.addView(bar);list=box(false);body.addView(list);refresh();
    }
    void quickAdd(){
        if(tab==0){edit(null);return;}
        LinearLayout panel=panel("Log a session");
        if(data.active().isEmpty())row(panel,PLUS,"Add a player first",null,CHEVRON,()->{close();edit(null);});
        for(Player player:data.active())row(panel,PERSON,player.tag(),discord(player),CHEVRON,()->{close();log(player);});
        show();
    }
    void navigation(){
        LinearLayout nav=box(true);nav.setBaselineAligned(false);pad(nav,4,2);nav.setBackground(shape(c.surface,16,c.border));
        String[] titles={"Roster","History","Ranks","More"};
        Glyph.Mark[] glyphs={TEAM,CLOCK,TROPHY,APPS};
        int active=page==8?2:page==9?3:tab;
        for(int i=0;i<4;i++){
            int k=i;int color=active==i?c.signal:c.muted;
            LinearLayout b=box(false);b.setGravity(Gravity.CENTER);ImageView mark=icon(glyphs[i],color,21);b.addView(mark);space(b,1);
            TextView label=center(titles[i],12,650,color);label.setMaxLines(1);label.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,2);b.addView(label,lp(W,d(18)));b.setMinimumHeight(d(46));b.setSelected(i==active);
            touch(b,0,12,0,()->{
                if(active==k){scroller.smoothScrollTo(0,0);return;}
                if(k==3){hub.home();return;}if(k==2){board.open("",false);return;}
                tab=k;limit=36;scrollHome=0;go(0);Motion.enter(body,d(14));
            });nav.addView(b,new LinearLayout.LayoutParams(0,d(48),1));
        }
        LinearLayout dock=box(true);pad(dock,10,5);dock.addView(nav,weight());
        if(page==0){
            FrameLayout layer=new FrameLayout(this);
            root.removeView(scroller);layer.addView(scroller,new FrameLayout.LayoutParams(W,W));
            body.setPadding(d(15),d(5),d(15),d(78));
            ImageView add=icon(PLUS,c.onAccent,48);pad(add,12,12);add.setContentDescription(tab==0?"Add player":"Log session");
            touch(add,c.accent,17,0,this::quickAdd);add.setElevation(d(5));
            FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(d(49),d(49),Gravity.BOTTOM|Gravity.END);
            bounds.setMarginEnd(d(17));bounds.bottomMargin=d(8);layer.addView(add,bounds);
            root.addView(layer,new LinearLayout.LayoutParams(W,0,1));
        }
        root.addView(dock,lp(W,H));
    }
    void filters(){filters.open();}
    ArrayList<Player> matches(){
        ArrayList<Player> rows=data.active();
        String q=query.trim().toLowerCase(Locale.ROOT).replaceFirst("^@","");
        rows.removeIf(p->star&&!p.favorite()||!q.isEmpty()&&!p.matches(q)
            ||!filters.include(p));
        rows.sort((a,b)->Filters.order(a,b,sort));return rows;
    }
    void refresh(){
        if(list==null)return;list.removeAllViews();
        ArrayList<Player> rows=matches();
        if(tab==1){
            TreeMap<String,Player> timeline=new TreeMap<>(Collections.reverseOrder());
            for(Player p:rows)for(String k:p.logs())if(filters.session(p.get(k)))timeline.put(k,p);
            int n=0;for(String k:timeline.keySet()){if(++n>limit)break;historyRow(list,timeline.get(k),k,true);}
            if(n==0){if(filters.active()||star||!query.isEmpty()){empty("No matching sessions","Try another mode or keyword.");list.addView(button("Clear filters",REFRESH,false,()->{reset();tab=1;render(false);}));}else empty("No sessions yet","Tap + to log a session with a player.");}more(timeline.size());return;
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
        Bitmap face=face(p);
        if(face!=null){ImageView i=new ImageView(this);i.setBackground(shape(c.raised,12,0));i.setClipToOutline(true);i.setScaleType(ImageView.ScaleType.CENTER_CROP);i.setImageBitmap(face);return i;}
        int index=Math.floorMod(p.tag().hashCode(),6);int color=dark?new int[]{0xffff7688,0xffffca60,0xff6ec9ff,0xffc2a1ff,0xff84e2b8,0xffffa073}[index]:Palette.day[index];
        TextView letter=title(p.tag().substring(0,p.tag().offsetByCodePoints(0,1)),size*2/3,color);letter.setGravity(Gravity.CENTER);
        letter.setBackground(shape(Motion.blend(c.surface,color,.14f),11,0));return letter;
    }
    String discord(Player p){String u=p.get("user");return u.isEmpty()?p.get("display").isEmpty()?"No Discord":p.get("display"):"@"+u;}
    Bitmap face(Player p){
        String raw=p.get("photo");if(raw.isEmpty())return null;
        Bitmap cached=photos.get(raw);if(cached!=null)return cached;
        try{
            byte[] bytes=Base64.getDecoder().decode(raw);
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);if(o.outWidth>192||o.outHeight>192)return null;
            Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(b!=null)photos.put(raw,b);return b;
        }catch(Exception ignored){return null;}
    }
    void favorite(Player p){Player v=p.copy();v.put("favorite",v.favorite()?"":"yes");save(v);render(true);}
    LinearLayout playerCard(Player p){
        boolean grid=mode==1,compact=mode==2;
        LinearLayout tile=box(false);tile.setPadding(d(11),d(compact?4:9),d(6),d(compact?4:10));
        touch(tile,c.surface,14,c.border,()->view(p));
        LinearLayout top=box(true);int size=compact?32:38;top.addView(avatar(p,size),lp(d(size),d(size)));gap(top,11);
        LinearLayout who=box(false);TextView name=text(p.tag(),grid?15:17,720,c.ink);name.setContentDescription(p.tag());
        who.addView(name);space(who,3);String contact=discord(p);
        if(!grid&&!compact&&!p.get("display").isEmpty()&&!p.get("user").isEmpty())contact=p.get("display")+"  ·  "+contact;
        TextView user=text(contact,13,470,c.muted);single(user);
        LinearLayout handle=box(true);if(!p.get("user").isEmpty()||!p.get("display").isEmpty()){
            handle.addView(icon(DISCORD,dark?0xff9ca9ff:0xff505cd6,15));gap(handle,5);}
        handle.addView(user,weight());who.addView(handle);
        if(!grid)top.addView(who,weight());else top.addView(new Space(this),weight());
        ImageView fav=tool(p.favorite()?SAVED:STAR,p.favorite()?"Unstar":"Star",()->favorite(p));
        fav.setColorFilter(p.favorite()?0xffffbb36:c.muted);pad(fav,12,12);fav.setLayoutParams(lp(d(44),d(44)));top.addView(fav);
        tile.addView(top);if(grid){space(tile,7);tile.addView(who);}
        if(!compact){
            Flow f=new Flow();int count=0;
            for(int i:new int[]{0,1,3,2,4,5})for(String v:p.tags(i))if(count++<(grid?2:4))f.addView(tag(v,i));
            if(count>0){space(tile,6);tile.addView(f);}
            if(p.games()>0||!p.get("points").isEmpty()||!p.tags(6).isEmpty()){
                space(tile,8);String rank=p.tags(6).isEmpty()?"":p.tags(6).get(0)+"   /   ";
                LinearLayout line=box(true);tile.addView(line);
                int medal=p.tags(6).isEmpty()?0:badge(p.tags(6).get(0));
                if(medal!=0){ImageView badge=new ImageView(this);badge.setImageResource(medal);line.addView(badge,lp(d(24),d(24)));gap(line,6);}
                line.addView(text(rank+p.games()+(p.games()==1?" game":" games")+(p.get("points").isEmpty()?"":"   /   "+points(p.get("points"))+" RS"),12,600,c.muted),weight());
            }
        }
        return tile;
    }
    String points(String s){return java.text.NumberFormat.getIntegerInstance(Locale.US).format(number(s));}
    TextView tag(String v,int group){
        int color=dark?new int[]{0xff75e9c1,0xff91bfff,0xffcaadff,0xffffd170,0xfff8aab7,0xffffaa84,0xffd2b3ff}[group]:
            new int[]{0xff006345,0xff18519c,0xff723eb8,0xff805400,0xffb51b40,0xff9b4012,0xff6835b1}[group];
        if(v.matches("(?i)bad|.*trash|toxic|ego|needs practice|impatient|inconsistent"))color=c.signal;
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
    void edit(Player p){editingRank=false;draft=p==null?new Player():p.copy();focusId=p==null?"":p.id;go(1);}
    TextView chip(String label,boolean selected,Runnable click){
        TextView v=text(label,14,600,selected?c.onAccent:c.ink);
        v.setMinHeight(d(43));pad(v,12,8);v.setSelected(selected);
        int res=badge(label);
        if(res!=0){Drawable medal=getDrawable(res);medal.setBounds(0,0,d(25),d(25));v.setCompoundDrawables(medal,null,null,null);v.setCompoundDrawablePadding(d(6));}
        touch(v,selected?c.accent:c.raised,10,selected?0:c.border,click);return v;
    }
    String category(String k){return k.startsWith("extra:")?k.substring(6):GROUPS[Arrays.asList(FIELDS).indexOf(k)-8];}
    List<String> values(String k){String s=draft.get(k);return s.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(s.split(SEP)));}
    Set<String> savedOptions(String k){return new TreeSet<>(prefs.getStringSet(k,Collections.emptySet()));}
    void pickRow(LinearLayout group,String k){
        List<String> active=values(k);LinearLayout r=box(false);pad(r,13,11);
        LinearLayout top=box(true);top.addView(text(category(k),15,625,c.ink),weight());
        if(active.isEmpty()){top.addView(text("Select",13,530,c.muted));gap(top,4);}
        top.addView(icon(CHEVRON,c.muted,19));r.addView(top);
        if(!active.isEmpty()){
            Flow f=new Flow();int i=k.startsWith("extra:")?2:Arrays.asList(FIELDS).indexOf(k)-8;
            for(String v:active)f.addView(tag(v,i));space(r,7);r.addView(f);
        }
        r.setMinimumHeight(d(51));r.setGravity(Gravity.CENTER_VERTICAL);
        touch(r,0,11,0,()->options(k));group.addView(r);
    }
    void options(String k){
        boolean extra=k.startsWith("extra:");
        LinearLayout l=panel(category(k));int i=Arrays.asList(FIELDS).indexOf(k)-8;
        Set<String> base=new LinkedHashSet<>();if(!extra)base.addAll(Arrays.asList(PRESETS[i]));
        Set<String> choices=new LinkedHashSet<>(base);
        choices.addAll(savedOptions("labels."+k));
        for(Player p:data.active())if(!p.get(k).isEmpty())choices.addAll(Arrays.asList(p.get(k).split(SEP)));
        choices.removeAll(savedOptions("hidden."+k));choices.addAll(values(k));
        Flow flow=new Flow();l.addView(flow);
        for(String label:choices){
            if(label.isEmpty())continue;
            TextView t=chip(label,values(k).contains(label),()->{});
            t.setOnClickListener(v->{
                List<String> set=values(k);boolean on=!set.remove(label);if(on)set.add(label);
                draft.put(k,String.join(SEP,set));v.setSelected(on);
                int from=on?c.raised:c.accent,to=on?c.accent:c.raised;
                GradientDrawable g=shape(from,10,0);v.setBackground(g);t.setTextColor(on?c.onAccent:c.ink);
                android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofArgb(from,to);
                anim.addUpdateListener(a->g.setColor((int)a.getAnimatedValue()));anim.setDuration(230);anim.start();Motion.pulse(v);
            });
            if(!base.contains(label))t.setOnLongClickListener(v->{
                confirm("Remove option?","Remove “"+label+"” from this player and your suggestions. Other profiles keep their saved tags.","Remove",()->{
                    List<String> active=values(k);active.remove(label);draft.put(k,String.join(SEP,active));
                    remember(k,label,false);render(true);options(k);
                });
                sheet.setOnDismissListener(ignore->{if(!isDestroyed()&&page==1&&(sheet==null||!sheet.isShowing()))render(true);});
                return true;
            });
            flow.addView(t);
        }
        if(choices.size()>base.size())description(l,"Hold a custom tag to remove it.");
        space(l,14);LinearLayout row=box(true);
        EditText custom=input("New option","",InputType.TYPE_CLASS_TEXT,70);custom.setBackground(shape(c.raised,11,0));row.addView(custom,weight());gap(row,8);
        Runnable add=()->{
            String v=value(custom);if(v.isEmpty())return;
            List<String> tags=values(k);if(!tags.contains(v))tags.add(v);draft.put(k,String.join(SEP,tags));
            if(!base.contains(v))remember(k,v,true);
            close();options(k);
        };
        row.addView(tool(PLUS,"Add custom option",add));l.addView(row);
        custom.setImeOptions(6);custom.setOnEditorActionListener((v,a,e)->{if(a!=6)return false;add.run();return true;});
        if(extra)row(l,TRASH,"Remove field",null,null,()->confirm("Remove field?","Remove this field from the current draft and new player forms. Other saved profiles keep it.","Remove",()->{
            draft.put(k,"");Set<String> fields=savedOptions("customFields");fields.remove(k);
            prefs.edit().putStringSet("customFields",fields).apply();render(true);
        }));
        space(l,12);l.addView(button("Done",CHECK,true,()->{
            if(!value(custom).isEmpty()){
                List<String> tags=values(k);if(!tags.contains(value(custom)))tags.add(value(custom));draft.put(k,String.join(SEP,tags));
                if(!base.contains(value(custom)))remember(k,value(custom),true);
            }
            close();render(true);
        }));
        View currentRoot=root;
        sheet.setOnCancelListener(dialog->{if(page==1&&currentRoot==root&&!isDestroyed())render(true);});
        LinearLayout panelTitle=(LinearLayout)l.getChildAt(0);
        panelTitle.getChildAt(1).setOnClickListener(v->{close();render(true);});
        show();
    }
    void remember(String k,String v,boolean add){
        Set<String> labels=savedOptions("labels."+k),hidden=savedOptions("hidden."+k);
        if(add){labels.add(v);hidden.remove(v);}else{labels.remove(v);hidden.add(v);}
        prefs.edit().putStringSet("labels."+k,labels).putStringSet("hidden."+k,hidden).apply();
    }
    void newField(){
        LinearLayout l=panel("New field");EditText input=input("Field name, e.g. Playstyle","",InputType.TYPE_CLASS_TEXT,42);
        input.setBackground(shape(c.raised,11,0));l.addView(input);space(l,12);
        l.addView(button("Create field",PLUS,true,()->{
            String name=value(input);if(name.isEmpty())return;
            for(String g:GROUPS)if(g.equalsIgnoreCase(name)){input.setError("Field already exists");return;}
            String key="extra:"+name;Set<String> fields=savedOptions("customFields");
            for(String existing:fields)if(existing.equalsIgnoreCase(key)){input.setError("Field already exists");return;}
            fields.add(key);prefs.edit().putStringSet("customFields",fields).apply();close();render(true);options(key);
        }));show();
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
        field(info,"tag","Embark ID  ·  Name#0000",90);
        LinearLayout identity=box(true);identity.addView(icon(DISCORD,dark?0xff9ca9ff:0xff505cd6,22));gap(identity,8);
        identity.addView(text("Discord",16,650,c.ink),weight());
        TextView pic=text(face(draft)==null?"Add photo":"Change photo",14,630,c.signal);pad(pic,5,12);touch(pic,0,8,0,this::choosePhoto);identity.addView(pic);
        if(face(draft)!=null){gap(identity,7);identity.addView(avatar(draft,34),lp(d(34),d(34)));}
        info.addView(identity);space(info,6);
        field(info,"user","Discord username",100);field(info,"display","Display name",100);
        LinearLayout discord=box(true);info.addView(discord);
        LinearLayout col=box(false);discord.addView(col,weight());field(col,"discord","Profile link or user ID",190);
        gap(discord,6);TextView find=text("Fetch",14,700,c.signal);pad(find,8,14);touch(find,0,10,0,this::fetch);discord.addView(find);
        space(body,12);LinearLayout review=card(body);
        for(int i=0;i<3;i++){if(i!=0)rule(review);pickRow(review,key(i));}
        space(body,12);LinearLayout build=card(body);
        for(int i=3;i<7;i++){if(i>3)rule(build);pickRow(build,key(i));}
        space(body,12);LinearLayout extra=card(body);
        Set<String> extras=savedOptions("customFields");extras.addAll(draft.extras());
        for(String k:extras){pickRow(extra,k);rule(extra);}
        row(extra,PLUS,"Add custom field",null,null,this::newField);
        LinearLayout stats=block("Record");
        LinearLayout metrics=box(true);stats.addView(metrics);
        for(String k:new String[]{"games","points"}){
            LinearLayout part=box(false);metrics.addView(part,weight());part.addView(text(k.equals("games")?"Prior games":"Rank score",13,550,c.muted));space(part,6);
            field(part,k,"0",7);if(k.equals("games"))gap(metrics,9);
        }
        if(draft.logs().size()>0)description(stats,"Logged sessions count separately.");
        field(block("Notes"),"notes","Anything worth remembering?",1500);
        space(body,14);body.addView(button("Save player",CHECK,true,this::commit));
    }
    void choosePhoto(){
        capture();
        Runnable browse=()->{close();try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),12);}catch(Exception e){message("Photo picker unavailable");}};
        if(face(draft)==null){browse.run();return;}
        LinearLayout l=panel("Profile photo");row(l,PERSON,"Choose photo",null,OPEN,browse);
        row(l,TRASH,"Remove photo",null,null,()->{draft.put("photo","");close();render(true);});show();
    }
    void fetch(){
        capture();String raw=draft.get("discord");String id=discordId(raw);
        if(id.isEmpty()){
            String user=(raw.isEmpty()?draft.get("user"):raw).replaceFirst("^@","");
            if(user.matches("[a-zA-Z0-9_.]{2,32}")){
                inputs.get("user").setText(user);inputs.get("discord").setText("");
                for(Player p:data.active())if(!draft.id.equals(p.id)&&user.equalsIgnoreCase(p.get("user"))&&(!p.get("display").isEmpty()||face(p)!=null)){
                    capture();draft.put("display",p.get("display"));draft.put("photo",p.get("photo"));
                    draft.put("discord",p.get("discord"));render(true);message("Matched a saved Discord profile");return;
                }
            }
            message("No saved match. Online lookup needs a Discord link or user ID.");return;
        }
        Player target=draft;
        confirm("Look up Discord?","Lanyard checks the numeric ID for participating users. The photo comes from Discord.","Fetch",()->{
            message("Looking up profile…");
            new Thread(()->{
                try{
                    JSONObject u=Cloud.request("https://api.lanyard.rest/v1/users/"+id,null).getJSONObject("data").getJSONObject("discord_user");
                    if(!u.getString("id").equals(id))throw new IOException();
                    String name=u.getString("username"),display=u.isNull("global_name")?name:u.getString("global_name");
                    String photo=Media.avatar(id,u.optString("avatar",""));
                    main.post(()->{if(page==1&&target==draft&&!isDestroyed()&&discordId(value(inputs.get("discord"))).equals(id)){
                        inputs.get("user").setText(name);inputs.get("display").setText(display);capture();if(!photo.isEmpty()){draft.put("photo",photo);render(true);}message(photo.isEmpty()?"Discord names added":"Discord profile added");
                    }});
                }catch(Exception e){main.post(()->message("Profile unavailable. Enter the names manually."));}
            }).start();
        });
    }
    void commit(){
        capture();if(!Explorer.exact(draft.tag())){inputs.get("tag").setError("Use Name#0000 including all four digits");scroller.smoothScrollTo(0,0);return;}
        Player other=data.byTag(draft.tag());
        if(other!=null&&!draft.id.equals(other.id)){message("This Embark ID is already saved");return;}
        for(String k:draft.fields.keySet())if(!k.equals("photo")&&draft.get(k).length()>5000){message("Too many tags in one field");return;}
        draft.put("user",draft.get("user").replaceFirst("^@",""));
        for(String k:new String[]{"games","points"})if(!draft.get(k).matches("[0-9]{0,7}")){message("Use digits for games and points");return;}
        save(draft);editingRank=false;boolean fresh=focusId.isEmpty();focusId=draft.id;draft=null;
        if(fresh){reset();go(0);}else go(2);message("Player saved");
    }
    String date(long millis){return DateTimeFormatter.ofPattern("MMM d, yyyy  ·  HH:mm",Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));}
    void historyRow(LinearLayout parent,Player p,String k,boolean timeline){
        String[] parts=p.get(k).split(SEP,2);
        String sessionMode=Filters.mode(p.get(k));
        boolean labeled=!sessionMode.equals("Unspecified");
        String details=parts.length>1?parts[1]:"";
        if(labeled)details=details.substring(sessionMode.length()+2).trim();
        String note=(details.isEmpty()?"":details+"\n")+date(Long.parseLong(k.split(":")[1]));
        String games=parts[0]+(parts[0].equals("1")?" game":" games");
        row(card(parent),CALENDAR,timeline?p.tag()+"  /  "+games:games,note,timeline?CHEVRON:MORE,()->{
            if(timeline)view(p);else{
                LinearLayout l=panel(games);if(labeled)l.addView(tag(sessionMode,1),lp(H,H));description(l,note);
                row(l,TRASH,"Remove session",null,null,()->confirm("Remove session?",games+" will be subtracted from the total.","Remove",()->{
                    Player x=p.copy();x.put(k,"");save(x);render(true);
                }));show();
            }
        },labeled?tag(sessionMode,1):null);
        space(parent,8);
    }
    void log(Player p){
        LinearLayout l=panel("Log games");
        int[] chosen={Math.max(0,Arrays.asList(Stats.MODES).indexOf(prefs.getString("gameMode",Stats.MODES[0])))};
        inlineChoice(l,TROPHY,"Game mode",Stats.MODES,chosen[0],i->{chosen[0]=i;return true;});space(l,10);
        EditText count=input("Number of games","1",InputType.TYPE_CLASS_NUMBER,4);count.setBackground(shape(c.raised,11,0));count.selectAll();l.addView(count);space(l,9);
        EditText note=input("Session notes","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,600);note.setBackground(shape(c.raised,11,0));l.addView(note);space(l,14);
        ZonedDateTime[] when={ZonedDateTime.now()};
        TextView date=button(date(System.currentTimeMillis()),CALENDAR,false,()->{});
        date.setOnClickListener(v->{LocalDate today=when[0].toLocalDate();
            DatePickerDialog dialog=new DatePickerDialog(this,dialogStyle(),(datePicker,y,m,d)->{
                when[0]=ZonedDateTime.of(LocalDate.of(y,m+1,d),when[0].toLocalTime(),ZoneId.systemDefault());
                date.setText(date(when[0].toInstant().toEpochMilli()));
            },today.getYear(),today.getMonthValue()-1,today.getDayOfMonth());dialog.getDatePicker().setMaxDate(System.currentTimeMillis());dialog.getDatePicker().setMinDate(1000000000000L);dialog.show();
        });
        l.addView(date);space(l,12);
        l.addView(button("Save session",CHECK,true,()->{
            int n=number(value(count));if(n<1){count.setError("Enter a positive number");return;}
            String game=Stats.MODES[chosen[0]];prefs.edit().putString("gameMode",game).apply();Player x=p.copy();x.put("log:"+when[0].toInstant().toEpochMilli()+":"+UUID.randomUUID(),n+SEP+"["+game+"]"+(value(note).isEmpty()?"":" "+value(note)));save(x);close();render(true);
        }));show();
    }
    LinearLayout summary(Player p){
        LinearLayout stats=box(true);stats.setBackground(shape(c.surface,14,c.border));pad(stats,8,14);
        String[] labels={"Games","Rank score","Rank"};
        String[] values={""+p.games(),p.get("points").isEmpty()?"—":points(p.get("points")),p.tags(6).isEmpty()?"—":p.tags(6).get(0)};
        for(int i=0;i<3;i++){
            LinearLayout col=box(false);stats.addView(col,weight());
            if(i>0)col.setPadding(d(2),0,d(2),0);
            TextView t=center(values[i],16,710,c.ink);
            if(i==2&&badge(values[i])!=0){Drawable medal=getDrawable(badge(values[i]));medal.setBounds(0,0,d(20),d(20));t.setCompoundDrawables(medal,null,null,null);t.setCompoundDrawablePadding(d(3));}t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);col.addView(t);space(col,3);col.addView(center(labels[i],12,550,c.muted));
        }
        return stats;
    }
    void trait(LinearLayout parent,String label,List<String> items,int group){
        if(items.isEmpty())return;
        if(parent.getChildCount()!=0)rule(parent);
        LinearLayout row=box(true);pad(row,13,12);row.addView(text(label,13,560,c.muted),lp(d(97),H));
        Flow flow=new Flow();
        for(String value:items){
            TextView v=tag(value,group);int medal=group==6?badge(value):0;
            if(medal!=0){Drawable g=getDrawable(medal);g.setBounds(0,0,d(23),d(23));v.setCompoundDrawables(g,null,null,null);v.setCompoundDrawablePadding(d(5));}
            flow.addView(v);
        }
        row.addView(flow,weight());parent.addView(row);
    }
    void traits(LinearLayout parent,Player p){
        LinearLayout r=card(parent);
        for(int i=0;i<7;i++)if(i!=6||p.tags(i).size()>1)trait(r,GROUPS[i],p.tags(i),i);
        for(String k:p.extras())trait(r,k.substring(6),Arrays.asList(p.get(k).split(SEP)),2);
        if(r.getChildCount()==0)r.setVisibility(View.GONE);else {int index=parent.indexOfChild(r);TextView t=title("Player report",22,c.ink);pad(t,0,10);parent.addView(t,index);}
    }
    LinearLayout profileName(Player p,boolean controls){
        LinearLayout r=box(true);pad(r,3,10);
        r.addView(avatar(p,43),lp(d(43),d(43)));gap(r,10);
        LinearLayout col=box(false);col.addView(text(p.tag(),17,720,c.ink));
        if(!p.get("user").isEmpty()||!p.get("display").isEmpty()){
            LinearLayout id=box(true);id.addView(icon(DISCORD,dark?0xff9da8ff:0xff5056cb,16));gap(id,5);
            id.addView(text((p.get("display").isEmpty()?"":p.get("display"))+(p.get("user").isEmpty()?"":"  @"+p.get("user")),13,470,c.muted),weight());
            space(col,4);col.addView(id);
        }
        r.addView(col,weight());
        if(controls){
            r.addView(tool(COPY,"Copy Embark ID",()->copy(p.tag())));
            ImageView star=tool(p.favorite()?SAVED:STAR,"Toggle favorite",()->favorite(p));if(p.favorite())star.setColorFilter(0xffffbe44);r.addView(star);
        }
        return r;
    }
    void profile(Player p){
        String build=String.join(" / ",p.tags(3));
        body.addView(banner(p.tag(),build.isEmpty()?"THE FINALS   /   TF TRACK":build,true),lp(W,d(105)));
        body.addView(profileName(p,true));body.addView(summary(p));traits(body,p);
        String id=discordId(p.get("discord"));
        if(!id.isEmpty()||!p.get("user").isEmpty()){
            space(body,10);LinearLayout l=card(body);
            row(l,DISCORD,id.isEmpty()?"Copy Discord username":"Open Discord profile",null,id.isEmpty()?COPY:OPEN,()->{
                if(id.isEmpty())copy(p.get("user"));else open("https://discord.com/users/"+id);
            });
        }
        if(!Explorer.exact(p.tag()))row(card(body),EDIT,"Complete Embark ID","Add the missing four-digit code",CHEVRON,()->edit(p));
        if(!p.get("notes").isEmpty())block("Notes").addView(text(p.get("notes"),15,460,c.ink));
        space(body,12);LinearLayout actions=box(true);body.addView(actions);
        actions.addView(button("Ranks",TROPHY,false,()->board.open(p.tag(),true)),weight());gap(actions,8);
        actions.addView(button("Log games",PLUS,true,()->log(p)),new LinearLayout.LayoutParams(0,H,1.25f));
        heading("Session history");if(p.logs().isEmpty())description(body,"Log your first session to start a timeline.");
        for(String k:p.logs())historyRow(body,p,k,false);
        row(body,TRASH,"Delete player",null,null,()->confirm("Delete player?","Remove "+p.tag()+" and their history from this roster and linked devices?","Delete",()->{
            Player x=p.copy();x.put("removed","yes");save(x);go(0);
        }));
    }
    Bitmap cardImage(Player p,boolean[] flags){
        LinearLayout layout=new Pass(this,p,flags[2]).layout(flags);
        int width=d(372);layout.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int height=layout.getMeasuredHeight();layout.layout(0,0,width,height);
        float scale=Math.min(1080f/width,6000f/height);
        Bitmap image=Bitmap.createBitmap(Math.max(1,Math.round(width*scale)),Math.round(height*scale),Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.scale(scale,scale);layout.draw(canvas);return image;
    }
    void shareImage(Player p){
        if(!Explorer.exact(p.tag())){message("Add the four-digit code before sharing");edit(p);return;}
        LinearLayout l=panel("Share player card");ImageView preview=new ImageView(this);preview.setAdjustViewBounds(true);
        preview.setMaxHeight(d(302));preview.setScaleType(ImageView.ScaleType.FIT_CENTER);l.addView(preview,lp(W,H));
        boolean[] flags=new boolean[15];Arrays.fill(flags,true);flags[0]=flags[2]=flags[14]=false;flags[1]=prefs.getBoolean("shareContact",true);
        Bitmap[] bitmap={null};
        Runnable refresh=()->{bitmap[0]=cardImage(p,flags);preview.setImageBitmap(bitmap[0]);};
        refresh.run();space(l,10);
        l.addView(segments(new String[]{"Arena","After dark"},0,i->{flags[2]=i==1;refresh.run();}));space(l,7);
        l.addView(segments(new String[]{"Compact","Spotlight"},0,i->{flags[14]=i==1;refresh.run();}));
        description(l,"Include on card");Flow checks=new Flow();l.addView(checks);
        for(int i:new int[]{3,4,5,1,13,6,7,8,9,10,11,12,0}){
            if(i==0&&p.get("notes").isEmpty()||i==1&&p.get("user").isEmpty()&&p.get("display").isEmpty()
               ||i==13&&(face(p)==null||p.get("user").isEmpty()&&p.get("display").isEmpty())||i>=6&&i<=11&&p.tags(i-6).isEmpty()||i==12&&p.extras().isEmpty())continue;
            int k=i;String label=i>=6&&i<=11?GROUPS[i-6]:i==12?"Custom fields":i==13?"Discord photo":new String[]{"Notes","Discord","","Rank","Score","Games"}[i];
            TextView opt=chip(label,flags[i],()->{});checks.addView(opt);
            opt.setOnClickListener(v->{flags[k]=!flags[k];opt.setTextColor(flags[k]?c.onAccent:c.ink);opt.setBackground(shape(flags[k]?c.accent:c.raised,10,0));refresh.run();});
        }
        space(l,12);
        l.addView(button("Share image",SHARE,true,()->{
            close();sendImage(bitmap[0]);
        }));show();
    }
    void sendImage(Bitmap image){
        new Thread(()->{
                try{
                    File dir=getCacheDir();File[] files=dir.listFiles();
                    if(files!=null)for(File f:files)if(f.getName().startsWith("tf-")&&f.getName().endsWith(".png")&&System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
                    File file=new File(dir,"tf-"+UUID.randomUUID()+".png");
                    try(FileOutputStream out=new FileOutputStream(file)){if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();}
                    Uri uri=Uri.parse("content://"+getPackageName()+".cards/"+file.getName());
                    main.post(()->{
                        if(isDestroyed())return;
                        Intent send=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri);
                        send.setClipData(ClipData.newUri(getContentResolver(),"TF TRACK",uri));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(send,"Share player card"));
                    });
                }catch(Exception e){main.post(()->message("Couldn’t create card"));}
            }).start();
    }
    void settings(){
        LinearLayout l=card(body);
        row(l,PALETTE,"Appearance",Palette.titles[prefs.getInt("hue",0)]+"  /  "+typeNames[theme],CHEVRON,()->go(4));
        rule(l);row(l,CLOUD,"Storage & sync",room.isEmpty()?"On this device":"Shared roster",CHEVRON,()->go(5));
        heading("Preferences");l=card(body);
        row(l,REFRESH,"Roster sync",syncLabel(),CHEVRON,()->choice("Check for remote edits",intervals,prefs.getInt("cadence",0),i->{
            prefs.edit().putInt("cadence",i).apply();schedule(dirty?1300:frequency());render(true);
        }));rule(l);
        String[] layouts={"Cards","Grid","List"};
        row(l,CARDS,"Roster layout",layouts[mode],CHEVRON,()->choice("Roster layout",layouts,mode,i->{mode=i;prefs.edit().putInt("view",i).apply();render(true);}));
        rule(l);row(l,DISCORD,"Discord on shared cards",prefs.getBoolean("shareContact",true)?"Shown by default":"Hidden by default",CHEVRON,()->{
            prefs.edit().putBoolean("shareContact",!prefs.getBoolean("shareContact",true)).apply();render(true);
        });
        heading("Tools");l=card(body);
        row(l,COPY,"Paste player notes",null,CHEVRON,this::pasteNotes);
        rule(l);row(l,SHARE,"Share current list",listedPlayers(),OPEN,this::shareList);
        heading("Support");l=card(body);
        row(l,NOTE,"Field guide",null,CHEVRON,()->go(7));rule(l);
        row(l,REFRESH,"Check for updates","TF TRACK "+VERSION,null,this::updates);rule(l);
        row(l,GITHUB,"About TF TRACK","Created by w-rakeeb",CHEVRON,()->go(6));
    }
    void appearance(){
        body.addView(banner("Arena","TF TRACK   /   Preview",false),lp(W,d(94)));
        heading("Display");body.addView(segments(new String[]{"System","Light","Dark"},prefs.getInt("mode",2),k->{
            prefs.edit().putInt("mode",k).apply();main.postDelayed(()->{if(page==4&&!isDestroyed())render(true);},290);
        }));
        heading("Accent");LinearLayout palette=card(body);pad(palette,10,10);
        for(int row=0;row<2;row++){
            LinearLayout line=box(true);palette.addView(line);if(row==0)space(palette,8);
            for(int col=0;col<3;col++){
                int k=row*3+col;boolean selected=prefs.getInt("hue",0)==k;
                LinearLayout option=box(false);option.setGravity(Gravity.CENTER);pad(option,3,8);
                ImageView dot=icon(CHECK,k==0?Color.WHITE:0xff121416,27);pad(dot,5,5);
                if(!selected)dot.setImageDrawable(null);dot.setBackground(shape(Palette.hues[k],16,0));option.addView(dot);
                space(option,5);option.addView(center(Palette.titles[k],12,610,c.ink));
                touch(option,selected?c.wash:c.surface,11,selected?c.signal:0,()->{
                    prefs.edit().putInt("hue",k).apply();render(true);
                });option.setSelected(selected);if(col!=0)gap(line,6);line.addView(option,weight());
            }
        }
        heading("Typeface");
        for(int row=0;row<3;row++){
            LinearLayout line=box(true);body.addView(line);space(body,8);
            for(int col=0;col<2;col++){
                int k=row*2+col;boolean selected=k==theme;LinearLayout option=box(true);pad(option,11,14);
                TextView name=text(typeNames[k],15,600,c.ink);name.setTypeface(weighted(getResources().getFont(typeIds[k]),600));option.addView(name,weight());
                if(selected)option.addView(icon(CHECK,c.signal,18));
                touch(option,selected?c.wash:c.surface,12,selected?c.signal:c.border,()->{prefs.edit().putInt("font",k).apply();render(true);});
                option.setSelected(selected);if(col>0)gap(line,8);line.addView(option,weight());
            }
        }
    }
    void about(){
        body.addView(banner("TF Track","Android    /    v"+VERSION,false),lp(W,d(112)));
        space(body,12);LinearLayout l=card(body);
        row(l,PERSON,"w-rakeeb","Creator",OPEN,()->open("https://github.com/w-rakeeb"));rule(l);
        row(l,GITHUB,"GitHub","Public project and releases",OPEN,()->open(Cloud.REPO));rule(l);
        row(l,REFRESH,"Check for updates",null,CHEVRON,this::updates);
        heading("Credits");l=card(body);
        row(l,TROPHY,"Enhanced Leaderboard","Community API by Leon Larsson",OPEN,()->open("https://the-finals-leaderboard.com/"));
        row(l,LINK,"THE FINALS","Key art by Embark Studios",OPEN,()->open("https://www.reachthefinals.com/"));
        row(l,LINK,"THE FINALS Wiki","League emblems",OPEN,()->open("https://www.thefinals.wiki/wiki/Ranked_Leagues"));
        row(l,NOTE,"Font licenses","Display and interface typefaces",CHEVRON,()->{
            LinearLayout panel=panel("Font licenses");
            for(String name:new String[]{"BarlowCondensed","Geist","Inter","CalSans","manrope","outfit","spacegrotesk"})try{description(panel,Cloud.read(getAssets().open(name+"-OFL.txt"),20000));}catch(Exception ignored){}show();
        });
        description(body,"Independent fan project. Not affiliated with Embark Studios, Discord or GitHub.");
    }
    void guide(){
        body.addView(banner("Field guide","TF TRACK   /   Basics",false),lp(W,d(112)));
        for(String[] item:new String[][]{
            {"Add a player","Enter the full Name#0000 ID, then tap any number of tags. Tap again to remove one. Type your own label and tap +."},
            {"Bring over notes","Paste blocks that start with Embark ID. Use one labeled field per line. Existing IDs are skipped."},
            {"Find teammates","Search names, usernames and notes. Tap the sliders for tags and sorting. The star narrows the list to favorites."},
            {"Custom fields","Open a rating to select several tags. Hold a custom tag to remove it. Add a custom field for your own categories."},
            {"More","Find players and clubs, compare results or save favorites. Set your public Embark ID under My profile. It does not verify account ownership."},
            {"Teams","Save your profile first. The creator leads the lineup. Use team settings to edit it, create a private invitation, replace a code or pause new joins. Members can change their team ID or leave. Refresh to see changes."},
            {"Card studio","Enter a full ID and choose a season and mode. Published results fill the card. You can change the artwork, contestant and signature, hide fields, then save or share a PNG. Only Ranked shows a league."},
            {"Shared roster","Use the same private room code on each device. Sync merges the local roster, including notes and session history. Choose how often to check for changes in Settings. Latest edit to a field wins. Disconnect keeps a local copy."}
        }){LinearLayout l=block(item[0]);description(l,item[1]);}
    }
    void updates(){
        message("Checking for updates…");
        new Thread(()->{
            try{
                String tag=Cloud.latestVersion();
                boolean newer=Cloud.newer(tag,VERSION);
                String link=Cloud.REPO+"/releases/latest/download/TF-TRACK.apk";
                main.post(()->{
                    if(isDestroyed())return;LinearLayout l=panel(newer?"Update available":"You’re up to date");
                    description(l,"Installed   /   "+VERSION+"     ·     Latest   /   "+tag);
                    if(newer){space(l,10);l.addView(button("Download APK",OPEN,true,()->{close();open(link);}));}
                    row(l,GITHUB,"Release notes",null,OPEN,()->{close();open(Cloud.REPO+"/releases/latest");});show();
                });
            }catch(Exception e){main.post(()->{if(!isDestroyed())confirm("Check unavailable","Open the public release page to check manually.","Releases",()->open(Cloud.REPO+"/releases/latest"));});}
        }).start();
    }
    void pasteNotes(){
        LinearLayout l=panel("Paste player notes");EditText e=input("Embark ID: …\n- Gameplay: …\n- Behavior: …","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,95000);
        e.setMinLines(6);e.setMaxLines(11);e.setGravity(Gravity.TOP);e.setBackground(shape(c.raised,11,0));l.addView(e);space(l,14);
        l.addView(button("Review import",COPY,true,()->{
            Roster r=paste(value(e));int before=r.active().size();
            for(Player p:r.active())if(!Explorer.exact(p.tag())){message("Add the #0000 code for "+p.tag());return;}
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
        LinearLayout l=card(body);
        if(room.isEmpty()){
            if(prefs.contains("invite")){
                row(l,SYSTEM,"My private room","View your code or start syncing",CHEVRON,this::personal);rule(l);
            }
            row(l,CLOUD,"Join a room","Enter a private code",CHEVRON,this::join);
            TextView note=text("Stored on this device. Connecting merges your roster with the shared room.",13,440,c.muted);note.setPadding(d(15),d(2),d(15),d(15));l.addView(note);
        }else{
            row(l,REFRESH,syncing?"Syncing…":"Sync now",syncState.isEmpty()?syncLabel():syncState,null,()->sync(true));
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
        row(l,SHARE,"Share current list",listedPlayers(),OPEN,this::shareList);
    }
    void file(boolean write){
        Intent i=new Intent(write?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(write?"application/json":"*/*");
        if(write)i.putExtra(Intent.EXTRA_TITLE,"TF-TRACK-"+LocalDate.now()+".json");
        try{startActivityForResult(i,write?10:11);}catch(Exception e){message("No file picker available");}
    }
    @Override protected void onActivityResult(int req,int result,Intent intent){
        super.onActivityResult(req,result,intent);if(result!=RESULT_OK||intent==null||intent.getData()==null)return;
        Uri file=intent.getData();if(!"content".equals(file.getScheme()))return;
        if(req==17){hub.studio.saveTo(file);return;}
        if(req==12&&page==1&&draft!=null){
            Player target=draft;
            new Thread(()->{
                try{
                    String photo=Media.load(()->getContentResolver().openInputStream(file));
                    main.post(()->{if(!isDestroyed()&&page==1&&target==draft){capture();draft.put("photo",photo);render(true);}});
                }catch(Exception e){main.post(()->message("Unable to open photo"));}
            }).start();return;
        }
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
    static final String[] intervals={"Every 2 minutes","Every 5 minutes","On open and edits"};
    String syncLabel(){return intervals[prefs.getInt("cadence",0)];}
    long frequency(){return new long[]{120000,300000,-1}[prefs.getInt("cadence",0)];}
    void schedule(long ms){
        main.removeCallbacks(auto);if(ms>=0&&foreground&&!room.isEmpty())main.postDelayed(auto,ms);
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
                    if(page==0&&changed&&getCurrentFocus() instanceof EditText)refresh();else if((page==5||changed&&page!=1&&page!=8&&page!=9)&&(sheet==null||!sheet.isShowing()))render(true);
                    if(manual)message("Roster synced");schedule(dirty?1500:frequency());
                });
            }catch(Exception err){
                String cause=String.valueOf(err.getMessage());
                main.post(()->{
                    syncing=false;if(isDestroyed()||!code.equals(room))return;
                    boolean denied=cause.equals("HTTP 403");
                    if(!prefs.contains("room")||denied){room="";prefs.edit().remove("room").apply();}
                    syncState=denied?"Room code not recognized":cause.equals("Room full")?"Room full · export a backup":room.isEmpty()?"Connection failed. Check network.":"Pending · retrying automatically";
                    if(manual||denied)message(syncState);if(page==5)render(true);schedule(cause.equals("HTTP 409")?4000:120000);
                });
            }
        }).start();
    }
}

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

/** Local tools and public data stay separate from private roster sync. */
final class Hub {
    static final int HOME=0,PLAYERS=1,CLUBS=2,COMPARE=3,FAVORITES=4,PROFILE=5,TEAMS=6,CARD=7,CREATORS=8,SOCIAL=9,WEB=10;
    static final String[] titles={"More","Players","Clubs","Compare","Favorites","My profile","Teams","Card studio","Creators","Official channels","Web leaderboard"};
    final MainActivity a;
    final ArrayList<Bundle> history=new ArrayList<>();
    final Teams teams;
    final Studio studio;
    final Explorer explorer;
    final Directory directory;
    final Community community;
    final WebBoard web;
    boolean fromHome;
    int screen,season=Stats.CURRENT;
    String term="",second="";
    boolean fromBoard,settingsOrigin;
    Hub(MainActivity a){this.a=a;teams=new Teams(this);studio=new Studio(this);explorer=new Explorer(this);directory=new Directory(this);community=new Community(a);web=new WebBoard(this);}
    String me(){return a.prefs.getString("localProfile","");}
    String title(){return titles[screen];}
    Bundle state(){
        Bundle b=new Bundle();directory.save(b);b.putInt("s",screen);b.putString("q",term);b.putString("r",second);b.putInt("year",season);return b;
    }
    void load(Bundle b){directory.restore(b);screen=b.getInt("s");term=b.getString("q","");second=b.getString("r","");season=b.getInt("year",Stats.CURRENT);}
    void store(Bundle b){b.putBundle("hub",state());b.putBoolean("fromHome",fromHome);b.putParcelableArrayList("trail",history);b.putBoolean("hubFromBoard",fromBoard);b.putBoolean("settingsOrigin",settingsOrigin);}
    void restore(Bundle b){
        if(b.getBundle("hub")==null)return;
        fromHome=b.getBoolean("fromHome");load(b.getBundle("hub"));history.addAll(b.getParcelableArrayList("trail"));fromBoard=b.getBoolean("hubFromBoard");settingsOrigin=b.getBoolean("settingsOrigin");
    }
    void myProfile(){visit(PROFILE);}
    void home(){fromHome=false;directory.reset();history.clear();screen=0;fromBoard=false;term=second="";a.go(9);}
    void back(){
        if(screen==WEB&&web.back())return;
        if(!history.isEmpty()){
            Bundle previous=history.remove(history.size()-1);load(previous);
            if(previous.getBoolean("returnBoard")){
                Board b=a.board;b.query=previous.getString("boardQuery","");b.mode=previous.getString("boardMode","");
                b.platform=previous.getString("platform","crossplay");b.season=previous.getInt("boardSeason");
                b.offset=previous.getInt("boardOffset");b.club=previous.getBoolean("club");b.fromProfile=false;
                a.boardFromMore=true;a.go(8);
            }else redraw();
        }
        else if(fromHome)a.go(0);else if(fromBoard)a.go(8);else if(screen!=0)home();else a.go(0);
    }
    void redraw(){a.render(false);Motion.enter(a.body,a.d(14));}
    void visit(int s){visit(s,"","",Stats.CURRENT);}
    void lookup(String name,boolean club,int year){visit(club?CLUBS:PLAYERS,club?Explorer.clean(name):name,"",year);}
    void visit(int s,String q,String other,int year){visit(s,q,other,year,year==Stats.CURRENT,"*");}
    void visit(int s,String q,String other,int year,boolean all,String mode){
        if(a.page==9){if(history.size()>=18)history.remove(1);history.add(state());}
        else if(a.page==8&&a.boardFromMore){
            Bundle previous=state();Board b=a.board;
            previous.putBoolean("returnBoard",true);previous.putString("boardQuery",b.query);previous.putString("boardMode",b.mode);
            previous.putString("platform",b.platform);previous.putInt("boardSeason",b.season);previous.putInt("boardOffset",b.offset);
            previous.putBoolean("club",b.club);if(history.size()>=18)history.remove(1);history.add(previous);
        }
        else {history.clear();fromHome=a.page==0;fromBoard=a.page==8;}
        directory.reset();
        directory.all=all;directory.mode=mode;
        directory.detail=!q.isEmpty()&&(s==CLUBS||s==PLAYERS&&Explorer.exact(q));
        screen=s;term=q;second=other;season=year;
        if(a.page==9)redraw();else a.go(9);
    }
    void actions(LinearLayout bar){
        if(screen==HOME)bar.addView(a.tool(SETTINGS,"Settings",()->{settingsOrigin=true;a.go(3);}));
        if(screen==PLAYERS||screen==CLUBS)bar.addView(a.tool(REFRESH,"Refresh standings",directory::reload));
        else if(screen==COMPARE||screen==PROFILE)
            bar.addView(a.tool(REFRESH,"Refresh",()->{explorer.cache.clear();redraw();}));
        if(screen==WEB){bar.addView(a.tool(REFRESH,"Reload",web::reload));bar.addView(a.tool(OPEN,"Browser",web::open));}
        if(screen==PROFILE&&!me().isEmpty())bar.addView(a.tool(EDIT,"Change profile",this::profilePrompt));
    }
    void render(){
        if(screen==PLAYERS||screen==CLUBS){directory.render();return;}
        switch(screen){
            case HOME:menu();break;
            case WEB:web.render();break;
            case FAVORITES:favorites();break;
            case TEAMS:teams.render();break;
            case CARD:studio.render();break;
            case CREATORS:community.creators();break;
            case SOCIAL:community.social();break;
            default:explorer.render();
        }
    }
    void menu(){
        String name=me();
        FrameLayout hero=a.banner(name.isEmpty()?"My profile":name,name.isEmpty()?"Add your Embark ID  →":"View season stats  →",true);
        hero.setClickable(true);hero.setOnClickListener(v->visit(PROFILE));a.body.addView(hero,a.lp(W,a.d(99)));
        a.heading("Locker room");
        pair(TEAM,"Teams","Create or join",()->visit(TEAMS),CARDS,"Card studio","Create & share",()->visit(CARD));
        a.heading("Leaderboard");
        pair(PERSON,"Players","Search ID",()->visit(PLAYERS),PRESET,"Clubs","Members",()->visit(CLUBS));a.space(a.body,10);
        pair(ACTIVITY,"Compare","Head to head",()->visit(COMPARE),STAR,"Favorites","Players & clubs",()->visit(FAVORITES));
        a.space(a.body,10);
        a.row(a.card(a.body),TROPHY,"All standings","Seasons, modes & events",CHEVRON,()->a.board.open("",false));
        a.space(a.body,9);a.row(a.card(a.body),LINK,"Web leaderboard","the-finals-leaderboard.com",CHEVRON,()->visit(WEB));
        a.heading("Community");
        LinearLayout l=a.card(a.body);
        a.row(l,VIDEO,"Creators","Twitch & YouTube",CHEVRON,()->visit(CREATORS));a.rule(l);
        a.row(l,LINK,"Official channels","THE FINALS",CHEVRON,()->visit(SOCIAL));
    }
    void pair(Glyph.Mark i,String t,String s,Runnable act,Glyph.Mark j,String t2,String s2,Runnable next){
        boolean stacked=a.getResources().getConfiguration().fontScale>1.18f;
        LinearLayout r=a.box(!stacked);a.body.addView(r);r.setBaselineAligned(false);
        tile(r,i,t,s,act);
        if(stacked)a.space(r,9);else a.gap(r,10);
        tile(r,j,t2,s2,next);
    }
    void tile(LinearLayout r,Glyph.Mark i,String t,String s,Runnable act){
        LinearLayout tile=a.box(true);a.touch(tile,a.c.surface,12,a.c.border,act);a.pad(tile,11,9);
        tile.addView(a.icon(i,a.c.signal,21));a.gap(tile,9);
        LinearLayout labels=a.box(false);tile.addView(labels,a.weight());
        boolean stacked=r.getOrientation()==LinearLayout.VERTICAL;
        TextView heading=a.title(t,17,a.c.ink);
        if(!stacked){
            heading.setMaxLines(1);
            heading.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        labels.addView(heading,a.lp(W,stacked?H:a.d(25)));
        a.space(labels,2);labels.addView(a.text(s,11,480,a.c.muted));
        tile.setMinimumHeight(a.d(59));tile.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(tile,stacked?a.lp(W,H):a.weight());
    }
    EditText entry(LinearLayout l,String hint,String seed,int max){
        EditText e=a.input(hint,seed,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,max);
        e.setSingleLine();e.setMinHeight(a.d(48));e.setBackground(a.shape(a.c.raised,11,0));e.setContentDescription(hint);l.addView(e);return e;
    }
    void profilePrompt(){
        LinearLayout l=a.panel("My profile");
        EditText e=entry(l,"Embark ID  •  Name#0000",me(),90);
        a.space(l,9);EditText bio=entry(l,"Profile tagline (optional)",a.prefs.getString("bio",""),42);
        a.description(l,"Local profile. Public standings don’t verify account ownership.");
        l.addView(a.button("Save profile",PERSON,true,()->{
            String id=a.value(e);if(!Explorer.exact(id)){e.setError("Use the full ID including # and four digits");return;}
            a.prefs.edit().putString("localProfile",id).putString("bio",a.value(bio)).apply();a.close();redraw();
        }));
        if(!me().isEmpty()){a.space(l,8);l.addView(a.button("Forget profile",null,false,()->{
            a.prefs.edit().remove("localProfile").remove("bio").apply();a.close();redraw();
        }));}a.show();
    }
    String key(boolean club){return club?"publicClubs":"publicPlayers";}
    Set<String> stars(boolean club){
        Set<String> set=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);set.addAll(a.prefs.getStringSet(key(club),Collections.emptySet()));return set;
    }
    void toggle(String name,boolean club){
        Set<String> set=stars(club);boolean add=!set.remove(name);if(add)set.add(name);
        a.prefs.edit().putStringSet(key(club),set).apply();a.message(add?"Saved to favorites":"Removed from favorites");
    }
    void starRow(LinearLayout l,String name,boolean club){
        boolean on=stars(club).contains(name);a.row(l,on?SAVED:STAR,on?"Remove from favorites":"Add to favorites",null,null,()->{toggle(name,club);a.close();});
    }
    void favorites(){
        a.body.addView(a.banner("Favorites",stars(false).size()+" players   /   "+stars(true).size()+" clubs",false),a.lp(W,a.d(98)));
        for(boolean club:new boolean[]{false,true}){
            Set<String> set=stars(club);a.heading((club?"Clubs":"Players")+"   /   "+set.size());
            LinearLayout l=a.card(a.body);
            if(set.isEmpty())a.row(l,SEARCH,club?"Find a club":"Find players",null,CHEVRON,()->visit(club?CLUBS:PLAYERS));
            for(String name:set){
                String detail=a.prefs.getString("standing:"+club+":"+name.toLowerCase(Locale.ROOT),"Open season history");
                LinearLayout r=a.row(l,club?TEAM:PERSON,name,detail,null,()->lookup(name,club,Stats.CURRENT));
                r.addView(a.tool(SAVED,"Remove "+name,()->{toggle(name,club);a.render(true);}));
            }
        }
    }
}

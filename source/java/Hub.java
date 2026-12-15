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
    static final int HOME=0,PLAYERS=1,CLUBS=2,COMPARE=3,FAVORITES=4,PROFILE=5,TEAMS=6,CARD=7,CREATORS=8,SOCIAL=9;
    static final String[] titles={"More","Players","Clubs","Compare","Favorites","My profile","Teams","Card studio","Creators","Official channels"};
    final MainActivity a;
    final ArrayList<Bundle> history=new ArrayList<>();
    final Teams teams;
    final Studio studio;
    final Explorer explorer;
    int screen,season=Stats.CURRENT;
    String term="",second="";
    boolean fromBoard,settingsOrigin;
    Hub(MainActivity a){this.a=a;teams=new Teams(this);studio=new Studio(this);explorer=new Explorer(this);}
    String me(){return a.prefs.getString("localProfile","");}
    String title(){return titles[screen];}
    Bundle state(){
        Bundle b=new Bundle();b.putInt("s",screen);b.putString("q",term);b.putString("r",second);b.putInt("year",season);return b;
    }
    void load(Bundle b){screen=b.getInt("s");term=b.getString("q","");second=b.getString("r","");season=b.getInt("year",Stats.CURRENT);}
    void store(Bundle b){b.putBundle("hub",state());b.putParcelableArrayList("trail",history);b.putBoolean("hubFromBoard",fromBoard);b.putBoolean("settingsOrigin",settingsOrigin);}
    void restore(Bundle b){
        if(b.getBundle("hub")==null)return;
        load(b.getBundle("hub"));history.addAll(b.getParcelableArrayList("trail"));fromBoard=b.getBoolean("hubFromBoard");settingsOrigin=b.getBoolean("settingsOrigin");
    }
    void home(){history.clear();screen=0;fromBoard=false;term=second="";a.go(9);}
    void back(){
        if(!history.isEmpty()){
            Bundle previous=history.remove(history.size()-1);load(previous);
            if(previous.getBoolean("returnBoard")){
                Board b=a.board;b.query=previous.getString("boardQuery","");b.mode=previous.getString("boardMode","");
                b.platform=previous.getString("platform","crossplay");b.season=previous.getInt("boardSeason");
                b.offset=previous.getInt("boardOffset");b.club=previous.getBoolean("club");b.fromProfile=false;
                a.boardFromMore=true;a.go(8);
            }else redraw();
        }
        else if(fromBoard)a.go(8);else if(screen!=0)home();else a.go(0);
    }
    void redraw(){a.render(false);Motion.enter(a.body,a.d(14));}
    void visit(int s){visit(s,"","",Stats.CURRENT);}
    void lookup(String name,boolean club,int year){visit(club?CLUBS:PLAYERS,name,"",year);}
    void visit(int s,String q,String other,int year){
        if(a.page==9){if(history.size()>=18)history.remove(1);history.add(state());}
        else if(a.page==8&&a.boardFromMore){
            Bundle previous=state();Board b=a.board;
            previous.putBoolean("returnBoard",true);previous.putString("boardQuery",b.query);previous.putString("boardMode",b.mode);
            previous.putString("platform",b.platform);previous.putInt("boardSeason",b.season);previous.putInt("boardOffset",b.offset);
            previous.putBoolean("club",b.club);if(history.size()>=18)history.remove(1);history.add(previous);
        }
        else {history.clear();fromBoard=a.page==8;}
        screen=s;term=q;second=other;season=year;
        if(a.page==9)redraw();else a.go(9);
    }
    void actions(LinearLayout bar){
        if(screen==HOME)bar.addView(a.tool(SETTINGS,"Settings",()->{settingsOrigin=true;a.go(3);}));
        if(screen==PLAYERS||screen==CLUBS||screen==COMPARE||screen==PROFILE)
            bar.addView(a.tool(REFRESH,"Refresh",()->{explorer.cache.clear();redraw();}));
        if(screen==TEAMS)bar.addView(a.tool(PLUS,"New team",()->teams.edit(-1)));
        if(screen==PROFILE&&!me().isEmpty())bar.addView(a.tool(EDIT,"Change profile",this::profilePrompt));
    }
    void render(){
        switch(screen){
            case HOME:menu();break;
            case FAVORITES:favorites();break;
            case TEAMS:teams.render();break;
            case CARD:studio.render();break;
            case CREATORS:creators();break;
            case SOCIAL:social();break;
            default:explorer.render();
        }
    }
    void menu(){
        String name=me();
        FrameLayout hero=a.banner(name.isEmpty()?"My profile":name,name.isEmpty()?"Add your Embark ID  →":"View season stats  →",true);
        hero.setClickable(true);hero.setOnClickListener(v->visit(PROFILE));a.body.addView(hero,a.lp(W,a.d(106)));
        a.heading("Locker room");
        pair(TEAM,"Teams","Saved lineups",()->visit(TEAMS),CARDS,"Card studio","Create & share",()->visit(CARD));
        a.heading("Leaderboard");
        pair(PERSON,"Players","Find a contestant",()->visit(PLAYERS),PRESET,"Clubs","Explore members",()->visit(CLUBS));a.space(a.body,10);
        pair(ACTIVITY,"Compare","Head to head",()->visit(COMPARE),STAR,"Favorites","Players & clubs",()->visit(FAVORITES));
        a.space(a.body,10);
        a.row(a.card(a.body),TROPHY,"All standings","Seasons, modes & events",CHEVRON,()->a.board.open("",false));
        a.heading("Community");
        LinearLayout l=a.card(a.body);
        a.row(l,VIDEO,"Creators","Twitch & YouTube",CHEVRON,()->visit(CREATORS));a.rule(l);
        a.row(l,LINK,"Official channels","THE FINALS",CHEVRON,()->visit(SOCIAL));
    }
    void pair(Glyph.Mark i,String t,String s,Runnable act,Glyph.Mark j,String t2,String s2,Runnable next){
        LinearLayout r=a.box(true);a.body.addView(r);r.setBaselineAligned(false);
        tile(r,i,t,s,act);a.gap(r,10);tile(r,j,t2,s2,next);
    }
    void tile(LinearLayout r,Glyph.Mark i,String t,String s,Runnable act){
        LinearLayout tile=a.box(false);a.touch(tile,a.c.surface,15,a.c.border,act);a.pad(tile,13,12);
        LinearLayout line=a.box(true);tile.addView(line);line.addView(a.icon(i,a.c.signal,22));
        line.addView(new Space(a),a.weight());line.addView(a.icon(CHEVRON,a.c.muted,15));a.space(tile,8);
        tile.addView(a.text(t,17,700,a.c.ink));a.space(tile,2);tile.addView(a.text(s,12,480,a.c.muted));
        tile.setMinimumHeight(a.d(99));r.addView(tile,a.weight());
    }
    EditText entry(LinearLayout l,String hint,String seed,int max){
        EditText e=a.input(hint,seed,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,max);
        e.setSingleLine();e.setMinHeight(a.d(48));e.setBackground(a.shape(a.c.raised,11,0));e.setContentDescription(hint);l.addView(e);return e;
    }
    void profilePrompt(){
        LinearLayout l=a.panel("My profile");
        EditText e=entry(l,"Embark ID  •  Name#0000",me(),90);
        a.description(l,"Saved on this device. We look up public standings without signing into Embark.");
        l.addView(a.button("Save profile",PERSON,true,()->{
            String id=a.value(e);if(!Explorer.exact(id)){e.setError("Use the full ID including # and four digits");return;}
            a.prefs.edit().putString("localProfile",id).apply();a.close();redraw();
        }));
        if(!me().isEmpty()){a.space(l,8);l.addView(a.button("Forget profile",null,false,()->{
            a.prefs.edit().remove("localProfile").apply();a.close();redraw();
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
        a.description(a.body,"Saved on this device. Your private roster stars stay separate.");
        for(boolean club:new boolean[]{false,true}){
            Set<String> set=stars(club);a.heading((club?"Clubs":"Players")+"   /   "+set.size());
            LinearLayout l=a.card(a.body);
            if(set.isEmpty())a.row(l,SEARCH,club?"Find a club":"Find players",null,CHEVRON,()->visit(club?CLUBS:PLAYERS));
            for(String name:set){
                LinearLayout r=a.row(l,club?TEAM:PERSON,name,null,null,()->lookup(name,club,Stats.CURRENT));
                r.addView(a.tool(SAVED,"Remove "+name,()->{toggle(name,club);a.render(true);}));
            }
        }
    }
    void links(String label,String[][] items){
        a.heading(label);LinearLayout l=a.card(a.body);boolean first=true;
        for(String[] it:items){if(!first)a.rule(l);first=false;
            a.row(l,it[0].equals("Discord")?DISCORD:it[2].contains("twitch.tv")?TWITCH:it[2].contains("youtube.com")?VIDEO:LINK,it[0],it[1],OPEN,()->a.open(it[2]));}
    }
    void creators(){
        a.body.addView(a.banner("Creators","THE FINALS  /  On air",false),a.lp(W,a.d(98)));
        links("Twitch   /   Most watched · Dec 2026",new String[][]{
            {"01   THE FINALS","Official channel","https://www.twitch.tv/thefinals"},
            {"02   lycommit","","https://www.twitch.tv/lycommit"},{"03   Snake_Nade","","https://www.twitch.tv/snake_nade"},
            {"04   Perzzon","","https://www.twitch.tv/perzzon"},{"05   EkaZoko","","https://www.twitch.tv/ekazoko"},{"06   JinkoLIVE","","https://www.twitch.tv/jinkolive"},
            {"Live now","Open the Twitch directory","https://www.twitch.tv/directory/category/the-finals"},
            {"Latest rankings","30-day watch time · TwitchMetrics","https://www.twitchmetrics.net/channels/viewership?game=THE+FINALS"}});
        links("YouTube   /   Featured creators",new String[][]{
            {"Appoh","@Appoh","https://www.youtube.com/@Appoh"},{"HazedNConfused","@HazedNConfused","https://www.youtube.com/@HazedNConfused"},
            {"THiiXY","","https://www.youtube.com/channel/UCMJy5yBQq-RhcCnh20W9xzQ"},
            {"Discover videos","THE FINALS gameplay","https://www.youtube.com/results?search_query=THE+FINALS+gameplay"}});
    }
    void social(){
        a.body.addView(a.banner("Official","News & community",false),a.lp(W,a.d(105)));
        links("THE FINALS",new String[][]{
            {"Website","News and patch notes","https://www.reachthefinals.com/"},{"Discord","Join the community","https://discord.gg/thefinals"},
            {"YouTube","@reachthefinals","https://www.youtube.com/@reachthefinals"},{"Twitch","@thefinals","https://www.twitch.tv/thefinals"},
            {"X","@reachthefinals","https://x.com/reachthefinals"},{"Instagram","@reachthefinals","https://www.instagram.com/reachthefinals"},
            {"TikTok","@reachthefinals","https://www.tiktok.com/@reachthefinals"}});
    }
}

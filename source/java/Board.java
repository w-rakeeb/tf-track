package com.wrakeeb.tftrack;

import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.util.*;
import org.json.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Roster.*;

/** One paginated public leaderboard. Only explicit searches include player data. */
final class Board {
    final MainActivity a;
    int season=12,offset,sequence;
    String query="",mode="",platform="crossplay";
    boolean club;
    boolean fromProfile;
    LinearLayout results;
    EditText input;
    static final int SIZE=25;
    Board(MainActivity activity){a=activity;}
    void open(String tag,boolean fromPlayer){
        a.boardFromMore=a.page==9&&!a.hub.fromBoard;fromProfile=fromPlayer;query=tag;club=false;offset=0;
        if(fromPlayer){season=Stats.CURRENT;mode="";platform="crossplay";}a.go(8);
    }
    void change(){query=a.value(input);offset=0;if(!Stats.multiPlatform(season,mode))platform="crossplay";a.render(false);}
    void render(){
        LinearLayout head=a.box(true);a.body.addView(head);
        TextView seasonBtn=a.button(season==0?"Special":"Season "+season,null,false,()->{
            a.choice("Season",Stats.seasons,Stats.CURRENT-season,i->{
                season=Stats.CURRENT-i;if(!Arrays.asList(Stats.boards[season]).contains(mode))mode=Stats.boards[season][0];change();
            });
        });
        TextView modeBtn=a.button(Stats.title(mode),null,false,()->{
            String[] ids=Stats.boards[season],labels=new String[ids.length];
            for(int i=0;i<ids.length;i++)labels[i]=Stats.title(ids[i]);
            a.choice("Leaderboard",labels,Arrays.asList(ids).indexOf(mode),i->{mode=ids[i];change();});
        });
        for(TextView btn:new TextView[]{seasonBtn,modeBtn}){
            btn.setTextSize(14);a.pad(btn,10,8);btn.setMinHeight(a.d(47));
            Glyph arrow=new Glyph(CHEVRON,a.c.signal);arrow.setBounds(0,0,a.d(16),a.d(16));btn.setCompoundDrawables(null,null,arrow,null);
        }
        head.addView(seasonBtn,a.weight());a.gap(head,8);head.addView(modeBtn,new LinearLayout.LayoutParams(0,H,1.33f));a.space(a.body,10);
        if(Stats.multiPlatform(season,mode)){
            a.body.addView(a.segments(new String[]{"All","Steam","PSN","Xbox"},Arrays.asList(Stats.platforms).indexOf(platform),i->{platform=Stats.platforms[i];change();}));a.space(a.body,10);
        }
        LinearLayout bar=a.box(true);bar.setBackground(a.shape(a.c.surface,12,a.c.border));
        input=a.input(club?"Search club tag":"Embark ID or alias",query,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,90);
        input.setTextSize(15);input.setSingleLine();input.setImeOptions(3);
        input.setOnEditorActionListener((v,id,e)->{if(id==3||e!=null&&e.getKeyCode()==66&&e.getAction()==0){search();return true;}return false;});
        bar.addView(a.tool(club?TEAM:PERSON,club?"Search by player":"Search by club",()->{club=!club;query="";offset=0;a.render(false);}));a.pad(input,2,6);bar.addView(input,a.weight());bar.addView(a.tool(CLOSE,"Reset search",()->{input.setText("");search();}));
        bar.addView(a.tool(SEARCH,"Search rankings",this::search));a.body.addView(bar);
        LinearLayout credit=a.box(true);
        for(boolean isClub:new boolean[]{false,true}){
            TextView link=a.center(isClub?"Clubs":"Players",14,650,a.c.signal);
            link.setMinHeight(a.d(43));link.setContentDescription(isClub?"Explore clubs":"Explore players");
            a.touch(link,0,10,0,()->a.hub.lookup("",isClub,season));credit.addView(link,a.weight());
            if(!isClub){View divider=new View(a);divider.setBackgroundColor(a.c.border);credit.addView(divider,a.lp(a.d(1),a.d(18)));}
        }
        if(season!=0&&mode.isEmpty())credit.addView(a.tool(OPEN,"Official standings",()->a.open("https://id.embark.games/the-finals/leaderboards/s"+season)));
        credit.addView(a.tool(REFRESH,"Refresh",this::search));a.body.addView(credit);
        results=a.box(false);a.body.addView(results);fetch();
    }
    void search(){query=a.value(input);offset=0;fetch();}
    void fetch(){
        a.scroller.scrollTo(0,0);
        int id=++sequence;int current=season,start=offset;String term=query,which=mode,system=platform;boolean byClub=club;
        a.keyboardOff();results.removeAllViews();
        ProgressBar spinner=new ProgressBar(a);results.addView(spinner,a.lp(W,a.d(44)));
        a.description(results,"Loading leaderboard…");
        new Thread(()->{
            try{
                JSONObject json=Stats.fetch(current,which,system,term,byClub,false,SIZE,start);
                JSONArray data=json.getJSONArray("data");int total=json.getInt("count");
                a.main.post(()->{if(live(id)){draw(data,total);JSONObject p=json.optJSONObject("progress");if(p!=null)results.addView(a.text(Stats.metric(p,true),13,600,a.c.signal),0);}});
            }catch(Exception e){a.main.post(()->{
                if(!live(id))return;results.removeAllViews();a.description(results,"Leaderboard unavailable. Check your connection or try another season.");
                results.addView(a.button("Retry",REFRESH,false,this::fetch));
            });}
        }).start();
    }
    boolean live(int id){return id==sequence&&!a.isDestroyed()&&a.page==8;}
    void draw(JSONArray rows,int total){
        results.removeAllViews();
        if(rows.length()==0){
            a.description(results,"No match on this board. Search all modes or try another season.");
            if(!query.isEmpty()){results.addView(a.button("Search all modes",SEARCH,true,()->a.hub.lookup(query,club,season)));a.space(results,10);}
            results.addView(a.button("View top players",TROPHY,false,()->{input.setText("");search();}));return;
        }
        TextView count=a.text((offset+1)+"–"+(offset+rows.length())+" of "+a.points(""+total)+"   /   "+Stats.title(mode),13,590,a.c.muted);
        a.pad(count,3,8);results.addView(count);
        LinearLayout group=a.card(results);
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);if(item==null)continue;
            if(i!=0)a.rule(group);
            LinearLayout r=a.box(true);a.pad(r,10,13);
            TextView place=a.title("#"+item.optInt("rank"),item.optInt("rank")>9999?14:17,item.optInt("rank")<=3?a.c.signal:a.c.muted);
            r.addView(place,a.lp(a.d(53),H));
            int medal=a.badge(tier(item));if(medal!=0){ImageView icon=new ImageView(a);icon.setImageResource(medal);r.addView(icon,a.lp(a.d(30),a.d(30)));a.gap(r,8);}
            LinearLayout names=a.box(false);TextView name=a.text(item.optString("name"),15,670,a.c.ink);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);names.addView(name);
            TextView league=a.text(Stats.label(item)+Stats.movement(item),12,500,a.c.muted);
            a.single(league);if(league.length()>0){a.space(names,4);names.addView(league);}r.addView(names,a.weight());a.gap(r,6);
            TextView score=a.text(Stats.metric(item,false),13,680,a.c.ink);score.setMaxWidth(a.d(98));score.setGravity(Gravity.END);r.addView(score);
            a.touch(r,0,11,0,()->detail(item));group.addView(r);
        }
        a.space(results,14);LinearLayout nav=a.box(true);results.addView(nav);
        if(offset>0)nav.addView(a.button("Previous",BACK,false,()->{offset=Math.max(0,offset-SIZE);fetch();}),a.weight());
        if(offset+rows.length()<total){if(offset>0)a.gap(nav,10);nav.addView(a.button("Next",CHEVRON,false,()->{offset+=SIZE;fetch();}),a.weight());}
        a.description(results,"Data from the-finals-leaderboard.com");
        Motion.enter(results,a.d(14));
    }
    String tier(JSONObject item){return item.optString("league","").split(" ")[0];}
    void detail(JSONObject item){
        String name=item.optString("name","");Player match=a.data.byTag(name);
        LinearLayout l=a.panel(name);String rank=Stats.value(item,"league");
        l.addView(a.title("#"+item.optInt("rank")+"    "+rank,28,a.c.signal));
        a.description(l,Stats.seasons[Stats.CURRENT-season]+"  ·  "+Stats.title(mode)+"  ·  "+Stats.metric(item,true)+Stats.movement(item));
        String[] keys={"officialClubName","clubTag","steamName","psnName","xboxName","sponsor"};
        String[] names={"Club","Club tag","Steam","PlayStation","Xbox","Sponsor"};
        for(int i=0;i<keys.length;i++)if(!item.isNull(keys[i])&&!item.optString(keys[i]).isEmpty()){
            LinearLayout r=a.box(true);a.pad(r,4,7);r.addView(a.text(names[i],13,550,a.c.muted),a.lp(a.d(90),H));r.addView(a.text(item.optString(keys[i]),14,610,a.c.ink),a.weight());l.addView(r);
        }
        a.row(l,PERSON,"Player profile","All published modes",CHEVRON,()->{a.close();a.hub.lookup(name,false,season);});
        String tag=Stats.value(item,"clubTag");
        if(!tag.isEmpty())a.row(l,TEAM,"Club  /  "+tag,null,CHEVRON,()->{a.close();a.hub.lookup(tag,true,season);});
        a.hub.starRow(l,name,false);
        a.space(l,10);
        if(match!=null){l.addView(a.button("Open player",PERSON,false,()->{a.close();a.view(match);}));a.space(l,9);}
        boolean ranked=mode.isEmpty()&&!item.isNull("rankScore")&&!rank.isEmpty();
        if(match==null||ranked)l.addView(a.button(match==null?"Add to roster":"Review rank update",match==null?PLUS:EDIT,true,()->{
            a.close();
            a.rankOrigin=a.focusId;a.editingRank=true;
            a.draft=match==null?new Player():match.copy();a.focusId=match==null?"":match.id;
            a.draft.put("tag",name);if(ranked){a.draft.put("rank",tier(item));a.draft.put("points",item.optString("rankScore",""));}a.go(1);
            if(ranked)a.message("Review the rank and score, then save");
        }));a.show();
    }
}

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

/** Crossplay ranked leaderboards. No roster information is sent on page load. */
final class Board {
    final MainActivity a;
    int season=12,offset,sequence;
    String query="";
    boolean fromProfile;
    LinearLayout results;
    EditText input;
    static final int SIZE=25;
    Board(MainActivity activity){a=activity;}
    void open(String tag,boolean fromPlayer){
        fromProfile=fromPlayer;query=tag;offset=0;a.go(8);
    }
    void render(){
        LinearLayout head=a.box(true);
        TextView title=a.title("Ranked",29,a.c.ink);head.addView(title,a.weight());
        TextView select=a.button("Season "+season,null,false,()->{
            String[] options={"Season 12","Season 11","Season 10","Season 9","Season 8","Season 7","Season 6","Season 5","Season 4"};
            a.choice("Ranked season",options,12-season,i->{season=12-i;offset=0;a.render(false);});
        });
        head.addView(a.tool(OPEN,"Open official Embark standings",()->a.open("https://id.embark.games/the-finals/leaderboards/s"+season)));a.gap(head,3);
        head.addView(select);a.body.addView(head);a.space(a.body,10);
        LinearLayout bar=a.box(true);bar.setBackground(a.shape(a.c.surface,12,a.c.border));
        input=a.input("Search Embark ID or alias",query,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,90);
        input.setTextSize(15);input.setSingleLine();input.setImeOptions(3);
        input.setOnEditorActionListener((v,id,e)->{if(id==3||e!=null&&e.getKeyCode()==66&&e.getAction()==0){search();return true;}return false;});
        bar.addView(input,a.weight());bar.addView(a.tool(CLOSE,"Reset search",()->{input.setText("");search();}));
        bar.addView(a.tool(SEARCH,"Search rankings",this::search));a.body.addView(bar);
        LinearLayout credit=a.box(true);credit.addView(a.text("Crossplay  /  the-finals-leaderboard.com",12,520,a.c.muted),a.weight());
        credit.addView(a.tool(REFRESH,"Refresh",this::search));a.body.addView(credit);
        results=a.box(false);a.body.addView(results);fetch();
    }
    void search(){query=a.value(input);offset=0;fetch();}
    void fetch(){
        int id=++sequence;int current=season,start=offset;String term=query;
        a.keyboardOff();results.removeAllViews();
        ProgressBar spinner=new ProgressBar(a);results.addView(spinner,a.lp(W,a.d(44)));
        a.description(results,"Loading leaderboard…");
        new Thread(()->{
            try{
                String url="https://api.the-finals-leaderboard.com/v1/leaderboard/s"+current+"/crossplay?limit="+SIZE+"&offset="+start;
                if(!term.isEmpty())url+="&name="+Uri.encode(term);
                JSONObject json=Cloud.request(url,null);
                JSONArray data=json.getJSONArray("data");int total=json.getInt("count");
                a.main.post(()->{if(live(id))draw(data,total);});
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
            a.description(results,"No ranked entry found in this season’s published standings. Try a shorter name or another season.");
            results.addView(a.button("View top players",TROPHY,false,()->{input.setText("");search();}));return;
        }
        TextView count=a.text((offset+1)+"–"+(offset+rows.length())+" of "+a.points(""+total)+"   /   Ranked score",13,590,a.c.muted);
        a.pad(count,3,8);results.addView(count);
        LinearLayout group=a.card(results);
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);if(item==null)continue;
            if(i!=0)a.rule(group);
            LinearLayout r=a.box(true);a.pad(r,10,13);
            TextView place=a.title("#"+item.optInt("rank"),18,item.optInt("rank")<=3?a.c.signal:a.c.muted);
            r.addView(place,a.lp(a.d(54),H));
            int medal=a.badge(tier(item));if(medal!=0){ImageView icon=new ImageView(a);icon.setImageResource(medal);r.addView(icon,a.lp(a.d(30),a.d(30)));a.gap(r,8);}
            LinearLayout names=a.box(false);TextView name=a.text(item.optString("name"),15,670,a.c.ink);a.single(name);names.addView(name);
            String club=item.optString("clubTag","");TextView league=a.text(item.optString("league")+(club.isEmpty()?"":"  ·  "+club),12,500,a.c.muted);
            a.single(league);a.space(names,4);names.addView(league);r.addView(names,a.weight());a.gap(r,6);
            r.addView(a.text(a.points(item.optString("rankScore")),14,680,a.c.ink));
            a.touch(r,0,11,0,()->detail(item));group.addView(r);
        }
        a.space(results,14);LinearLayout nav=a.box(true);results.addView(nav);
        if(offset>0)nav.addView(a.button("Previous",BACK,false,()->{offset=Math.max(0,offset-SIZE);fetch();}),a.weight());
        if(offset+rows.length()<total){if(offset>0)a.gap(nav,10);nav.addView(a.button("Next",CHEVRON,false,()->{offset+=SIZE;fetch();}),a.weight());}
        Motion.enter(results,a.d(14));
    }
    String tier(JSONObject item){return item.optString("league","").split(" ")[0];}
    void detail(JSONObject item){
        String name=item.optString("name","");Player match=a.data.byTag(name);
        LinearLayout l=a.panel(name);String rank=item.optString("league","");int delta=item.optInt("change",0);
        l.addView(a.title("#"+item.optInt("rank")+"    "+rank,28,a.c.signal));
        a.description(l,"Season "+season+"  ·  "+a.points(item.optString("rankScore"))+" RS"+(delta==0?"":"  ·  "+(delta>0?"+":"")+delta+" places"));
        String[] keys={"officialClubName","clubTag","steamName","psnName","xboxName"};
        String[] names={"Club","Club tag","Steam","PlayStation","Xbox"};
        for(int i=0;i<keys.length;i++)if(!item.isNull(keys[i])&&!item.optString(keys[i]).isEmpty()){
            LinearLayout r=a.box(true);a.pad(r,4,7);r.addView(a.text(names[i],13,550,a.c.muted),a.lp(a.d(90),H));r.addView(a.text(item.optString(keys[i]),14,610,a.c.ink),a.weight());l.addView(r);
        }
        a.space(l,10);
        if(match!=null){l.addView(a.button("Open player",PERSON,false,()->{a.close();a.view(match);}));a.space(l,9);}
        l.addView(a.button(match==null?"Add to roster":"Review rank update",match==null?PLUS:EDIT,true,()->{
            a.close();
            a.rankOrigin=a.focusId;a.editingRank=true;
            a.draft=match==null?new Player():match.copy();a.focusId=match==null?"":match.id;
            a.draft.put("tag",name);a.draft.put("rank",tier(item));a.draft.put("points",item.optString("rankScore",""));a.go(1);
            a.message("Review the rank and score, then save");
        }));a.show();
    }
}

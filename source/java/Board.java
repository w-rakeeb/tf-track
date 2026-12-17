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
    int SIZE=10,sort;
    boolean reverse;
    String league="";
    volatile String cacheKey="";
    volatile JSONArray cached;
    final String[] order={"Rank","24h change","Name","League","Score"};
    void sorting(){
        LinearLayout panel=a.panel("Standings");
        a.description(panel,"Sort by");
        MainActivity.Flow options=a.new Flow();panel.addView(options);
        for(int i=0;i<order.length;i++){
            int k=i;options.addView(a.chip(order[i]+(sort==i?(reverse?" ↓":" ↑"):""),sort==i,()->{
                reverse=sort==k?!reverse:k==1||k>=3;sort=k;a.close();change();
            }));
        }
        a.description(panel,"League");MainActivity.Flow filters=a.new Flow();panel.addView(filters);
        for(String name:new String[]{"","Ruby","Diamond","Platinum","Gold","Silver","Bronze"}){
            filters.addView(a.chip(name.isEmpty()?"Any":name,league.equals(name),()->{league=name;a.close();change();}));
        }
        a.description(panel,"Rows per page");
        panel.addView(a.segments(new String[]{"10","25","50"},SIZE==10?0:SIZE==25?1:2,i->{SIZE=new int[]{10,25,50}[i];a.close();change();}));
        a.show();
    }
    static Comparator<JSONObject> comparator(int key,boolean desc){
        Comparator<JSONObject> c;
        switch(key){
            case 1:c=Comparator.comparingInt(v->v.optInt("change"));break;
            case 2:c=Comparator.comparing(v->Stats.value(v,"name"),String.CASE_INSENSITIVE_ORDER);break;
            case 3:c=Comparator.comparingInt(v->v.optInt("leagueNumber"));break;
            case 4:c=Comparator.comparingLong(v->v.optLong(Ladder.metric(v)));break;
            default:c=Comparator.comparingInt(v->v.optInt("rank"));
        }
        return (desc?c.reversed():c).thenComparingInt(v->v.optInt("rank"));
    }
    synchronized JSONObject ordered(int season,String mode,String platform,String term,boolean club,int size,int start,int sort,boolean reverse,String league)throws Exception{
        if(sort==0&&!reverse&&league.isEmpty())return Stats.fetch(season,mode,platform,term,club,false,size,start);
        String k=season+"/"+mode+"/"+platform+"/"+club+"/"+term;
        if(!k.equals(cacheKey)||cached==null){
            JSONObject full=Stats.fetch(season,mode,platform,term,club,false,10000,0);
            JSONArray array=full.getJSONArray("data");if(array.length()!=full.getInt("count"))throw new java.io.IOException();
            cached=array;cacheKey=k;
        }
        ArrayList<JSONObject> list=new ArrayList<>();
        for(int i=0;i<cached.length();i++){JSONObject item=cached.getJSONObject(i);if(league.isEmpty()||tier(item).equalsIgnoreCase(league))list.add(item);}
        list.sort(comparator(sort,reverse));JSONArray page=new JSONArray();
        for(int i=start;i<Math.min(start+size,list.size());i++)page.put(list.get(i));
        return new JSONObject().put("count",list.size()).put("data",page);
    }
    void pager(int total){
        int page=offset/SIZE+1,pages=(total+SIZE-1)/SIZE;
        LinearLayout row=a.box(true);results.addView(row);
        row.addView(a.text(Stats.number(total)+" players",13,620,a.c.muted),a.weight());
        for(int k:new int[]{0,1,2,3}){
            if(k==2){TextView index=a.center(page+" / "+pages,13,660,a.c.ink);a.pad(index,5,0);row.addView(index);}
            int dest=k==0?0:k==1?page-2:k==2?page:pages-1;
            TextView key=a.center(new String[]{"«","‹","›","»"}[k],22,650,a.c.ink);
            key.setContentDescription(new String[]{"First page","Previous","Next","Last page"}[k]);
            a.touch(key,a.c.raised,9,a.c.border,()->{offset=dest*SIZE;fetch();});
            if(dest<0||dest>=pages||dest==page-1){key.setEnabled(false);key.setAlpha(.35f);}
            LinearLayout.LayoutParams lp=a.lp(a.d(34),a.d(38));lp.setMargins(a.d(2),a.d(6),a.d(2),a.d(6));row.addView(key,lp);
        }
    }
    Board(MainActivity activity){a=activity;}
    void open(String tag,boolean fromPlayer){
        a.boardFromMore=a.page==9&&!a.hub.fromBoard;fromProfile=fromPlayer;league="";sort=0;reverse=false;cacheKey="";query=tag;club=false;offset=0;
        if(fromPlayer){season=Stats.CURRENT;mode="";platform="crossplay";}a.go(8);
    }
    void change(){query=a.value(input);offset=0;if(!Stats.multiPlatform(season,mode))platform="crossplay";a.render(false);}
    void render(){
        LinearLayout head=a.box(true);a.body.addView(head);
        TextView seasonBtn=a.button(season==0?"Special":"Season "+season,null,false,()->{
            a.choice("Season",Stats.seasons,Stats.CURRENT-season,i->{
                league="";season=Stats.CURRENT-i;if(!Arrays.asList(Stats.boards[season]).contains(mode))mode=Stats.boards[season][0];change();
            });
        });
        TextView modeBtn=a.button(Stats.title(mode),null,false,()->{
            String[] ids=Stats.boards[season],labels=new String[ids.length];
            for(int i=0;i<ids.length;i++)labels[i]=Stats.title(ids[i]);
            a.choice("Leaderboard",labels,Arrays.asList(ids).indexOf(mode),i->{league="";mode=ids[i];change();});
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
        bar.addView(a.tool(club?TEAM:PERSON,club?"Search by player":"Search by club",()->{club=!club;query="";offset=0;a.render(false);}));a.pad(input,2,6);bar.addView(input,a.weight());bar.addView(a.tool(CLOSE,"Reset search",()->{league="";input.setText("");search();}));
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
        LinearLayout sortBar=a.box(true);a.body.addView(sortBar);
        TextView sortKey=a.text("    "+order[sort]+(reverse?" ↓":" ↑")+"    /    "+(league.isEmpty()?"All leagues":league),14,650,a.c.ink);
        sortBar.addView(sortKey,a.weight());sortBar.addView(a.tool(SLIDERS,"Sort and filter",this::sorting));
        a.touch(sortBar,a.c.surface,12,a.c.border,this::sorting);
        results=a.box(false);a.body.addView(results);fetch();
    }
    void search(){cacheKey="";change();}
    void fetch(){
        a.scroller.scrollTo(0,0);
        int id=++sequence;int current=season,start=offset;String term=query,which=mode,system=platform;boolean byClub=club;
        a.keyboardOff();results.removeAllViews();
        ProgressBar spinner=new ProgressBar(a);results.addView(spinner,a.lp(W,a.d(44)));
        a.description(results,"Loading leaderboard…");
        int sorting=sort,size=SIZE;boolean desc=reverse;String filter=league;
        new Thread(()->{
            try{
                JSONObject json=ordered(current,which,system,term,byClub,size,start,sorting,desc,filter);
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
            a.description(results,league.isEmpty()?"No match on this board. Try another season.":"No matches in "+league+". Change the league filter.");
            if(!query.isEmpty()){results.addView(a.button("Search all modes",SEARCH,true,()->a.hub.lookup(query,club,season)));a.space(results,10);}
            results.addView(a.button("View top players",TROPHY,false,()->{league="";input.setText("");search();}));return;
        }
        pager(total);
        LinearLayout group=a.card(results);
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);if(item==null)continue;
            if(i!=0)a.rule(group);
            LinearLayout r=a.box(true);a.pad(r,10,13);
            TextView place=a.title("#"+item.optInt("rank"),item.optInt("rank")>9999?14:17,item.optInt("rank")<=3?a.c.signal:a.c.muted);
            r.addView(place,a.lp(a.d(53),H));
            LinearLayout names=a.box(false);r.addView(names,a.weight());
            String tag=Stats.value(item,"clubTag");boolean official=!Stats.value(item,"officialClubName").isEmpty();
            LinearLayout who=a.box(true);names.addView(who);
            if(!tag.isEmpty()){
                TextView mark=a.text(tag,11,780,official?0xff17151a:a.c.muted);a.pad(mark,5,2);
                mark.setBackground(a.shape(official?0xffffbf14:a.c.raised,4,0));who.addView(mark);a.gap(who,6);
            }
            who.addView(a.text(Stats.value(item,"name"),15,690,a.c.ink),a.weight());
            String aliases=Directory.identity(item);
            if(!aliases.isEmpty()){a.space(names,4);names.addView(a.text(aliases,11,470,a.c.muted));}
            String move=Stats.movement(item);if(!move.isEmpty())names.addView(a.text("24h "+move,12,620,a.c.signal));
            a.gap(r,5);LinearLayout score=a.box(false);score.setGravity(Gravity.END);r.addView(score,a.lp(a.d(87),H));
            int medal=a.badge(tier(item));if(medal!=0){ImageView icon=new ImageView(a);icon.setImageResource(medal);score.addView(icon,a.lp(a.d(27),a.d(27)));}
            if(!Stats.value(item,"league").isEmpty()){TextView tier=a.title(Stats.value(item,"league"),16,a.c.ink);tier.setGravity(Gravity.END);score.addView(tier);}
            TextView points=a.text(Stats.metric(item,false),12,670,a.c.muted);points.setGravity(Gravity.END);score.addView(points);
            a.touch(r,0,11,0,()->detail(item));group.addView(r);
        }
        if(total>SIZE)pager(total);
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
        if(Explorer.exact(name))a.row(l,CARDS,"Make a card","Use this season and score",CHEVRON,()->{a.close();Runnable make=()->a.hub.studio.importRow(item,season,mode);
            if(a.hub.studio.hasDraft())a.confirm("Replace card draft?","Use this entry for a new card. The current draft will be replaced.","Replace",make);else make.run();});
        boolean saved=a.hub.stars(false).contains(name);
        a.row(l,saved?SAVED:STAR,saved?"Remove from favorites":"Add to favorites",null,null,()->{
            a.hub.toggle(name,false);
            if(!saved)a.prefs.edit().putString("standing:false:"+name.toLowerCase(Locale.ROOT),
                Stats.seasons[Stats.CURRENT-season]+"   /   "+Stats.title(mode)+"  #"+item.optInt("rank")+"   ·   "+Stats.metric(item,false)).apply();
            a.close();
        });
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

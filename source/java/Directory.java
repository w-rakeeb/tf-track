package com.wrakeeb.tftrack;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.JSONObject;
import java.util.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Hub.*;

/** Native public ladders. Season drill-downs and cross-season search share the same board data. */
final class Directory {
    final Hub h;
    final MainActivity a;
    boolean detail,strict,refresh,all=true;
    String chart="*";
    int platform,section;
    String mode="*";
    volatile int generation;
    static final String[] sections={"Standings","Players","Stats","Roster"};
    final android.util.LruCache<String,Ladder.Page> recent=new android.util.LruCache<String,Ladder.Page>(5000){
        @Override protected int sizeOf(String key,Ladder.Page page){
            int size=1+page.players.size()+page.clubs.size();
            for(Ladder.Club group:page.clubs)size+=group.rows.size();
            return size;
        }
    };
    long expires;
    Directory(Hub hub){h=hub;a=h.a;}
    void dispose(){generation++;}
    void reset(){all=true;chart="*";detail=strict=refresh=false;platform=section=0;mode="*";}
    void save(Bundle b){b.putBoolean("allSeasons",all);b.putString("chart",chart);b.putBoolean("detail",detail);b.putBoolean("strict",strict);b.putInt("platformId",platform);b.putInt("section",section);b.putString("modeId",mode);}
    void restore(Bundle b){all=b.getBoolean("allSeasons",true);chart=b.getString("chart","*");detail=b.getBoolean("detail");strict=b.getBoolean("strict");platform=b.getInt("platformId");section=b.getInt("section");mode=b.getString("modeId","*");}
    void reload(){refresh=true;recent.evictAll();h.redraw();}
    void open(String tag,boolean club){h.visit(club?CLUBS:PLAYERS,tag,"",all?Stats.CURRENT:h.season,all,all?mode:"*");}
    void jump(String id,boolean club,int year){h.visit(club?CLUBS:PLAYERS,id,"",year,false,"*");}
    TextView selector(String text,Runnable click){
        TextView v=a.button(text.equals("New search")?text:text+"  ▾",text.equals("New search")?SEARCH:null,false,click);v.setMinHeight(a.d(44));v.setTextSize(14);a.pad(v,7,7);return v;
    }
    void render(){
        boolean club=h.screen==CLUBS;
        String[] ids=all?Seasons.modes(club):Stats.boards[h.season];
        if(!Arrays.asList(ids).contains(mode))mode="*";
        String name=h.term;
        String[] years=new String[1+(club?Stats.CURRENT-Seasons.FIRST_CLUB+1:Stats.seasons.length)];
        years[0]="All Seasons";System.arraycopy(Stats.seasons,0,years,1,years.length-1);
        int index=all?0:1+Stats.CURRENT-h.season;
        String year=index<years.length?years[index]:"Season "+h.season;
        if(!detail){
            a.body.addView(a.banner(club?"Clubs":"Players",club?"Find clubs by tag":"Search for season history",false),a.lp(W,a.d(91)));
            a.space(a.body,11);
        }
        LinearLayout filters=a.box(true);a.body.addView(filters);
        EditText input=detail?null:a.input(club?"Search club tags":"Embark ID or platform alias",name,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,90);
        Runnable remember=()->{if(input!=null)h.term=club?Explorer.clean(a.value(input)):a.value(input);};
        filters.addView(selector(year,()->a.choice("Season",years,index,i->{
            remember.run();all=i==0;h.season=all?Stats.CURRENT:Stats.CURRENT+1-i;mode=chart="*";section=0;h.redraw();
        })),a.weight());a.gap(filters,8);
        if(detail)filters.addView(selector("New search",()->h.visit(h.screen,"","",h.season,all,"*")),a.weight());
        else filters.addView(selector(mode.equals("*")?"All modes":Stats.title(mode),()->{
            String[] labels=new String[ids.length+1];labels[0]="All modes";for(int i=0;i<ids.length;i++)labels[i+1]=Stats.title(ids[i]);
            a.choice("Leaderboard",labels,Arrays.asList(ids).indexOf(mode)+1,i->{remember.run();mode=i==0?"*":ids[i-1];h.redraw();});
        }),a.weight());
        if(!detail){
            a.space(a.body,9);LinearLayout search=a.box(true);search.setBackground(a.shape(a.c.surface,13,a.c.border));a.body.addView(search);
            Runnable run=()->{
                String q=club?Explorer.clean(a.value(input)):a.value(input);
                if(q.isEmpty()){h.term="";h.redraw();return;}
                if(!club&&Explorer.exact(q)&&(platform==0||platform==1)||club&&strict){open(q,club);return;}
                h.term=q;h.redraw();
            };
            input.setSingleLine();input.setImeOptions(3);input.setTextSize(15);a.pad(input,12,6);
            input.setOnEditorActionListener((v,id,e)->{if(id==3||e!=null&&e.getKeyCode()==66&&e.getAction()==0){run.run();return true;}return false;});
            search.addView(input,a.weight());search.addView(a.tool(CLOSE,"Clear",()->{h.term="";h.redraw();}));
            ImageView go=a.tool(SEARCH,"Search",run);go.setImageTintList(android.content.res.ColorStateList.valueOf(a.c.onAccent));a.touch(go,a.c.accent,12,0,run);search.addView(go);
            LinearLayout switches=a.box(true);boolean showing=strict||platform>0;
            TextView options=a.text((showing?"−":"+")+"   Search options",13,620,a.c.muted);options.setMinHeight(a.d(42));
            a.touch(options,0,8,0,()->{boolean open=switches.getVisibility()!=View.VISIBLE;switches.setVisibility(open?View.VISIBLE:View.GONE);options.setText((open?"−":"+")+"   Search options");if(open)Motion.enter(switches,a.d(5));});
            a.body.addView(options);a.body.addView(switches);switches.setVisibility(showing?View.VISIBLE:View.GONE);
            if(!club){
                switches.addView(selector(Ladder.platforms[platform],()->a.choice("Search by",Ladder.platforms,platform,i->{remember.run();platform=i;h.redraw();})),a.weight());a.gap(switches,8);
            }
            CheckBox box=new CheckBox(a);box.setChecked(strict);box.setText("Exact match");box.setTextSize(14);box.setTextColor(a.c.ink);
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(a.c.signal));box.setMinHeight(a.d(42));
            box.setOnCheckedChangeListener((v,on)->{strict=on;if(!name.isEmpty()&&name.equals(a.value(input)))h.redraw();});switches.addView(box,a.weight());
            if(name.isEmpty()){
                Set<String> picks=new LinkedHashSet<>();if(!club&&!h.me().isEmpty())picks.add(h.me());picks.addAll(h.stars(club));
                if(!club)for(Roster.Player p:a.data.active())if(Explorer.exact(p.tag()))picks.add(p.tag());
                if(!picks.isEmpty()){a.space(a.body,9);MainActivity.Flow shortcuts=a.new Flow();a.body.addView(shortcuts);
                    for(String id:picks){if(shortcuts.getChildCount()>=6)break;shortcuts.addView(a.chip(id,false,()->open(id,club)));}}
            }
        }
        if(all&&name.isEmpty()&&club&&mode.equals("*"))a.description(a.body,"The first full club search uses extra data. Wi-Fi recommended.");
        a.space(a.body,12);LinearLayout body=a.box(false);a.body.addView(body);
        if(all&&!name.isEmpty()){h.season=Stats.CURRENT;new Career(this,body,name,club).start();return;}
        if(all){
            for(int y=Stats.CURRENT;y>=1;y--)if(mode.equals("*")||Arrays.asList(Stats.boards[y]).contains(mode)){h.season=y;break;}
        }
        if(club&&h.season<5){a.description(body,"This archive has no club standings. Choose Season 5 or later.");return;}
        String[] selected=detail?ids:!mode.equals("*")?new String[]{mode}:name.isEmpty()?new String[]{ids[0]}:ids;
        fetch(body,name,club,selected);
    }
    void fetch(LinearLayout host,String q,boolean club,String[] modes){
        int token=generation,season=h.season,source=club?0:detail?1:platform;
        boolean exact=detail||strict,force=refresh;refresh=false;
        if(android.os.SystemClock.elapsedRealtime()>expires){recent.evictAll();expires=android.os.SystemClock.elapsedRealtime()+120000;}
        LinearLayout loading=a.box(false);host.addView(loading);
        if(detail){loading.addView(a.banner(club?"["+q+"]":q,Stats.seasons[Stats.CURRENT-season],true,club?"CLUB":"CONTESTANT"),a.lp(W,a.d(105)));a.space(loading,10);}
        ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(modes.length);loading.addView(progress);TextView label=a.center(club?"Ranking clubs…":"Finding players…",14,560,a.c.muted);
        a.pad(label,0,10);loading.addView(label);
        Map<String,Ladder.Page> found=new LinkedHashMap<>();int[] done={0};
        for(String id:modes){
            String key=season+"/"+id+"/"+club+"/"+source+"/"+exact+"/"+q;
            Ladder.Page hit=recent.get(key);
            Explorer.pool.execute(()->{
                if(token!=generation)return;
                Ladder.Page result=hit;
                if(result==null)try{
                    result=club?Ladder.clubs(a.getCacheDir(),season,id,q,exact,force):Ladder.players(a.getCacheDir(),season,id,q,source,exact,force);
                }catch(Exception ignored){}
                Ladder.Page page=result;
                a.main.post(()->{
                    if(token!=generation||a.isDestroyed()||host.getParent()!=a.body)return;
                    if(page!=null){recent.put(key,page);found.put(id,page);}
                    progress.setProgress(++done[0]);label.setText("Checked "+done[0]+" of "+modes.length+" boards");
                    if(done[0]!=modes.length)return;
                    host.removeAllViews();
                    Map<String,Ladder.Page> ordered=new LinkedHashMap<>();boolean capped=false;
                    for(String m:modes)if(found.containsKey(m)){ordered.put(m,found.get(m));capped|=found.get(m).capped;}
                    if(found.size()!=modes.length){
                        a.description(host,(modes.length-found.size())+" unavailable. Some standings may be missing.");
                        host.addView(a.button("Retry",REFRESH,false,this::reload));a.space(host,10);
                    }
                    if(!ordered.isEmpty())draw(host,q,club,ordered);
                    if(capped)a.description(host,"Showing the highest matches. Type more of the name or tag to narrow results.");
                    a.description(host,club?"Club totals from published standings":"Published standings · Enhanced Leaderboard");
                    Motion.enter(host,a.d(10));
                });
            });
        }
    }
    static class Match {
        String id,label="";
        int best=Integer.MAX_VALUE;
        final Map<String,JSONObject> player=new LinkedHashMap<>();
        final Map<String,Ladder.Club> club=new LinkedHashMap<>();
        Match(String key){id=key;}
    }
    static String identity(JSONObject item){
        List<String> names=new ArrayList<>();
        for(String key:new String[]{"steamName","psnName","xboxName"}){
            String s=Stats.value(item,key);
            if(!s.isEmpty())names.add((key.equals("steamName")?"Steam  ":key.equals("psnName")?"PSN  ":"Xbox  ")+s);
        }
        return String.join("   ·   ",names);
    }
    void draw(LinearLayout host,String q,boolean club,Map<String,Ladder.Page> boards){
        Map<String,Match> matches=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        boards.forEach((mode,page)->{
            for(JSONObject row:page.players){
                Match m=matches.computeIfAbsent(Stats.value(row,"name"),Match::new);m.player.put(mode,row);m.best=Math.min(m.best,row.optInt("rank"));
                if(m.label.isEmpty())m.label=identity(row);
            }
            for(Ladder.Club c:page.clubs){
                Match m=matches.computeIfAbsent(c.tag,Match::new);m.club.put(mode,c);m.best=Math.min(m.best,c.rank);if(m.label.isEmpty())m.label=c.name;
            }
        });
        if(matches.isEmpty()){a.description(host,"No published results here. Try another season, name or mode.");return;}
        if(detail&&matches.containsKey(q)){
            Match m=matches.get(q);
            if(club)clubPage(host,m);else playerPage(host,m);
            return;
        }
        List<Match> all=new ArrayList<>(matches.values());
        all.sort((x,y)->Integer.compare(x.best,y.best));
        if(matches.containsKey(q)){Match first=matches.get(q);all.remove(first);all.add(0,first);}
        String top=(this.all?"S"+h.season+"   /   ":"")+"Top "+(club?"clubs":"players")+"   /   "+Stats.title(boards.keySet().iterator().next());
        host.addView(a.title(q.isEmpty()?top:all.size()+(all.size()==1?" match":" matches"),23,a.c.ink));a.space(host,10);
        append(host,all,0,club);
    }
    void append(LinearLayout host,List<Match> all,int offset,boolean club){
        int end=Math.min(all.size(),offset+20);
        for(int i=offset;i<end;i++){
            Match m=all.get(i);LinearLayout card=a.card(host);a.pad(card,13,12);a.touch(card,a.c.surface,14,a.c.border,()->open(m.id,club));
            LinearLayout header=a.box(true);card.addView(header);
            LinearLayout pos=a.box(false);header.addView(pos,a.lp(a.d(64),H));pos.addView(a.text("BEST",10,670,a.c.muted));pos.addView(a.title("#"+m.best,20,a.c.signal));
            LinearLayout col=a.box(false);header.addView(col,a.weight());col.addView(a.text(m.id,16,690,a.c.ink));
            if(!m.label.isEmpty()){a.space(col,4);TextView sub=a.text(m.label,12,480,a.c.muted);sub.setMaxLines(3);col.addView(sub);}
            header.addView(a.icon(CHEVRON,a.c.muted,17));a.space(card,8);
            MainActivity.Flow tags=a.new Flow();card.addView(tags);
            if(club)m.club.forEach((id,c)->tags.addView(a.tag((m.club.size()==1?c.total():Stats.title(id)+"  #"+c.rank)+"  ·  "+c.members+(c.members==1?" player":" players"),3)));
            else {
                String tag=Stats.value(m.player.values().iterator().next(),"clubTag");if(!tag.isEmpty())tags.addView(a.tag("["+tag+"]",3));
                m.player.forEach((id,row)->{
                    String score=Stats.metric(row,false);
                    String league=Stats.value(row,"league");
                    if(m.player.size()==1&&!league.isEmpty())tags.addView(a.tag(league,6));
                    tags.addView(a.tag(Stats.title(id)+(m.player.size()==1&&!score.isEmpty()?"  ·  "+score:"  #"+row.optInt("rank")),1));
                });
            }
            a.space(host,9);
        }
        if(end<all.size()){
            TextView more=a.button("Show more",PLUS,false,()->{});host.addView(more);
            more.setOnClickListener(v->{host.removeView(more);append(host,all,end,club);});
        }
    }
    void hero(LinearLayout host,Match m,boolean club,int count){
        host.addView(a.banner(club?"["+m.id+"]":m.id,"Best  #"+Stats.number(m.best)+"    /    "+count+(count==1?" board":" boards"),true,club?"CLUB":"CONTESTANT"),a.lp(W,a.d(105)));
        h.explorer.tools(host,m.id,club);
    }
    void playerPage(LinearLayout host,Match m){
        hero(host,m,false,m.player.size());
        LinearLayout links=a.card(host);
        for(String key:new String[]{"clubTag","steamName","psnName","xboxName"}){
            for(JSONObject item:m.player.values()){
                String value=Stats.value(item,key);if(value.isEmpty())continue;
                if(key.equals("clubTag"))a.row(links,TEAM,"["+value+"]  "+Stats.value(item,"officialClubName"),"View club",CHEVRON,()->open(value,true));
                else {
                    LinearLayout line=a.box(true);links.addView(line);a.pad(line,14,9);
                    line.addView(a.text(key.equals("steamName")?"Steam":key.equals("psnName")?"PlayStation":"Xbox",13,550,a.c.muted),a.lp(a.d(96),H));
                    line.addView(a.text(value,14,640,a.c.ink),a.weight());
                }break;
            }
        }
        a.space(host,15);host.addView(a.title("Standings",22,a.c.ink));
        m.player.forEach((mode,row)->{
            a.space(host,9);LinearLayout tile=a.card(host);
            a.touch(tile,a.c.surface,14,a.c.border,()->{
                a.board.season=h.season;a.board.mode=mode;a.board.platform="crossplay";a.board.open(m.id,false);
            });
            a.pad(tile,14,13);LinearLayout top=a.box(true);tile.addView(top);
            top.addView(a.text(Stats.title(mode),16,680,a.c.ink),a.weight());int badge=a.badge(a.board.tier(row));
            if(badge!=0){ImageView image=new ImageView(a);image.setImageResource(badge);top.addView(image,a.lp(a.d(30),a.d(30)));a.gap(top,7);}
            top.addView(a.title("#"+Stats.number(row.optInt("rank")),24,a.c.signal));
            a.space(tile,4);tile.addView(a.text(Stats.metric(row,true)+Stats.movement(row),15,600,a.c.ink));
            String label=Stats.label(row);if(!label.isEmpty())tile.addView(a.text(label,13,490,a.c.muted));
        });
    }
    void clubPage(LinearLayout host,Match m){
        hero(host,m,true,m.club.size());
        Map<String,Match> people=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        m.club.forEach((id,group)->{
            for(JSONObject row:group.rows){
                String name=Stats.value(row,"name");if(name.isEmpty())continue;
                Match player=people.computeIfAbsent(name,Match::new);
                player.player.put(id,row);player.best=Math.min(player.best,row.optInt("rank"));
                if(player.label.isEmpty())player.label=identity(row);
            }
        });
        host.addView(a.text((m.label.isEmpty()?"":m.label+"   /   ")+people.size()+(people.size()==1?" player":" players")+" this season",14,560,a.c.muted));
        a.space(host,12);LinearLayout content=a.box(false);
        host.addView(a.segments(sections,section,i->{section=i;clubTab(content,m,people);Motion.enter(content,a.d(8));}));
        a.space(host,10);host.addView(content);clubTab(content,m,people);
    }
    void clubTab(LinearLayout content,Match m,Map<String,Match> people){
        content.removeAllViews();
        if(section==0){
            List<String> ids=new ArrayList<>(m.club.keySet());LinearLayout row=null;
            for(int i=0;i<ids.size();i++){
                String id=ids.get(i);Ladder.Club club=m.club.get(id);
                if(i%2==0){row=a.box(true);row.setBaselineAligned(false);content.addView(row);a.space(content,9);}else a.gap(row,9);
                LinearLayout card=a.box(false);a.touch(card,a.c.surface,13,a.c.border,()->members(id,club));
                a.pad(card,12,12);card.setMinimumHeight(a.d(119));card.setGravity(Gravity.CENTER_VERTICAL);row.addView(card,a.weight());
                card.addView(a.text(Stats.title(id),14,680,a.c.ink));a.space(card,5);
                card.addView(a.title("#"+Stats.number(club.rank),29,a.c.signal));a.space(card,4);card.addView(a.text(club.total(),14,610,a.c.ink));
                a.space(card,8);card.addView(a.text(club.members+(club.members==1?" member":" members")+"   ›",13,530,a.c.muted));
                if(i%2==0&&i==ids.size()-1){a.gap(row,9);row.addView(new Space(a),a.weight());}
            }
            a.description(content,"Club positions use combined member scores on each board. Tap a board to see the contributors.");
        }else if(section==1){
            List<Match> players=new ArrayList<>(people.values());players.sort((x,y)->Integer.compare(x.best,y.best));
            append(content,players,0,false);
        }else if(section==2){
            LinearLayout stats=a.card(content);
            a.row(stats,TEAM,"Visible members",""+people.size(),null,null);a.rule(stats);
            a.row(stats,TROPHY,"Best club position","#"+Stats.number(m.best),null,null);
            for(int i=1;i<Ladder.platformKeys.length;i++){
                int count=0;
                for(Match player:people.values())for(JSONObject row:player.player.values()){
                    if(!Stats.value(row,Ladder.platformKeys[i]).isEmpty()){count++;break;}
                }
                a.rule(stats);a.row(stats,PERSON,Ladder.platforms[i+1],count+" linked",null,null);
            }
            Ladder.Club ranked=m.club.get("");
            if(ranked!=null){
                Map<String,Integer> leagues=new TreeMap<>();
                for(JSONObject row:ranked.rows){String tier=Stats.value(row,"league");if(!tier.isEmpty())leagues.merge(tier,1,Integer::sum);}
                if(!leagues.isEmpty()){a.space(content,12);content.addView(a.title("League breakdown",20,a.c.ink));a.space(content,7);
                    LinearLayout box=a.card(content);leagues.forEach((name,count)->a.row(box,TROPHY,name,count+(count==1?" player":" players"),null,null));}
            }
        }else{
            EditText search=h.entry(content,"Filter roster","",90);
            LinearLayout list=a.box(false);content.addView(list);
            Runnable show=()->{
                list.removeAllViews();String q=a.value(search).toLowerCase(Locale.ROOT);int n=0;
                for(Match player:people.values()){
                    if(!(player.id+" "+player.label).toLowerCase(Locale.ROOT).contains(q))continue;
                    n++;a.row(list,PERSON,player.id,player.label,CHEVRON,()->open(player.id,false));
                }
                if(n==0)a.description(list,"No matching members.");
            };
            search.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int i,int n,int m){}
                public void onTextChanged(CharSequence s,int i,int n,int m){show.run();}
                public void afterTextChanged(android.text.Editable s){}
            });show.run();
        }
    }
    void members(String id,Ladder.Club group){
        LinearLayout l=a.panel(Stats.title(id));
        a.description(l,"#"+group.rank+"  /  "+group.total());
        for(JSONObject item:group.rows){
            String name=Stats.value(item,"name");
            a.row(l,PERSON,name,"#"+item.optInt("rank")+"   ·   "+Stats.metric(item,false),CHEVRON,()->{a.close();open(name,false);});
        }a.show();
    }
}

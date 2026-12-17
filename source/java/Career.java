package com.wrakeeb.tftrack;

import android.widget.*;
import android.view.*;
import java.util.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Seasons.*;

/** A single search session. Only the main thread updates the model or touches views. */
final class Career {
    final Directory d;
    final MainActivity a;
    final LinearLayout host,content;
    final boolean club,exact,detail;
    final int token,source;
    final String query,mode;
    final Seasons data=new Seasons();
    final List<Seasons.Board> boards,failed=new ArrayList<>();
    final Map<Integer,Integer> pending=new LinkedHashMap<>();
    final ProgressBar progress;
    final TextView status,retry;
    boolean dirty,capped;
    int done,limit=20;
    Career(Directory directory,LinearLayout host,String query,boolean club){
        d=directory;a=d.a;this.host=host;this.query=query;this.club=club;
        token=d.generation;mode=d.mode;detail=d.detail;source=club?0:detail?1:d.platform;exact=detail||d.strict;
        boards=plan(club,mode);
        content=a.box(false);
        progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(a.c.signal));
        progress.setMax(boards.size());
        status=a.text("",13,540,a.c.muted);
        retry=a.button("Retry missing boards",REFRESH,false,this::retry);
    }
    void start(){
        boolean force=d.refresh;d.refresh=false;
        if(android.os.SystemClock.elapsedRealtime()>d.expires){
            d.recent.evictAll();d.expires=android.os.SystemClock.elapsedRealtime()+120000;
        }
        if(detail){
            host.addView(a.banner(club?"["+query+"]":query,"All Seasons   /   "+(mode.equals("*")?"All modes":Stats.title(mode)),true,club?"CLUB":"CONTESTANT"),a.lp(W,a.d(105)));
            d.h.explorer.tools(host,query,club);
            host.addView(a.segments(new String[]{"Overview","Career","Seasons",club?"Members":"Identity"},d.section,i->{
                d.section=i;limit=20;paint();Motion.enter(content,a.d(7));
            }));
            a.space(host,10);
        }
        host.addView(status);host.addView(progress);host.addView(retry);a.space(host,6);host.addView(content);
        for(Seasons.Board b:boards)pending.merge(b.year,1,Integer::sum);
        update();
        for(Seasons.Board b:boards)load(b,force);
    }
    boolean live(){return token==d.generation&&!a.isDestroyed()&&host.getParent()==a.body;}
    void load(Seasons.Board b,boolean force){
        String key=b.year+"/"+b.mode+"/"+club+"/"+source+"/"+exact+"/"+query;
        Ladder.Page hit=force?null:d.recent.get(key);
        Explorer.pool.execute(()->{
            if(token!=d.generation)return;
            Ladder.Page page=hit;
            if(page==null)try{
                page=club?Ladder.clubs(a.getCacheDir(),b.year,b.mode,query,exact,force)
                         :Ladder.players(a.getCacheDir(),b.year,b.mode,query,source,exact,force);
            }catch(Exception ignored){}
            Ladder.Page result=page;
            a.main.post(()->{
                if(!live())return;
                if(result==null)failed.add(b);
                else{
                    d.recent.put(key,result);
                    if(club&&!exact){
                        // Exact tag rows already include contributors, even in a partial search.
                        Ladder.Page single=new Ladder.Page();
                        for(Ladder.Club group:result.clubs)if(group.tag.equalsIgnoreCase(query))single.clubs.add(group);
                        d.recent.put(b.year+"/"+b.mode+"/true/0/true/"+query,single);
                    }
                    capped|=result.capped;
                    data.accept(b,result);
                }
                done++;pending.merge(b.year,-1,Integer::sum);update();
                if(!dirty&&(done==boards.size()||d.section==2||result!=null&&(!result.players.isEmpty()||!result.clubs.isEmpty()))){
                    dirty=true;
                    a.main.postDelayed(()->{dirty=false;if(live())paint();},done==boards.size()?0:260);
                }
            });
        });
    }
    void update(){
        boolean complete=done==boards.size();
        status.setText((complete?(done-failed.size())+((done-failed.size())==1?" board checked":" boards checked"):"Checking "+done+" / "+boards.size()+" boards")
            +(failed.isEmpty()?"":"   ·   "+failed.size()+" unavailable")+(capped?"   ·   Limited matches":""));
        progress.setProgress(done);
        retry.setVisibility(complete&&!failed.isEmpty()?View.VISIBLE:View.GONE);
    }
    void retry(){
        List<Seasons.Board> missing=new ArrayList<>(failed);failed.clear();done-=missing.size();update();
        for(Seasons.Board b:missing){pending.merge(b.year,1,Integer::sum);load(b,true);}
        paint();
    }
    String label(Result r){return "S"+r.board.year+"  ·  "+Stats.title(r.board.mode);}
    void paint(){
        content.removeAllViews();
        if(!detail){results();return;}
        History h=data.matches.get(query);
        if(h==null&&d.section==2){
            timeline(new History(query));return;
        }
        if(h==null){
            if(done==boards.size())a.description(content,failed.size()==done?"Standings unavailable. Try again.":failed.isEmpty()?capped?"No match in the first 250 entries. Narrow the search.":"No published results for this search.":"No matches on the boards that loaded.");
            return;
        }
        if(done==boards.size()&&failed.isEmpty()&&mode.equals("*")&&d.h.stars(club).contains(h.id))
            a.prefs.edit().putString("standing:"+club+":"+h.id.toLowerCase(Locale.ROOT),seasonCount(h)+"   ·   Best #"+h.best.position+"   /   "+label(h.best)).apply();
        if(d.section==0)overview(h);
        else if(d.section==1)charts(h);
        else if(d.section==2)timeline(h);
        else if(club)members(h);else identity(h);
    }
    void results(){
        if(capped)a.description(content,"Some boards returned only their top matches. Narrow your search for more.");
        List<History> list=new ArrayList<>(data.matches.values());
        list.sort(Comparator.comparingInt(h->h.id.equalsIgnoreCase(query)?0:h.best.position));
        if(list.isEmpty()&&done==boards.size()){
            a.description(content,failed.size()==done?"Standings unavailable. Try again.":"No matches on the boards that loaded.");return;
        }
        for(History h:list.subList(0,Math.min(limit,list.size()))){
            a.row(a.card(content),club?TEAM:PERSON,h.id,seasonCount(h)+"   /   Best #"+Stats.number(h.best.position)+"   ·   "+label(h.best),CHEVRON,()->d.open(h.id,club));
            a.space(content,8);
        }
        more(list.size());
    }
    void more(int size){
        if(size>limit)content.addView(a.button("Show more",PLUS,false,()->{limit+=20;paint();}));
    }
    String seasonCount(History h){int n=h.years.size();return n+(n==1?" season":" seasons");}
    void heading(String title){
        a.space(content,9);content.addView(a.title(title,22,a.c.ink));a.space(content,8);
    }
    void jump(History h,int year){d.jump(h.id,club,year);}
    void highlight(History h,Result r,String title,String value){
        LinearLayout tile=a.card(content);a.pad(tile,15,12);
        a.touch(tile,a.c.surface,14,a.c.border,()->jump(h,r.board.year));
        LinearLayout line=a.box(true);tile.addView(line);
        line.addView(a.text(title,14,620,a.c.ink),a.weight());
        line.addView(a.title(value,25,a.c.signal));a.space(tile,3);
        String detail=value.equals(r.score())?"#"+Stats.number(r.position):r.summary();
        tile.addView(a.text(label(r)+(detail.isEmpty()?"":"   /   "+detail),13,520,a.c.muted));
        a.space(content,8);
    }
    void overview(History h){
        highlight(h,h.best,"Best placement","#"+Stats.number(h.best.position));
        if(h.ranked!=null&&h.ranked!=h.best)highlight(h,h.ranked,"Best ranked finish","#"+Stats.number(h.ranked.position));
        if(h.peak!=null&&h.peak!=h.ranked&&h.peak!=h.best)highlight(h,h.peak,"Peak ranked score",h.peak.score());
        heading(seasonCount(h)+"   /   "+h.count+(h.count==1?" result":" results"));
        h.years.forEach((year,items)->{
            Result best=Collections.min(items.values(),Comparator.comparingInt(r->r.position));
            a.row(a.card(content),CALENDAR,"Season "+year,Stats.title(best.board.mode)+"  #"+Stats.number(best.position)+(items.size()==1?"":"   ·   +"+(items.size()-1)+" more"),CHEVRON,()->jump(h,year));
            a.space(content,7);
        });
        a.description(content,club?"Club positions use visible member totals. Tags can be reused.":"Only published results for this Embark ID are included.");
    }
    void timeline(History h){
        pending.forEach((year,left)->{
            boolean unavailable=failed.stream().anyMatch(b->b.year==year);
            Map<String,Result> items=h.years.get(year);
            LinearLayout card=a.card(content);a.space(content,9);
            String note=left>0?"Checking…":unavailable?"Incomplete":items==null?"No published result":"";
            a.row(card,null,"Season "+year,note,CHEVRON,()->jump(h,year));
            if(items==null)return;
            for(Result r:items.values()){
                a.rule(card);
                a.row(card,TROPHY,Stats.title(r.board.mode)+"   #"+Stats.number(r.position),r.summary(),CHEVRON,()->{
                    if(club)d.members(r.board.mode,r.club);else jump(h,year);
                });
            }
        });
    }
    String serial(List<Integer> years){
        List<String> parts=new ArrayList<>();for(int year:years)parts.add("S"+year);return String.join("  ·  ",parts);
    }
    void identity(History h){
        Map<String,List<Integer>> clubs=h.sightings("clubTag");
        if(!clubs.isEmpty()){
            heading("Club history");
            clubs.forEach((tag,years)->{a.row(a.card(content),TEAM,"["+tag+"]",serial(years),CHEVRON,()->d.h.lookup(tag,true,Stats.CURRENT));a.space(content,6);});
        }
        heading("Platform names");
        LinearLayout card=a.card(content);
        for(int i=1;i<Ladder.platformKeys.length;i++){
            String platform=Ladder.platforms[i+1];
            h.sightings(Ladder.platformKeys[i]).forEach((name,years)->a.row(card,null,name,platform+"   /   "+serial(years),null,null));
        }
        a.description(content,card.getChildCount()==0?"No platform names published.":"Names listed under this exact ID. A different Embark ID is treated separately.");
    }
    void members(History h){
        Map<String,List<Integer>> people=h.sightings("name");
        heading(people.size()+" visible players");
        a.description(content,"Grouped by last appearance. Earlier results don’t confirm that someone left the club.");
        int count=0,previous=-1;
        for(Map.Entry<String,List<Integer>> entry:people.entrySet()){
            if(count++>=limit)break;
            int latest=entry.getValue().get(0);
            if(latest!=previous){heading(latest==Stats.CURRENT?"This season":"Last seen in S"+latest);previous=latest;}
            a.row(a.card(content),PERSON,entry.getKey(),serial(entry.getValue()),CHEVRON,()->d.h.lookup(entry.getKey(),false,Stats.CURRENT));
            a.space(content,6);
        }
        more(people.size());
    }
    void charts(History h){
        List<String> ids=new ArrayList<>(),labels=new ArrayList<>();
        for(String id:modes(club))if(h.years.values().stream().anyMatch(m->m.containsKey(id))){
            ids.add(id);labels.add(Stats.title(id));
        }
        int index=Math.max(0,ids.indexOf(d.chart));String selected=ids.get(index);
        content.addView(d.selector(labels.get(index),()->a.choice("Compare placements",labels.toArray(new String[0]),index,i->{
            d.chart=ids.get(i);paint();
        })));
        Map<Integer,Integer> ranks=new LinkedHashMap<>(),sizes=new LinkedHashMap<>();
        h.years.forEach((y,items)->{
            Result r=items.get(selected);if(r!=null)ranks.put(y,r.position);
        });
        heading("Placement");
        graph(h,ranks,true);
        if(club){
            for(List<Integer> years:h.sightings("name").values())for(int y:years)sizes.merge(y,1,Integer::sum);
            heading("Visible members");
            graph(h,sizes,false);
        }
        a.description(content,"Longer bars show better placements"+(club?" or more visible players":"")+". Only seasons with published matches appear.");
    }
    void graph(History h,Map<Integer,Integer> values,boolean rank){
        if(values.isEmpty())return;
        LinearLayout card=a.card(content);a.pad(card,12,6);
        int max=Collections.max(values.values()),min=Collections.min(values.values());
        values.forEach((year,n)->{
            LinearLayout line=a.box(true);line.setMinimumHeight(a.d(42));card.addView(line);
            a.touch(line,0,8,0,()->jump(h,year));
            line.addView(a.text("S"+year,14,640,a.c.ink),a.lp(a.d(44),H));
            LinearLayout track=a.box(true);line.addView(track,a.weight());track.setWeightSum(1f);
            track.setBackground(a.shape(a.c.raised,5,0));
            float fraction=rank?(max==min?1f:.09f+.91f*(max-n)/(max-min)):n/(float)max;
            View bar=new View(a);bar.setBackground(a.shape(a.c.signal,5,0));track.addView(bar,new LinearLayout.LayoutParams(0,a.d(9),fraction));
            TextView text=a.text((rank?"#":"")+Stats.number(n),14,670,a.c.ink);text.setGravity(Gravity.END);
            line.addView(text,a.lp(a.d(78),H));
        });
    }
}

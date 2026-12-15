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

import java.util.concurrent.*;
import android.net.Uri;
import static com.wrakeeb.tftrack.Hub.*;

/** Federates a season of public boards without depending on experimental account routes. */
final class Explorer {
    final Hub h;
    final MainActivity a;
    static final ExecutorService pool=Executors.newFixedThreadPool(3);
    final Map<String,List<JSONObject>> cache=new LinkedHashMap<>();
    long expires;
    volatile int generation;
    Explorer(Hub h){this.h=h;a=h.a;}
    static boolean exact(String text){return text.matches(".+#[0-9]{4}");}
    static String clean(String q){return q.replaceAll("^\\[|\\]$","").trim();}
    void render(){
        generation++;
        boolean mine=h.screen==PROFILE,club=h.screen==CLUBS,compare=h.screen==COMPARE;
        String q=mine?h.me():h.term;
        if(mine){
            a.body.addView(a.banner(q.isEmpty()?"My profile":q,"Local profile  /  Public stats",true),a.lp(W,a.d(113)));a.space(a.body,10);
            if(q.isEmpty()){a.description(a.body,"Enter your full Embark ID to see public results and add yourself to a team.");
                a.body.addView(a.button("Add Embark ID",PLUS,true,h::profilePrompt));return;}
        }
        LinearLayout head=a.box(true);a.body.addView(head);
        head.addView(a.title(compare?"Versus":club?"Club tag":"Season stats",23,a.c.ink),a.weight());
        TextView season=a.button(Stats.seasons[Stats.CURRENT-h.season]+"  ▾",null,false,()->{});
        a.pad(season,12,7);season.setMinHeight(a.d(45));season.setTextSize(14);head.addView(season);
        EditText left=null,right=null;
        if(!mine){
            a.space(a.body,9);left=h.entry(a.body,club?"Club tag":compare?"First Embark ID  •  Name#0000":"Embark ID or platform alias",q,90);
            if(compare){a.space(a.body,8);right=h.entry(a.body,"Second Embark ID  •  Name#0000",h.second,90);}
        }
        EditText first=left,other=right;
        Runnable search=()->{
            if(first!=null){
                String name=a.value(first);if(club)name=clean(name);
                if(name.isEmpty()||compare&&!exact(name)){first.setError(compare?"Enter a full Embark ID":"Enter a search");return;}
                if(compare&&!exact(a.value(other))){other.setError("Enter a full Embark ID");return;}
                h.term=name;if(compare)h.second=a.value(other);
            }
            h.redraw();
        };
        season.setOnClickListener(v->a.choice("Season",Stats.seasons,Stats.CURRENT-h.season,i->{
            h.season=Stats.CURRENT-i;if(first!=null){h.term=a.value(first);if(compare)h.second=a.value(other);}h.redraw();
        }));
        if(!mine){
            EditText last=compare?right:left;last.setImeOptions(3);
            last.setOnEditorActionListener((v,id,e)->{if(id==3){search.run();return true;}return false;});
            a.space(a.body,9);a.body.addView(a.button(compare?"Compare players":"Search all modes",compare?ACTIVITY:SEARCH,true,search));
        }
        if(q.isEmpty()||compare&&(!exact(q)||!exact(h.second))){
            if(!club){
                LinkedHashSet<String> recent=new LinkedHashSet<>();if(!h.me().isEmpty())recent.add(h.me());
                recent.addAll(h.stars(false));for(Player p:a.data.active())recent.add(p.tag());
                if(!recent.isEmpty()){a.heading("Quick pick");MainActivity.Flow flow=a.new Flow();a.body.addView(flow);
                    for(String tag:recent){if(flow.getChildCount()>=20)break;
                        flow.addView(a.chip(tag,false,()->{
                            if(compare&&(other.hasFocus()||first.length()>0&&other.length()==0))other.setText(tag);
                            else {first.setText(tag);if(compare)other.requestFocus();else search.run();}
                        }));
                    }
                }
            }
            a.description(a.body,club?"Search a tag to find clubs and members on this season’s boards.":compare?"Compare two full Embark IDs in the same season.":"Only published standings are searchable. Use a full Embark ID for an exact match.");
            return;
        }
        a.space(a.body,12);
        LinearLayout result=a.box(false);a.body.addView(result);
        fetch(result,club?clean(q):q,club,compare,mine);
    }
    void fetch(LinearLayout result,String q,boolean club,boolean compare,boolean mine){
        int season=h.season,cancelled=generation;
        String[] ids=Stats.boards[season],terms=compare?new String[]{q,h.second}:new String[]{q};
        int total=ids.length*terms.length;
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(total);result.addView(bar);
        TextView txt=a.center("Checking standings…",14,520,a.c.muted);a.pad(txt,0,12);result.addView(txt);
        List<List<JSONObject>> findings=new ArrayList<>(Collections.nCopies(total,null));
        int[] done={0},failed={0},capped={0};
        if(android.os.SystemClock.elapsedRealtime()>expires){cache.clear();expires=android.os.SystemClock.elapsedRealtime()+120000;}
        for(int n=0;n<total;n++){
            int idx=n;String mode=ids[n%ids.length],term=terms[n/ids.length];
            String key=season+"|"+mode+"|"+club+"|"+term;
            List<JSONObject> hit=cache.get(key);
            pool.execute(()->{
                if(cancelled!=generation)return;
                List<JSONObject> rows=new ArrayList<>();boolean ok=true,more=false;
                try{
                    if(hit!=null)rows=hit;
                    else {
                        JSONObject json=Stats.fetch(season,mode,"crossplay",term,club,false,club?150:40,0);
                        JSONArray items=json.getJSONArray("data");more=json.optInt("count")>items.length();
                        for(int i=0;i<items.length();i++){
                            JSONObject item=items.getJSONObject(i);String name=Stats.value(item,"name");
                            if(!name.isEmpty()&&(club||!exact(term)||name.equalsIgnoreCase(term)))rows.add(item);
                        }
                    }
                }catch(Exception ex){ok=false;}
                boolean success=ok,truncated=more;List<JSONObject> data=rows;
                a.main.post(()->{
                    if(a.isDestroyed()||cancelled!=generation||a.page!=9||result.getParent()!=a.body)return;
                    if(!success)failed[0]++;
                    else if(truncated)capped[0]++;
                    else if(cache.size()<100)cache.put(key,data);
                    findings.set(idx,data);bar.setProgress(++done[0]);txt.setText("Checked "+done[0]+" of "+total+" boards");
                    if(done[0]<total)return;
                    result.removeAllViews();
                    if(compare)compare(result,ids,terms,findings);
                    else if(club)clubs(result,ids,q,findings);
                    else players(result,ids,q,findings,mine);
                    if(failed[0]>0){a.description(result,failed[0]+" boards unavailable. Results may be incomplete.");result.addView(a.button("Retry",REFRESH,false,h::redraw));}
                    if(capped[0]>0)a.description(result,"Some boards have more matches. Narrow your search or page through Ranks.");
                    if(failed[0]==0&&!any(findings))a.description(result,"No entries in this season’s published standings. Try a different season or spelling.");
                    String path=compare?"compare":club?"clubs": "players";
                    if(!compare&&(club||exact(q)))path+="/"+Uri.encode(q);
                    String link="https://the-finals-leaderboard.com/"+path;
                    a.row(result,TROPHY,"Enhanced Leaderboard","Community data · the-finals-leaderboard.com",OPEN,()->a.open(link));
                    Motion.enter(result,a.d(12));
                });
            });
        }
    }
    static boolean any(List<List<JSONObject>> rows){for(List<JSONObject> x:rows)if(!x.isEmpty())return true;return false;}
    void tools(LinearLayout l,String name,boolean club){
        LinearLayout head=a.box(true);l.addView(head);a.pad(head,4,0);head.addView(a.text(name,19,720,a.c.ink),a.weight());
        boolean star=h.stars(club).contains(name);
        head.addView(a.tool(star?SAVED:STAR,star?"Remove from favorites":"Favorite",()->{h.toggle(name,club);a.render(true);}));
        if(!club)head.addView(a.tool(ACTIVITY,"Compare",()->h.visit(COMPARE,name,"",h.season)));
        head.addView(a.tool(COPY,"Copy",()->a.copy(name)));
    }
    void players(LinearLayout l,String[] modes,String q,List<List<JSONObject>> rows,boolean mine){
        Map<String,List<Integer>> map=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(int i=0;i<rows.size();i++)for(JSONObject item:rows.get(i))map.computeIfAbsent(Stats.value(item,"name"),k->new ArrayList<>()).add(i);
        if(!exact(q)){
            LinearLayout group=a.card(l);int count=0;
            for(Map.Entry<String,List<Integer>> e:map.entrySet()){
                String name=e.getKey();if(count++>=60){a.description(l,"Showing 60 players. Refine the search to see others.");break;}
                a.row(group,PERSON,name,e.getValue().size()==1?"1 board":e.getValue().size()+" boards",CHEVRON,()->h.lookup(name,false,h.season));
            }return;
        }
        String name=map.isEmpty()?q:map.keySet().iterator().next();
        tools(l,name,false);
        if(mine){LinearLayout links=a.box(true);l.addView(links);links.addView(a.button("Card studio",null,false,()->h.visit(CARD,name,"",h.season)),a.weight());a.gap(links,8);links.addView(a.button("Teams",null,false,()->h.visit(TEAMS)),a.weight());a.space(l,10);}
        if(map.isEmpty())return;
        LinearLayout info=a.card(l);
        String[] fields={"clubTag","steamName","psnName","xboxName"},labels={"Club","Steam","PlayStation","Xbox"};
        for(int i=0;i<fields.length;i++)for(List<JSONObject> board:rows){
            if(board.isEmpty())continue;
            JSONObject first=board.get(0);String v=Stats.value(first,fields[i]);if(v.isEmpty())continue;
            if(i==0)a.row(info,TEAM,"["+v+"]  "+Stats.value(first,"officialClubName"),"Club members",CHEVRON,()->h.lookup(v,true,h.season));
            else{LinearLayout row=a.box(true);a.pad(row,14,9);info.addView(row);row.addView(a.text(labels[i],13,520,a.c.muted),a.lp(a.d(95),H));row.addView(a.text(v,14,610,a.c.ink),a.weight());}
            break;
        }
        for(int i=0;i<modes.length;i++)if(!rows.get(i).isEmpty()){
            JSONObject item=rows.get(i).get(0);String mode=modes[i];a.space(l,10);
            LinearLayout box=a.card(l);a.pad(box,15,13);LinearLayout title=a.box(true);box.addView(title);
            title.addView(a.text(Stats.title(mode),17,670,a.c.ink),a.weight());title.addView(a.title("#"+Stats.number(item.optInt("rank")),24,a.c.signal));
            String sub=Stats.metric(item,true)+Stats.movement(item);a.space(box,4);box.addView(a.text(sub,15,580,a.c.ink));
            String tag=Stats.label(item);if(!tag.isEmpty()){a.space(box,4);box.addView(a.text(tag,13,490,a.c.muted));}
            a.touch(box,a.c.surface,14,a.c.border,()->{a.board.season=h.season;a.board.mode=mode;a.board.platform="crossplay";a.board.open(name,false);});
        }
    }
    void clubs(LinearLayout l,String[] modes,String q,List<List<JSONObject>> rows){
        Map<String,Set<String>> groups=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String,String> full=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String,List<String>> people=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(int i=0;i<modes.length;i++)for(JSONObject item:rows.get(i)){
            String tag=Stats.value(item,"clubTag");if(tag.isEmpty())continue;
            String name=Stats.value(item,"name");groups.computeIfAbsent(tag,k->new TreeSet<>()).add(name);
            String label=Stats.value(item,"officialClubName");if(!label.isEmpty())full.put(tag,label);
            if(tag.equalsIgnoreCase(q))people.computeIfAbsent(name,k->new ArrayList<>()).add(Stats.title(modes[i])+" #"+Stats.number(item.optInt("rank")));
        }
        if(!people.isEmpty()){
            tools(l,q.toUpperCase(Locale.ROOT),true);
            String title=full.getOrDefault(q,"");
            a.description(l,(title.isEmpty()?"":title+"   /   ")+people.size()+" visible members");
            LinearLayout group=a.card(l);
            for(Map.Entry<String,List<String>> e:people.entrySet()){
                String name=e.getKey();a.row(group,PERSON,name,String.join("  ·  ",e.getValue()),CHEVRON,()->h.lookup(name,false,h.season));
            }
        }
        groups.remove(q);
        if(!groups.isEmpty()){
            a.description(l,"Other matching tags");LinearLayout group=a.card(l);int n=0;
            for(String tag:groups.keySet()){
                if(n++==40)break;
                a.row(group,TEAM,"["+tag+"] "+full.getOrDefault(tag,""),groups.get(tag).size()+" visible",CHEVRON,()->h.lookup(tag,true,h.season));
            }
        }
    }
    void compare(LinearLayout l,String[] ids,String[] terms,List<List<JSONObject>> rows){
        if(!any(rows))return;
        LinearLayout names=a.box(true);l.addView(names);
        for(String term:terms){
            TextView text=a.center(term,15,680,a.c.ink);a.pad(text,4,9);a.touch(text,a.c.wash,10,0,()->h.lookup(term,false,h.season));
            names.addView(text,a.weight());if(names.getChildCount()==1)a.gap(names,8);
        }
        for(int i=0;i<ids.length;i++){
            List<JSONObject> x=rows.get(i),y=rows.get(i+ids.length);if(x.isEmpty()&&y.isEmpty())continue;
            a.space(l,10);LinearLayout box=a.card(l);a.pad(box,8,12);box.addView(a.center(Stats.title(ids[i]),14,640,a.c.muted));a.space(box,7);
            LinearLayout sides=a.box(true);box.addView(sides);
            for(List<JSONObject> side:Arrays.asList(x,y)){
                LinearLayout col=a.box(false);a.pad(col,4,3);sides.addView(col,a.weight());
                if(side.isEmpty()){col.addView(a.center("—",20,600,a.c.muted));continue;}
                JSONObject item=side.get(0);List<JSONObject> other=side==x?y:x;
                boolean ahead=!other.isEmpty()&&item.optInt("rank")<other.get(0).optInt("rank");
                col.addView(a.center("#"+Stats.number(item.optLong("rank")),20,720,ahead?a.c.signal:a.c.ink));
                col.addView(a.center(Stats.metric(item,true),13,550,a.c.ink));String label=Stats.label(item);
                if(!label.isEmpty())col.addView(a.center(label,12,450,a.c.muted));
            }
        }
        a.description(l,"A dash means no published result was returned. Tap a name to see their profile.");
    }
}

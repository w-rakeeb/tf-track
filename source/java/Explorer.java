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
    static boolean exact(String text){return text.matches("[^#\\p{Cntrl}]{1,85}#[0-9]{4}")&&text.equals(text.trim());}
    static String clean(String q){return q.replaceAll("^\\[|\\]$","").trim();}
    void render(){
        generation++;
        boolean mine=h.screen==PROFILE,compare=h.screen==COMPARE;
        String q=mine?h.me():h.term;
        if(mine){
            String bio=a.prefs.getString("bio","");
            a.body.addView(a.banner(q.isEmpty()?"My profile":q,q.isEmpty()?"Your contestant ID":bio.isEmpty()?"Local profile   /   Public stats":bio,true),a.lp(W,a.d(105)));a.space(a.body,9);
            if(!q.isEmpty()){
                LinearLayout links=a.box(true);a.body.addView(links);
                links.addView(a.button("Career",ACTIVITY,false,()->h.lookup(q,false,Stats.CURRENT)),a.weight());a.gap(links,8);
                links.addView(a.button("Teams",TEAM,false,()->h.visit(TEAMS)),a.weight());a.space(a.body,14);
            }
            if(q.isEmpty()){a.description(a.body,"Enter your full Embark ID to see public results and add yourself to a team.");
                a.body.addView(a.button("Add Embark ID",PLUS,true,h::profilePrompt));return;}
        }
        LinearLayout head=a.box(true);a.body.addView(head);
        head.addView(a.title(compare?"Versus":"Season stats",23,a.c.ink),a.weight());
        TextView season=a.button(Stats.seasons[Stats.CURRENT-h.season]+"  ▾",null,false,()->{});
        a.pad(season,12,7);season.setMinHeight(a.d(45));season.setTextSize(14);head.addView(season);
        EditText left=null,right=null;
        if(!mine){
            a.space(a.body,9);left=h.entry(a.body,compare?"First Embark ID  •  Name#0000":"Embark ID or platform alias",q,90);
            if(compare){a.space(a.body,8);right=h.entry(a.body,"Second Embark ID  •  Name#0000",h.second,90);}
        }
        EditText first=left,other=right;
        Runnable search=()->{
            if(first!=null){
                String name=a.value(first);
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
            if(compare){
                LinkedHashSet<String> recent=new LinkedHashSet<>();if(!h.me().isEmpty())recent.add(h.me());
                recent.addAll(h.stars(false));for(Player p:a.data.active())if(exact(p.tag()))recent.add(p.tag());
                if(!recent.isEmpty()){a.heading("Quick pick");MainActivity.Flow flow=a.new Flow();a.body.addView(flow);
                    for(String tag:recent){if(flow.getChildCount()>=20)break;
                        flow.addView(a.chip(tag,false,()->{
                            if(compare&&(other.hasFocus()||first.length()>0&&other.length()==0))other.setText(tag);
                            else {first.setText(tag);if(compare)other.requestFocus();else search.run();}
                        }));
                    }
                }
            }
            a.description(a.body,compare?"Compare two full Embark IDs in the same season.":"Only published standings are searchable. Use a full Embark ID for an exact match.");
            return;
        }
        a.space(a.body,12);
        LinearLayout result=a.box(false);a.body.addView(result);
        fetch(result,q,compare,mine);
    }
    void fetch(LinearLayout result,String q,boolean compare,boolean mine){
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
            String key=season+"|"+mode+"|"+term;
            List<JSONObject> hit=cache.get(key);
            pool.execute(()->{
                if(cancelled!=generation)return;
                List<JSONObject> rows=new ArrayList<>();boolean ok=true,more=false;
                try{
                    if(hit!=null)rows=hit;
                    else {
                        JSONObject json=Stats.fetch(season,mode,"crossplay",term,false,false,40,0);
                        JSONArray items=json.getJSONArray("data");more=json.optInt("count")>items.length();
                        for(int i=0;i<items.length();i++){
                            JSONObject item=items.getJSONObject(i);String name=Stats.value(item,"name");
                            if(!name.isEmpty()&&(!exact(term)||name.equalsIgnoreCase(term)))rows.add(item);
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
                    else players(result,ids,q,findings,mine);
                    if(failed[0]>0){a.description(result,failed[0]+" boards unavailable. Results may be incomplete.");result.addView(a.button("Retry",REFRESH,false,h::redraw));}
                    if(capped[0]>0)a.description(result,"Some boards have more matches. Narrow your search or page through Ranks.");
                    if(failed[0]==0&&!any(findings))a.description(result,"No entries in this season’s published standings. Try a different season or spelling.");
                    a.description(result,"Published standings · Enhanced Leaderboard");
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
        String name=map.isEmpty()?q:map.keySet().iterator().next();
        tools(l,name,false);
        if(mine&&!map.isEmpty()){
            int best=-1,count=0;
            for(int i=0;i<modes.length;i++)if(!rows.get(i).isEmpty()){
                count++;
                if(best<0||rows.get(i).get(0).optInt("rank")<rows.get(best).get(0).optInt("rank"))best=i;
            }
            int index=best;
            JSONObject row=rows.get(index).get(0);
            LinearLayout hero=a.card(l);
            a.row(hero,TROPHY,"#"+Stats.number(row.optLong("rank"))+"   /   "+Stats.title(modes[index]),
                "Best placement across "+count+(count==1?" board":" boards"),null,null);
            a.rule(hero);
            a.row(hero,CARDS,"Make a card",Stats.metric(row,false),CHEVRON,()->{
                Runnable make=()->h.studio.importRow(row,h.season,modes[index]);
                if(h.studio.hasDraft())a.confirm("Replace card draft?","Use your best placement for this season.","Replace",make);else make.run();
            });
            a.space(l,10);
        }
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
    void compare(LinearLayout l,String[] ids,String[] terms,List<List<JSONObject>> rows){
        LinearLayout names=a.box(true);l.addView(names);
        int[] wins={0,0},boards={0,0};int shared=0;
        for(int i=0;i<ids.length;i++){
            List<JSONObject> left=rows.get(i),right=rows.get(i+ids.length);
            if(!left.isEmpty())boards[0]++;if(!right.isEmpty())boards[1]++;
            if(left.isEmpty()||right.isEmpty())continue;
            shared++;int diff=Integer.compare(left.get(0).optInt("rank"),right.get(0).optInt("rank"));
            if(diff!=0)wins[diff<0?0:1]++;
        }
        for(int i=0;i<2;i++){
            String term=terms[i];LinearLayout pane=a.box(false);a.pad(pane,8,13);
            a.touch(pane,a.c.surface,13,a.c.border,()->h.lookup(term,false,h.season));
            pane.addView(a.center(term,15,680,a.c.ink));a.space(pane,7);
            pane.addView(a.center(boards[i]+" boards",13,600,a.c.muted));
            if(shared>0)pane.addView(a.center("Ahead in "+wins[i],16,740,a.c.signal));
            names.addView(pane,a.weight());if(i==0)a.gap(names,8);
        }
        a.description(l,shared==0?"No shared boards found. Try another season.":"Higher placements across "+shared+" shared "+(shared==1?"board":"boards"));
        String[] metrics={"rank","league","rankScore","cashouts","fans","points","score","tournamentWins","fame","xp","level","change","sponsor","clubTag","currentProgress","goal"};
        String[] labels={"Place","League","Rank score","Cashout","Fans","Points","Score","Wins","Fame","XP","Level","24h","Sponsor","Club","Progress","Goal"};
        for(int i=0;i<ids.length;i++){
            List<JSONObject> x=rows.get(i),y=rows.get(i+ids.length);if(x.isEmpty()&&y.isEmpty())continue;
            LinearLayout box=a.card(l);a.pad(box,10,13);
            TextView heading=a.title(Stats.title(ids[i]),21,a.c.signal);heading.setGravity(Gravity.CENTER);box.addView(heading);a.space(box,9);
            JSONObject[] pair={x.isEmpty()?new JSONObject():x.get(0),y.isEmpty()?new JSONObject():y.get(0)};
            for(int j=0;j<metrics.length;j++){
                String key=metrics[j];if(pair[0].isNull(key)&&pair[1].isNull(key))continue;
                a.rule(box);LinearLayout line=a.box(true);box.addView(line);a.pad(line,0,10);
                for(int side=0;side<2;side++){
                    if(side==1)line.addView(a.center(labels[j],12,520,a.c.muted),a.lp(a.d(86),H));
                    JSONObject row=pair[side],other=pair[1-side];
                    boolean numeric=j!=1&&j!=12&&j!=13;
                    String v=Stats.value(row,key);
                    if(!v.isEmpty()&&numeric)v=(j==0?"#":j==3?"$":j==11&&row.optLong(key)>0?"+":"")+Stats.number(row.optLong(key));
                    boolean better=numeric&&!row.isNull(key)&&!other.isNull(key)&&(j==0?row.optLong(key)<other.optLong(key):row.optLong(key)>other.optLong(key));
                    line.addView(a.center(v.isEmpty()?"—":v,15,680,better?a.c.signal:a.c.ink),a.weight());
                }
            }
            a.space(l,10);
        }
        a.description(l,"Only published metrics appear. A dash means no data.");
    }
}

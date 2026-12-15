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

/** Teams are private snapshots, independent of shared roster membership. */
final class Teams {
    final MainActivity a;
    final Hub h;
    Teams(Hub h){this.h=h;a=h.a;}
    static final class Team {
        String name="";
        int mode;
        final ArrayList<String> members=new ArrayList<>();
        Team(){}
        Team(JSONArray data){
            name=data.optString(0);mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(data.optString(1)));
            for(int i=2;i<data.length();i++)add(data.optString(i));
        }
        JSONArray array(){
            JSONArray arr=new JSONArray().put(name).put(Stats.MODES[mode]);for(String m:members)arr.put(m);return arr;
        }
        int capacity(){return Stats.SIZES[mode];}
        boolean add(String id){
            String tag=id.trim();if(tag.isEmpty()||members.size()>=capacity())return false;
            for(String s:members)if(s.equalsIgnoreCase(tag))return false;
            members.add(tag);return true;
        }
        boolean change(int index){if(Stats.SIZES[index]<members.size())return false;mode=index;return true;}
    }
    List<Team> read(){
        List<Team> teams=new ArrayList<>();
        try{JSONArray data=new JSONArray(a.prefs.getString("lineups","[]"));
            for(int i=0;i<data.length();i++)teams.add(new Team(data.getJSONArray(i)));
        }catch(JSONException ex){a.message("Couldn’t read saved teams");}
        return teams;
    }
    void save(List<Team> teams){
        JSONArray arr=new JSONArray();for(Team team:teams)arr.put(team.array());
        a.prefs.edit().putString("lineups",arr.toString()).apply();a.close();h.redraw();
    }
    void render(){
        List<Team> teams=read();
        if(teams.isEmpty()){
            a.body.addView(a.banner("Squad up","Build a team by mode",false),a.lp(W,a.d(116)));
            a.description(a.body,"Start with your duo. Leave open slots for other players or build a different lineup for each mode.");
            a.body.addView(a.button("Create team",PLUS,true,()->edit(-1)));return;
        }
        for(int i=0;i<teams.size();i++){
            Team team=teams.get(i);int k=i;
            LinearLayout l=a.card(a.body);LinearLayout head=a.row(l,TEAM,team.name,Stats.MODES[team.mode]+"   /   "+team.members.size()+" of "+team.capacity(),null,()->edit(k));
            head.addView(a.tool(EDIT,"Edit lineup",()->edit(k)));a.rule(l);
            for(String id:team.members){
                Player p=a.data.byTag(id);boolean me=id.equalsIgnoreCase(h.me());
                a.row(l,PERSON,id,me?"You":p==null?"":String.join(" · ",p.tags(3)),CHEVRON,()->{
                    if(p!=null)a.view(p);else h.lookup(id,false,Stats.CURRENT);
                });
            }
            int left=team.capacity()-team.members.size();if(left>0)a.row(l,PLUS,left+" open "+(left==1?"slot":"slots"),null,null,()->edit(k));
            a.space(a.body,13);
        }
        a.description(a.body,"Lineups are saved on this device.");
    }
    void edit(int index){
        List<Team> teams=read();Team team=index<0?new Team():teams.get(index);
        if(index<0){team.mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(a.prefs.getString("gameMode","")));team.add(h.me());}
        LinearLayout l=a.panel(index<0?"New team":"Edit team");
        EditText title=h.entry(l,"Team name",team.name,48);a.space(l,7);
        LinearLayout mode=a.box(false);l.addView(mode);
        LinearLayout members=a.box(false);l.addView(members);
        LinearLayout add=a.box(true);l.addView(add);
        EditText who=a.input("Teammate ID or name","",InputType.TYPE_CLASS_TEXT,90);who.setSingleLine();who.setBackground(a.shape(a.c.raised,11,0));add.addView(who,a.weight());a.gap(add,5);
        LinearLayout picks=a.box(false);l.addView(picks);
        Runnable draw=new Runnable(){
            public void run(){
                members.removeAllViews();picks.removeAllViews();
                a.description(members,"Lineup   /   "+team.members.size()+" of "+team.capacity());
                for(String id:team.members){
                    LinearLayout r=a.box(true);members.addView(r);r.addView(a.text(id+(id.equalsIgnoreCase(h.me())?"   ·   You":""),15,640,a.c.ink),a.weight());
                    r.addView(a.tool(CLOSE,"Remove "+id,()->{team.members.remove(id);run();}));
                }
                add.setVisibility(team.members.size()>=team.capacity()?View.GONE:View.VISIBLE);
                if(add.getVisibility()!=View.VISIBLE)return;
                TreeSet<String> tags=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(Player p:a.data.active())tags.add(p.tag());if(!h.me().isEmpty())tags.add(h.me());
                for(String tag:team.members)tags.remove(tag);String filter=a.value(who).toLowerCase(Locale.ROOT);
                MainActivity.Flow flow=a.new Flow();picks.addView(flow);
                for(String tag:tags)if(tag.toLowerCase(Locale.ROOT).contains(filter)&&flow.getChildCount()<12){
                    flow.addView(a.chip("+ "+tag,false,()->{team.add(tag);who.setText("");run();}));
                }
            }
        };
        String[] labels=Stats.MODES.clone();
        for(int i=0;i<labels.length;i++)labels[i]+="   /   "+Stats.SIZES[i]+(Stats.SIZES[i]==1?" slot":" slots");
        a.inlineChoice(mode,TROPHY,"Mode",labels,team.mode,i->{
            if(!team.change(i)){a.message("Remove a teammate first. This mode has fewer slots.");return false;}
            draw.run();return true;
        });
        who.addTextChangedListener(new android.text.TextWatcher(){
            public void afterTextChanged(android.text.Editable s){draw.run();}
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){}
        });
        add.addView(a.tool(PLUS,"Add teammate",()->{if(!team.add(a.value(who)))who.setError("Enter a different teammate");else {who.setText("");draw.run();}}));
        draw.run();a.space(l,14);
        l.addView(a.button("Save team",CHECK,true,()->{
            if(add.getVisibility()==View.VISIBLE&&!a.value(who).isEmpty()&&!team.add(a.value(who))){who.setError("Already on team");return;}
            if(team.members.isEmpty()){who.setError("Add at least one player");return;}
            team.name=a.value(title);if(team.name.isEmpty())team.name="Team "+(index<0?teams.size()+1:index+1);
            if(index<0)teams.add(team);save(teams);
        }));
        if(index>=0){a.space(l,8);l.addView(a.button("Delete team",TRASH,false,()->{a.close();a.confirm("Delete team?","Roster players will stay saved.","Delete",()->{teams.remove(index);save(teams);});}));}
        a.show();
    }
}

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

/** Private lineups remain local until the leader explicitly shares them. */
final class Teams {
    final MainActivity a;
    final Hub h;
    Teams(Hub h){this.h=h;a=h.a;}
    static final class Team {
        String name="",code="",token="",rev="";
        boolean owner=true;
        int mode;
        final ArrayList<String> members=new ArrayList<>();
        Team(){}
        Team(JSONArray data){
            name=data.optString(0);mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(data.optString(1)));
            for(int i=2;i<data.length();i++){
                JSONObject link=data.optJSONObject(i);
                if(link==null)add(data.optString(i));
                else {code=link.optString("code");token=link.optString("token");rev=link.optString("rev");owner=link.optBoolean("owner");}
            }
        }
        JSONArray array(){
            JSONArray arr=new JSONArray().put(name).put(Stats.MODES[mode]);for(String m:members)arr.put(m);
            if(!code.isEmpty())try{arr.put(new JSONObject().put("code",code).put("token",token).put("rev",rev).put("owner",owner));}catch(JSONException impossible){throw new AssertionError(impossible);}
            return arr;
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
    void store(List<Team> teams){
        JSONArray arr=new JSONArray();for(Team team:teams)arr.put(team.array());
        a.prefs.edit().putString("lineups",arr.toString()).apply();
    }
    boolean busy;
    String secret(){return UUID.randomUUID().toString().replace("-","").toUpperCase(Locale.ROOT);}
    boolean full(){if(read().size()<5)return false;a.message("Five teams saved. Leave one to make room.");return true;}
    boolean valid(Team team){
        for(String id:team.members)if(!Explorer.exact(id)){a.message("Use Name#0000 for every member");return false;}
        return true;
    }
    void request(Team t,String action,String id,int index){
        if(busy){a.message("Team update in progress");return;}
        if(action.equals("create")){
            if(!valid(t))return;
            if(t.code.isEmpty()){t.code=secret();t.token=secret();}
        }
        busy=true;a.message("Connecting to team…");
        Team snapshot=new Team(t.array());
        new Thread(()->{
            try{
                JSONObject lineup=new JSONObject().put("name",snapshot.name).put("members",new JSONArray(snapshot.members)).put("mode",snapshot.mode);
                JSONObject cmd=new JSONObject().put("action",action).put("code",snapshot.code).put("token",snapshot.token)
                    .put("rev",snapshot.rev).put("id",id).put("lineup",lineup);
                JSONObject result=Cloud.request(Cloud.HOST+"/api/sync",new JSONObject().put("team",cmd));
                String error=result.optString("error");
                if(!error.isEmpty()){a.main.post(()->{
                    busy=false;if(a.isDestroyed())return;
                    if(error.equals("Membership ended")||error.equals("Team closed")){
                        List<Team> list=read();list.removeIf(v->v.code.equals(snapshot.code));store(list);
                        if(h.screen==Hub.TEAMS&&a.page==9)h.redraw();
                    }
                    a.message(error);
                });return;}
                boolean remove=action.equals("leave")||action.equals("delete");
                if(!remove){
                    JSONObject info=result.getJSONObject("team");
                    snapshot.name=info.getString("name");snapshot.mode=info.getInt("mode");snapshot.rev=result.getString("rev");
                    snapshot.members.clear();JSONArray ids=info.optJSONArray("members");
                    if(ids!=null)for(int i=0;i<ids.length();i++)snapshot.add(ids.getString(i));
                }
                a.main.post(()->{
                    busy=false;List<Team> list=read();
                    int found=-1;for(int i=0;i<list.size();i++)if(list.get(i).code.equals(snapshot.code))found=i;
                    if(found<0&&action.equals("create"))found=index;
                    if(found>=0&&found<list.size()){if(remove)list.remove(found);else list.set(found,snapshot);}
                    else if(!remove&&list.size()<5)list.add(snapshot);
                    store(list);
                    if(!a.isDestroyed()&&a.page==9&&h.screen==Hub.TEAMS){
                        h.redraw();if(action.equals("create"))invite(snapshot);else a.message(remove?"Team removed":"Lineup updated");
                    }
                });
            }catch(Exception ex){a.main.post(()->{busy=false;if(!a.isDestroyed())a.message("Team unavailable. Check your connection and retry.");});}
        }).start();
    }
    void invite(Team t){
        LinearLayout panel=a.panel("Invite teammates");
        a.description(panel,"Anyone with this code can join an open slot and view this team. Only the leader can edit it.");
        TextView code=a.text(t.code,16,700,a.c.ink);code.setTextIsSelectable(true);panel.addView(code);a.space(panel,14);
        panel.addView(a.button("Copy code",COPY,true,()->a.copy(t.code)));a.show();
    }
    void join(){
        if(full()||busy)return;
        LinearLayout panel=a.panel("Join team");
        EditText code=h.entry(panel,"Invitation code","",64);a.space(panel,10);
        EditText id=h.entry(panel,"Your Embark ID  ·  Name#0000",h.me(),90);
        a.description(panel,"Your ID will be visible to the team. IDs are self-reported.");
        panel.addView(a.button("Join team",TEAM,true,()->{
            Team team=new Team();team.code=a.value(code).replace("-","").toUpperCase(Locale.ROOT);
            if(!team.code.matches("[0-9A-F]{32}")){code.setError("Paste the 32-character code");return;}
            for(Team saved:read())if(saved.code.equals(team.code)){code.setError("Already saved");return;}
            if(!Explorer.exact(a.value(id))){id.setError("Use Name#0000");return;}
            team.token=secret();team.owner=false;a.close();request(team,"join",a.value(id),-1);
        }));a.show();
    }
    void render(){
        List<Team> teams=read();
        a.body.addView(a.banner("Teams",teams.size()+" / 5 saved   ·   Locker room",false),a.lp(W,a.d(98)));
        a.space(a.body,12);
        if(teams.size()<5){
            LinearLayout bar=a.box(true);a.body.addView(bar);
            bar.addView(a.button("Create",PLUS,true,()->edit(-1)),a.weight());a.gap(bar,10);
            bar.addView(a.button("Join",LINK,false,this::join),a.weight());a.space(a.body,14);
        }
        if(teams.isEmpty())a.description(a.body,"Build a lineup for your mode or join a team with an invitation code.");
        for(int i=0;i<teams.size();i++){
            Team team=teams.get(i);int k=i;boolean local=team.code.isEmpty();
            LinearLayout l=a.card(a.body);
            LinearLayout head=a.row(l,TEAM,team.name,Stats.MODES[team.mode]+"   /   "+team.members.size()+" of "+team.capacity(),null,null);
            if(!local)head.addView(a.tool(REFRESH,"Refresh lineup",()->request(team,"read","",k)));
            if(team.owner)head.addView(a.tool(EDIT,"Edit lineup",()->edit(k)));
            LinearLayout strip=a.box(true);l.addView(strip);a.pad(strip,14,8);
            strip.addView(a.tag(local?"Local":team.owner?"Leader":"Member",local?1:3));a.gap(strip,14);
            for(int j=0;j<team.capacity();j++){View slot=new View(a);slot.setBackground(a.shape(j<team.members.size()?a.c.signal:a.c.border,3,0));strip.addView(slot,new LinearLayout.LayoutParams(0,a.d(6),1));a.gap(strip,3);}
            for(String id:team.members){
                Player p=a.data.byTag(id);
                a.row(l,PERSON,id,id.equalsIgnoreCase(h.me())?"You":p==null?"":String.join(" · ",p.tags(3)),CHEVRON,()->{
                    if(p!=null)a.view(p);else h.lookup(id,false,Stats.CURRENT);
                });
            }
            a.rule(l);
            a.row(l,LINK,local?"Create join code":"Invitation code",local?"Share this lineup with teammates":null,CHEVRON,()->{
                if(local)a.confirm("Share this team?","Upload the team name, mode and IDs to the private vault and create an invitation.","Create code",()->request(team,"create","",k));
                else invite(team);
            });
            if(!team.owner)a.row(l,BACK,"Leave team",null,null,()->a.confirm("Leave team?",team.name,"Leave",()->request(team,"leave","",k)));
            a.space(a.body,13);
        }
    }
    void edit(int index){
        if(busy||index<0&&full())return;
        List<Team> teams=read();Team team=index<0?new Team():teams.get(index);
        if(index<0){team.mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(a.prefs.getString("gameMode","")));team.add(h.me());}
        LinearLayout l=a.panel(index<0?"New team":"Edit team");
        EditText title=h.entry(l,"Team name",team.name,48);a.space(l,12);
        LinearLayout mode=a.box(false);l.addView(mode);a.space(l,8);
        LinearLayout members=a.box(false);l.addView(members);
        LinearLayout add=a.box(true);l.addView(add);
        EditText who=a.input("Name#0000","",InputType.TYPE_CLASS_TEXT,90);who.setSingleLine();who.setBackground(a.shape(a.c.raised,11,0));add.addView(who,a.weight());a.gap(add,5);
        LinearLayout picks=a.box(false);l.addView(picks);
        Runnable draw=new Runnable(){
            public void run(){
                members.removeAllViews();picks.removeAllViews();
                a.description(members,"Lineup   /   "+team.members.size()+" of "+team.capacity());
                for(String id:team.members){
                    LinearLayout r=a.box(true);members.addView(r);a.pad(r,9,4);r.addView(a.text(id+(id.equalsIgnoreCase(h.me())?"   ·   You":""),15,640,a.c.ink),a.weight());
                    r.addView(a.tool(CLOSE,"Remove "+id,()->{team.members.remove(id);run();}));
                }
                add.setVisibility(team.members.size()>=team.capacity()?View.GONE:View.VISIBLE);
                if(add.getVisibility()!=View.VISIBLE)return;
                TreeSet<String> tags=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(Player p:a.data.active())if(Explorer.exact(p.tag()))tags.add(p.tag());if(!h.me().isEmpty())tags.add(h.me());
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
        add.addView(a.tool(PLUS,"Add teammate",()->{if(!Explorer.exact(a.value(who)))who.setError("Use Name#0000");else if(!team.add(a.value(who)))who.setError("Enter a different teammate");else {who.setText("");draw.run();}}));
        draw.run();a.space(l,14);
        CheckBox online=new CheckBox(a);online.setText("Create a join code");online.setTextColor(a.c.ink);
        if(index<0){l.addView(online);a.description(l,"Shared teams store the name, mode and member IDs in the private vault.");}
        l.addView(a.button("Save team",CHECK,true,()->{
            if(add.getVisibility()==View.VISIBLE&&!a.value(who).isEmpty()){
                if(!Explorer.exact(a.value(who))){who.setError("Use Name#0000");return;}
                if(!team.add(a.value(who))){who.setError("Already on team");return;}
                who.setText("");
            }
            if(team.members.isEmpty()){who.setError("Add at least one player");return;}
            if(!valid(team))return;
            team.name=a.value(title);if(team.name.isEmpty())team.name="Team "+(index<0?teams.size()+1:index+1);
            a.close();
            if(online.isChecked()||!team.code.isEmpty()){request(team,index<0?"create":"update","",index);return;}
            if(index<0)teams.add(team);store(teams);h.redraw();
        }));
        if(index>=0){a.space(l,8);l.addView(a.button("Delete team",TRASH,false,()->{a.close();a.confirm("Delete team?","This closes the team for all members. Roster players stay saved.","Delete",()->{
            if(!team.code.isEmpty())request(team,"delete","",index);else {teams.remove(index);store(teams);h.redraw();}
        });}));}
        a.show();
    }
}

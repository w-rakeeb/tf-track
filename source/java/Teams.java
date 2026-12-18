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
        boolean owner=true,paused;
        String leader="",self="",invite="";
        final Set<String> joined=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        boolean has(String id){for(String member:members)if(id.equalsIgnoreCase(member))return true;return false;}
        String invitation(){return paused?"":code+invite;}
        int mode;
        final ArrayList<String> members=new ArrayList<>();
        Team(){}
        Team(JSONArray data){
            name=data.optString(0);mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(data.optString(1)));
            for(int i=2;i<data.length();i++){
                JSONObject link=data.optJSONObject(i);
                if(link==null)add(data.optString(i));
                else {code=link.optString("code");token=link.optString("token");rev=link.optString("rev");owner=link.optBoolean("owner");
                    leader=link.optString("leader");self=link.optString("self");invite=link.optString("invite");paused=link.optBoolean("paused");
                    JSONArray ids=link.optJSONArray("joined");if(ids!=null)for(int j=0;j<ids.length();j++)joined.add(ids.optString(j));}
            }
        }
        JSONArray array(){
            JSONArray arr=new JSONArray().put(name).put(Stats.MODES[mode]);for(String m:members)arr.put(m);
            try{arr.put(new JSONObject().put("code",code).put("token",token).put("rev",rev).put("owner",owner).put("leader",leader).put("self",self).put("invite",invite).put("paused",paused).put("joined",new JSONArray(joined)));}catch(JSONException impossible){throw new AssertionError(impossible);}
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
            if(t.leader.isEmpty()||!t.has(t.leader)){a.message("Set your leader ID in Edit lineup first");return;}
        }
        busy=true;a.message("Connecting to team…");
        Team snapshot=new Team(t.array());
        if(action.equals("create")){snapshot.code=secret();snapshot.token=secret();}
        new Thread(()->{
            try{
                JSONObject lineup=new JSONObject().put("name",snapshot.name).put("members",new JSONArray(snapshot.members)).put("mode",snapshot.mode);
                JSONObject cmd=new JSONObject().put("action",action).put("code",snapshot.code).put("token",snapshot.token)
                    .put("leader",snapshot.owner?snapshot.leader:"").put("invite",snapshot.invite).put("rev",snapshot.rev).put("id",id).put("lineup",lineup);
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
                    snapshot.leader=result.optString("leader");snapshot.self=result.optString("self");
                    snapshot.paused=result.optBoolean("paused");snapshot.invite=result.optString("invite");
                    snapshot.joined.clear();JSONArray joined=result.optJSONArray("joined");
                    if(joined!=null)for(int i=0;i<joined.length();i++)snapshot.joined.add(joined.optString(i));
                    snapshot.name=info.getString("name");snapshot.mode=info.getInt("mode");snapshot.rev=result.getString("rev");
                    snapshot.members.clear();JSONArray ids=info.optJSONArray("members");
                    if(ids!=null)for(int i=0;i<ids.length();i++)snapshot.add(ids.getString(i));
                    for(String member:snapshot.members)if(member.equalsIgnoreCase(snapshot.self))snapshot.self=member;
                }
                a.main.post(()->{
                    busy=false;List<Team> list=read();
                    int found=-1;for(int i=0;i<list.size();i++)if(list.get(i).code.equals(snapshot.code))found=i;
                    if(found<0&&action.equals("create"))found=index;
                    if(found>=0&&found<list.size()){if(remove)list.remove(found);else list.set(found,snapshot);}
                    else if(!remove&&list.size()<5)list.add(snapshot);
                    store(list);
                    if(!a.isDestroyed()&&a.page==9&&h.screen==Hub.TEAMS){
                        h.redraw();if(action.equals("create")||action.equals("rotate"))invite(snapshot,found<0?index:found);else a.message(remove?"Team removed":"Lineup updated");
                    }
                });
            }catch(Exception ex){a.main.post(()->{busy=false;if(!a.isDestroyed())a.message("Team unavailable. Check your connection and retry.");});}
        }).start();
    }
    boolean profile(Runnable next){
        if(Explorer.exact(h.me()))return true;
        LinearLayout l=a.panel("Set your Embark ID");
        a.description(l,"Your profile identifies you on the lineup. You’ll lead the teams you create.");
        EditText e=h.entry(l,"Name#0000","",90);a.space(l,12);
        l.addView(a.button("Save profile",PERSON,true,()->{
            if(!Explorer.exact(a.value(e))){e.setError("Use Name#0000");return;}
            a.prefs.edit().putString("localProfile",a.value(e)).apply();a.close();h.redraw();
            a.main.post(()->{if(!a.isDestroyed()&&a.page==9&&h.screen==Hub.TEAMS)next.run();});
        }));a.show();return false;
    }
    void invite(Team t,int index){
        if(!t.owner||busy)return;
        if(t.leader.isEmpty()){a.message("Save your leader ID first");edit(index);return;}
        if(t.code.isEmpty()){
            a.confirm("Open invitations?","Share the name, mode and IDs in the private vault. Anyone with your code can join an available slot.","Create code",()->request(t,"create","",index));return;
        }
        LinearLayout panel=a.panel("Invitations");
        panel.addView(a.title(t.name,24,a.c.ink));
        a.description(panel,Stats.MODES[t.mode]+"   /   "+t.members.size()+" of "+t.capacity()+"   ·   "+(t.paused?"Paused":"Open"));
        if(!t.paused){
            String code=t.invitation();
            TextView value=a.text(code,13,640,a.c.ink);value.setTypeface(android.graphics.Typeface.MONOSPACE);value.setTextIsSelectable(true);
            value.setBackground(a.shape(a.c.raised,10,0));a.pad(value,10,11);panel.addView(value);a.space(panel,10);
            LinearLayout actions=a.box(true);panel.addView(actions);
            actions.addView(a.button("Copy",COPY,false,()->a.copy(code)),a.weight());a.gap(actions,8);
            actions.addView(a.button("Share",SHARE,true,()->a.share(code)),a.weight());
        }
        a.description(panel,"A new code disables the previous one. Current members keep their access.");
        a.row(panel,REFRESH,t.paused?"Create new code":"Replace code",null,CHEVRON,()->{
            a.close();a.confirm("Create new code?","Older invitations will stop working.","Continue",()->request(t,"rotate","",index));
        });
        if(!t.paused)a.row(panel,STOP,"Revoke code",null,null,()->{
            a.close();a.confirm("Pause invitations?","No one new can join until you create a new code.","Revoke",()->request(t,"revoke","",index));
        });
        a.show();
    }
    void settings(Team t,int index){
        if(busy){a.message("Updating team…");return;}
        LinearLayout panel=a.panel(t.name);
        boolean local=t.code.isEmpty();
        if(!local)a.row(panel,REFRESH,"Refresh lineup",null,null,()->{a.close();request(t,"read","",index);});
        if(t.owner){
            a.row(panel,EDIT,"Edit lineup","Name, mode and members",CHEVRON,()->{a.close();edit(index);});
            a.row(panel,LINK,local?"Create invitation":"Manage invitations",null,CHEVRON,()->{a.close();invite(t,index);});
            a.row(panel,TRASH,"Delete team",null,null,()->{a.close();a.confirm("Delete team?","This closes the team for everyone. Roster players stay saved.","Delete",()->{
                if(!local)request(t,"delete","",index);else{List<Team> list=read();list.remove(index);store(list);h.redraw();}
            });});
        }else{
            a.row(panel,PERSON,"My team ID",t.self,EDIT,()->{
                a.close();LinearLayout form=a.panel("My team ID");
                EditText id=h.entry(form,"Name#0000",t.self,90);a.description(form,"Changes only this lineup.");
                form.addView(a.button("Save ID",CHECK,true,()->{
                    if(!Explorer.exact(a.value(id))){id.setError("Use Name#0000");return;}
                    a.close();request(t,"rename",a.value(id),index);
                }));a.show();
            });
            a.row(panel,BACK,"Leave team",null,null,()->{a.close();a.confirm("Leave team?",t.name,"Leave",()->request(t,"leave","",index));});
        }
        a.show();
    }
    void join(){
        if(full()||busy||!profile(this::join))return;
        LinearLayout panel=a.panel("Join team");
        EditText code=h.entry(panel,"Paste invitation code","",100);a.space(panel,10);
        EditText id=h.entry(panel,"Your Embark ID  ·  Name#0000",h.me(),90);
        a.description(panel,"Your ID will be visible to the team. IDs are self-reported.");
        panel.addView(a.button("Join team",TEAM,true,()->{
            Team team=new Team();team.code=a.value(code).replace("-","").toUpperCase(Locale.ROOT);
            if(!team.code.matches("[0-9A-F]{32}([0-9A-F]{32})?")){code.setError("Paste the full invitation");return;}
            team.invite=team.code.substring(32);team.code=team.code.substring(0,32);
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
            head.addView(a.tool(SETTINGS,"Team settings",()->settings(team,k)));
            LinearLayout strip=a.box(true);l.addView(strip);a.pad(strip,14,8);
            strip.addView(a.tag(local?"Local":team.paused?"Invites paused":"Shared",local?1:3));a.gap(strip,14);
            for(int j=0;j<team.capacity();j++){View slot=new View(a);slot.setBackground(a.shape(j<team.members.size()?a.c.signal:a.c.border,3,0));strip.addView(slot,new LinearLayout.LayoutParams(0,a.d(6),1));a.gap(strip,3);}
            for(String id:team.members){
                Player p=a.data.byTag(id);
                boolean lead=id.equalsIgnoreCase(team.leader);
                String role=lead?"Leader":team.joined.contains(id)?"Joined":"Lineup";
                boolean self=id.equalsIgnoreCase(team.self)||team.owner&&lead;
                String details=p==null?"":String.join(" · ",p.tags(3));
                LinearLayout member=a.row(l,lead?STAR:PERSON,id,role+(self?"   ·   You":"")+(details.isEmpty()?"":"   /   "+details),null,()->{
                    if(p!=null)a.view(p);else h.lookup(id,false,Stats.CURRENT);
                });
                if(team.owner&&!lead)member.addView(a.tool(CLOSE,"Remove "+id,()->{
                    if(busy)return;
                    a.confirm("Remove teammate?",id+" will lose access to this team.","Remove",()->{
                        Team changed=new Team(team.array());changed.members.remove(id);
                        if(local){teams.set(k,changed);store(teams);h.redraw();}else request(changed,"update","",k);
                    });
                }));
            }
            if(team.owner){
                a.rule(l);a.row(l,LINK,team.leader.isEmpty()?"Set leader ID":local?"Invite teammates":"Invitations",team.leader.isEmpty()?"Update this older lineup":(team.capacity()-team.members.size())+" open slots",CHEVRON,()->invite(team,k));
            }
            a.space(a.body,13);
        }
    }
    void edit(int index){
        if(busy||index<0&&full()||!profile(()->edit(index)))return;
        List<Team> teams=read();Team team=index<0?new Team():teams.get(index);
        if(index<0){team.mode=Math.max(0,Arrays.asList(Stats.MODES).indexOf(a.prefs.getString("gameMode","")));team.add(h.me());}
        if(team.leader.isEmpty()){
            team.leader=h.me();if(!team.has(team.leader))team.add(team.leader);
        }
        team.self=team.leader;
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
                    LinearLayout r=a.box(true);members.addView(r);a.pad(r,9,4);r.addView(a.text(id+(id.equalsIgnoreCase(team.leader)?"   ·   Leader":""),15,640,a.c.ink),a.weight());
                    if(!id.equalsIgnoreCase(team.leader))r.addView(a.tool(CLOSE,"Remove "+id,()->{team.members.remove(id);run();}));
                }
                add.setVisibility(team.members.size()>=team.capacity()?View.GONE:View.VISIBLE);
                if(add.getVisibility()!=View.VISIBLE)return;
                if(a.value(who).isEmpty())return;
                TreeSet<String> tags=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(Player p:a.data.active())if(Explorer.exact(p.tag()))tags.add(p.tag());if(!h.me().isEmpty())tags.add(h.me());
                for(String tag:team.members)tags.remove(tag);String filter=a.value(who).toLowerCase(Locale.ROOT);
                MainActivity.Flow flow=a.new Flow();picks.addView(flow);
                for(String tag:tags)if(tag.toLowerCase(Locale.ROOT).contains(filter)&&flow.getChildCount()<3){
                    flow.addView(a.chip("+ "+tag,false,()->{team.add(tag);who.setText("");run();}));
                }
            }
        };
        String[] labels=Stats.MODES.clone();
        for(int i=0;i<labels.length;i++)labels[i]+="   /   "+Stats.SIZES[i]+(Stats.SIZES[i]==1?" slot":" slots");
        LinearLayout options=a.box(false);
        TextView current=a.button(labels[team.mode]+"  ▾",TROPHY,false,()->{
            a.keyboardOff();options.setVisibility(options.getVisibility()==View.GONE?View.VISIBLE:View.GONE);
        });
        current.setTextSize(14);a.pad(current,10,7);current.setMinHeight(a.d(44));mode.addView(current);mode.addView(options);options.setVisibility(View.GONE);
        MainActivity.Flow grid=a.new Flow();options.addView(grid);
        for(int i=0;i<labels.length;i++){
            int n=i;
            grid.addView(a.chip(Stats.MODES[i]+" · "+Stats.SIZES[i],false,()->{
                if(!team.change(n)){a.message("Remove a teammate first");return;}
                current.setText(labels[n]+"  ▾");options.setVisibility(View.GONE);draw.run();
            }));
        }
        who.addTextChangedListener(new android.text.TextWatcher(){
            public void afterTextChanged(android.text.Editable s){draw.run();}
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){}
        });
        add.addView(a.tool(PLUS,"Add teammate",()->{if(!Explorer.exact(a.value(who)))who.setError("Use Name#0000");else if(!team.add(a.value(who)))who.setError("Enter a different teammate");else {who.setText("");draw.run();}}));
        draw.run();a.space(l,14);
        l.addView(a.button("Save team",CHECK,true,()->{
            if(add.getVisibility()==View.VISIBLE&&!a.value(who).isEmpty()){
                if(!Explorer.exact(a.value(who))){who.setError("Use Name#0000");return;}
                if(!team.add(a.value(who))){who.setError("Already on team");return;}
                who.setText("");
            }
            if(!team.has(team.leader)&&!team.add(team.leader)){a.message("Free a slot for "+team.leader);return;}
            if(team.members.isEmpty()){who.setError("Add at least one player");return;}
            if(!valid(team))return;
            team.name=a.value(title);if(team.name.isEmpty())team.name="Team "+(index<0?teams.size()+1:index+1);
            a.close();
            if(!team.code.isEmpty()){request(team,"update","",index);return;}
            if(index<0)teams.add(team);store(teams);h.redraw();
        }));
        a.show();
    }
}

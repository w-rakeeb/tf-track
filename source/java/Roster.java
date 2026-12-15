package com.wrakeeb.tftrack;

import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Stable profile IDs and per-field revisions keep unrelated offline edits independent. */
final class Roster {
    static final String[] GROUPS={"Gameplay","Behavior","VC callouts","Main build","Flex build","Experience","Rank"};
    static final String[][] PRESETS={
        {"Exceptional","Strong","Consistent","Improving","Inconsistent","Needs practice","New to ranked"},
        {"Friendly","Calm","Team-oriented","Positive","Energetic","Quiet","Impatient","Complains often","Overconfident","Toxic"},
        {"Clear","Timely","Useful pings","Occasional","Unclear","No mic","Silent"},{"Light","Medium","Heavy"},{"Light","Medium","Heavy"},
        {"Beginner","Intermediate","Experienced","Veteran"},{"Bronze","Silver","Gold","Platinum","Diamond","Ruby"}
    };
    static final String[] FIELDS={"tag","display","user","discord","notes","games","points","favorite","gameplay","behavior","voice","main","secondary","experience","rank"};
    static String key(int group){return FIELDS[8+group];}
    static final String SEP="\n";
    static final class Player {
        String id=UUID.randomUUID().toString();
        TreeMap<String,String> fields=new TreeMap<>();
        TreeMap<String,Long> edits=new TreeMap<>();
        String get(String key){return fields.getOrDefault(key,"");}
        String tag(){return get("tag");}
        void put(String k,String v){fields.put(k,v.trim());}
        boolean favorite(){return get("favorite").equals("yes");}
        void redact(){
            long ts=edits.getOrDefault("removed",System.currentTimeMillis());
            fields.clear();edits.clear();put("tag","Deleted");put("removed","yes");edits.put("removed",ts);
        }
        boolean gone(){return get("removed").equals("yes");}
        long time(){return edits.isEmpty()?0:Collections.max(edits.values());}
        void stamp(Player previous){
            long now=Math.max(System.currentTimeMillis(),previous==null?1:previous.time()+1);
            for(String k:fields.keySet())if(previous==null||!get(k).equals(previous.get(k)))edits.put(k,now);
        }
        Player copy(){Player p=new Player();p.id=id;p.fields.putAll(fields);p.edits.putAll(edits);return p;}
        List<String> tags(int group){String s=get(key(group));return s.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(s.split(SEP)));}
        int games(){int n=number(get("games"));for(String k:logs())n+=number(get(k).split(SEP,2)[0]);return n;}
        List<String> logs(){ArrayList<String> l=new ArrayList<>();for(String k:fields.descendingKeySet())if(k.startsWith("log:")&&!get(k).isEmpty())l.add(k);return l;}
        List<String> extras(){
            List<String> all=new ArrayList<>();
            for(String k:fields.keySet())if(k.startsWith("extra:")&&!get(k).isEmpty())all.add(k);
            return all;
        }
        boolean matches(String q){
            for(Map.Entry<String,String> entry:fields.entrySet()){
                String k=entry.getKey();
                if(!k.equals("photo")&&(entry.getValue().toLowerCase(Locale.ROOT).contains(q)
                    ||k.startsWith("extra:")&&k.substring(6).toLowerCase(Locale.ROOT).contains(q)))return true;
            }
            return false;
        }
        String report(){
            StringBuilder b=new StringBuilder("Embark ID: "+tag());
            for(int i=0;i<GROUPS.length;i++)line(b,GROUPS[i],String.join(", ",tags(i)));
            for(String extra:extras())line(b,extra.substring(6),get(extra).replace(SEP,", "));
            line(b,"Discord Name",get("display"));line(b,"Discord Username",get("user"));
            line(b,"Games",games()==0?"":""+games());line(b,"Rank Points",get("points"));line(b,"Notes",get("notes"));return b.toString();
        }
        void line(StringBuilder b,String label,String value){if(!value.isEmpty())b.append("\n- ").append(label).append(": ").append(value);}
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("fields",new JSONObject(fields)).put("edits",new JSONObject(edits));}
        static Player parse(JSONObject obj)throws JSONException{
            Player p=new Player();p.id=UUID.fromString(obj.getString("id")).toString();
            JSONObject f=obj.getJSONObject("fields"),e=obj.getJSONObject("edits");
            Iterator<String> it=f.keys();
            while(it.hasNext()){
                String k=it.next();Object value=f.get(k);
                boolean log=k.matches("log:[0-9]{13}:[a-f0-9-]{36}");
                boolean custom=k.matches("extra:[^\\p{Cntrl}]{1,42}");
                if(!custom&&!k.equals("photo")&&!log&&!Arrays.asList(FIELDS).contains(k)&&!k.equals("removed"))throw new JSONException("Unknown field");
                if(!(value instanceof String)||value.toString().length()>(k.equals("photo")?20000:5000))throw new JSONException("Bad value");
                String s=value.toString();
                if((k.equals("points")||k.equals("games"))&&!s.matches("[0-9]{0,7}"))throw new JSONException("Bad count");
                if(log&&!s.isEmpty()&&!s.matches("(?s)[1-9][0-9]{0,3}(\n.*)?"))throw new JSONException("Bad game entry");
                p.fields.put(k,s);
                if(e.has(k)){long stamp=e.getLong(k);if(stamp<0||stamp>32503680000000L)throw new JSONException("Invalid date");p.edits.put(k,stamp);}
            }
            if(p.tag().trim().isEmpty()||p.tag().length()>90||p.tag().contains("\n"))throw new JSONException("Missing ID");
            return p;
        }
    }
    static int number(String s){try{return Integer.parseInt(s);}catch(Exception ignored){return 0;}}
    final TreeMap<String,Player> all=new TreeMap<>();
    ArrayList<Player> active(){ArrayList<Player> l=new ArrayList<>();for(Player p:all.values())if(!p.gone())l.add(p);return l;}
    Player byTag(String tag){for(Player p:active())if(p.tag().equalsIgnoreCase(tag.trim()))return p;return null;}
    void save(Player p){p.stamp(all.get(p.id));if(p.gone())p.redact();all.put(p.id,p);}
    Roster merged(Roster remote){
        Roster out=new Roster();for(Player p:all.values())out.all.put(p.id,p.copy());
        for(Player b:remote.all.values()){
            Player a=out.all.get(b.id);
            if(a==null){out.all.put(b.id,b.copy());continue;}
            for(String k:b.fields.keySet()){
                long av=a.edits.getOrDefault(k,0L),bv=b.edits.getOrDefault(k,0L);
                if(bv>av||bv==av&&b.get(k).compareTo(a.get(k))>0){
                    a.fields.put(k,b.get(k));a.edits.put(k,bv);
                }
            }
        }
        for(Player p:out.all.values())if(p.gone())p.redact();
        return out;
    }
    Roster exportable(){
        Roster copy=new Roster();
        for(Player p:active())copy.all.put(p.id,p);
        return copy;
    }
    Roster restored(Roster backup){
        Roster combined=merged(backup.exportable());
        for(Player old:backup.active()){
            Player current=combined.all.get(old.id);
            if(current.gone()){
                Player revived=old.copy();
                revived.put("removed","no");
                revived.edits.put("removed",Math.max(current.time()+1,System.currentTimeMillis()));
                combined.all.put(old.id,revived);
            }
        }
        return combined;
    }
    String encode(){
        try{JSONArray list=new JSONArray();for(Player p:all.values())list.put(p.json());
            return new JSONObject().put("tftrack",1).put("players",list).toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static Roster decode(String s)throws JSONException{
        JSONObject j=new JSONObject(s);if(j.getInt("tftrack")!=1)throw new JSONException("Version");
        Roster r=new Roster();JSONArray a=j.getJSONArray("players");
        for(int i=0;i<a.length();i++){Player p=Player.parse(a.getJSONObject(i));if(r.all.put(p.id,p)!=null)throw new JSONException("Duplicate profile");}
        return r;
    }
    static String discordId(String s){
        Matcher m=Pattern.compile("^(?:https?://(?:www\\.)?discord(?:app)?\\.com/users/|<@!?)?([0-9]{15,21})(?:>|/?(?:\\?.*)?)?$",Pattern.CASE_INSENSITIVE).matcher(s.trim());
        return m.matches()?m.group(1):"";
    }
    static Roster paste(String s){
        Roster r=new Roster();Player p=null;
        for(String line:s.split("\\r?\\n")){
            String[] pair=line.trim().replaceFirst("^[-•*]\\s*","").split(":",2);
            if(pair.length!=2||pair[1].trim().isEmpty())continue;
            String k=pair[0].trim().toLowerCase(Locale.ROOT),v=pair[1].trim();
            if(k.equals("embark id")||k.equals("player tag")){
                p=new Player();p.put("tag",v);
                if(v.length()<=90&&r.byTag(v)==null)r.all.put(p.id,p);continue;
            }
            if(p==null)continue;
            if(k.equals("discord name"))p.put("display",v);
            if(k.equals("discord username"))p.put("user",v.replaceFirst("^@",""));
            if(k.equals("notes"))p.put("notes",v);
            if(k.equals("main contestants"))k="main build";
            if(k.equals("secondary contestants"))k="flex build";
            if(k.equals("games")||k.equals("rank points"))if(v.matches("[0-9]{1,7}"))p.put(k.equals("games")?"games":"points",v);
            for(int i=0;i<GROUPS.length;i++)if(k.equalsIgnoreCase(GROUPS[i]))p.put(key(i),v.replaceAll(",\\s*","\n"));
        }
        for(Player x:r.all.values())x.stamp(null);
        return r;
    }
}

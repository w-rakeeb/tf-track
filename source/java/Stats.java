package com.wrakeeb.tftrack;

import android.net.Uri;
import java.util.*;
import java.text.NumberFormat;
import org.json.*;

/** Published board names and platforms from the provider's v1 OpenAPI catalog. */
final class Stats {
    static final String[] MODES={"Ranked Cashout","Cashout","Quick Cash","World Tour","Power Shift","Team Deathmatch","Point Break","Solo Showdown","Terminal Attack","Bank It","Other"};
    static final int[] SIZES={3,3,3,3,5,5,8,1,5,3,8};
    static final String[] platforms={"crossplay","steam","psn","xbox"};
    static final String[][] boards={
        {"cb1","cb2","ob","orf","the-finals","ce44","ce48"},
        {""},
        {""},
        {"","original","worldtour"},
        {"","worldtour","sponsor"},
        {"","sponsor","worldtour","terminalattack","powershift","quickcash","bankit"},
        {"","sponsor","worldtour","terminalattack","powershift","quickcash","teamdeathmatch","heavyhitters"},
        {"","sponsor","worldtour","terminalattack","powershift","quickcash","teamdeathmatch","blastoff","cashball"},
        {"","sponsor","worldtour","head2head","powershift","quickcash","teamdeathmatch","blastoff","ghoulrush","heavenorelse"},
        {"","sponsor","worldtour","head2head","powershift","quickcash","teamdeathmatch","pointbreak","bankit"},
        {"","sponsor","worldtour","powershift","quickcash","teamdeathmatch","pointbreak","starlighthollow","the24hourgauntlet","creatorgauntlet"},
        {"","sponsor","worldtour","powershift","quickcash","teamdeathmatch","pointbreak","orbitalhitters"},
        {"","sponsor","worldtour","powershift","quickcash","teamdeathmatch","pointbreak","soloshowdown"}
    };
    static final int CURRENT=boards.length-1;
    static final String[] seasons=new String[boards.length];
    static {for(int i=0;i<CURRENT;i++)seasons[i]="Season "+(CURRENT-i);seasons[CURRENT]="Special events";}
    static String title(String mode){
        switch(mode){
            case "cb1":return "Closed Beta 1";
            case "cb2":return "Closed Beta 2";
            case "ob":return "Open Beta";
            case "":return "Ranked";
            case "original":return "Original";
            case "worldtour":return "World Tour";
            case "sponsor":return "Sponsor";
            case "terminalattack":return "Terminal Attack";
            case "powershift":return "Power Shift";
            case "quickcash":return "Quick Cash";
            case "bankit":return "Bank It";
            case "teamdeathmatch":return "Team Deathmatch";
            case "heavyhitters":return "Heavy Hitters";
            case "blastoff":return "Blast Off";
            case "cashball":return "Cash Ball";
            case "head2head":return "Head2Head";
            case "ghoulrush":return "Ghoul Rush";
            case "heavenorelse":return "Heaven Or Else";
            case "pointbreak":return "Point Break";
            case "starlighthollow":return "Starlight Hollow";
            case "the24hourgauntlet":return "The 24 Hour Gauntlet";
            case "creatorgauntlet":return "Creator Gauntlet";
            case "orbitalhitters":return "Orbital Hitters";
            case "soloshowdown":return "Solo Showdown";
            case "orf":return "ÖRF";
            case "the-finals":return "THE FINALS";
            case "ce44":return "Community Event 4.4";
            case "ce48":return "Community Event 4.8";
            default:return mode;
        }
    }
    static boolean multiPlatform(int s,String mode){return s==1||s==2||mode.equals("ob");}
    static String path(int s,String mode,String platform){
        String id=s==0?mode:"s"+s+mode;
        String root="https://api.the-finals-leaderboard.com/v1/";
        if(id.startsWith("ce"))return root+"community-event/"+id;
        return root+"leaderboard/"+id+(id.startsWith("cb")?"":"/"+(multiPlatform(s,mode)?platform:"crossplay"));
    }
    static JSONObject fetch(int s,String mode,String platform,String query,boolean club,boolean exact,int size,int offset)throws Exception{
        if(mode.startsWith("ce"))return event(path(s,mode,platform),query,club,size,offset);
        String url=path(s,mode,platform)+"?limit="+size+"&offset="+offset;
        if(!query.isEmpty())url+=(club?"&exactClubTag="+exact+"&clubTag=":"&name=")+Uri.encode(query);
        return Cloud.request(url,null,size>250?12000000:1600000);
    }
    // The event endpoint redirects paginated requests to a single immutable archive.
    private static String cachedEvent="";
    private static JSONObject archive;
    static synchronized JSONObject event(String url,String query,boolean club,int limit,int offset)throws Exception{
        if(!cachedEvent.equals(url)){archive=Cloud.request(url,null).getJSONObject("data");cachedEvent=url;}
        JSONArray entries=archive.getJSONArray("entries"),rows=new JSONArray();int count=0;
        String term=query.toLowerCase(Locale.ROOT);
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);
            if(!term.isEmpty()&&(club||!(value(item,"name")+" "+value(item,"steamName")+" "+value(item,"xboxName")+" "+value(item,"psnName")).toLowerCase(Locale.ROOT).contains(term)))continue;
            if(count++>=offset&&rows.length()<limit)rows.put(item);
        }
        return new JSONObject().put("data",rows).put("count",count).put("progress",archive.optJSONObject("progress"));
    }
    static String value(JSONObject item,String key){return item.isNull(key)?"":item.optString(key,"").trim();}
    static String number(long v){return NumberFormat.getIntegerInstance(Locale.US).format(v);}
    static final String[] keys={"rankScore","fans","cashouts","points","fame","tournamentWins","score","xp","level","currentProgress","goal","leagueNumber"};
    static final String[] units={"RS","fans","cashout","pts","fame","wins","score","XP","level","progress","goal","league no."};
    static String metric(JSONObject item,boolean full){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<keys.length;i++)if(!item.isNull(keys[i])&&!(keys[i].equals("leagueNumber")&&!value(item,"league").isEmpty())){
            String num=number(item.optLong(keys[i]));
            if(out.length()>0)out.append("  ·  ");
            out.append(i==2?"$"+num:num+" "+units[i]);
            if(!full)break;
        }
        return out.toString();
    }
    static String label(JSONObject item){
        StringBuilder out=new StringBuilder();
        for(String key:new String[]{"league","sponsor","clubTag"}){
            String v=value(item,key);if(!v.isEmpty()){if(out.length()>0)out.append("  ·  ");out.append(v);}
        }
        return out.toString();
    }
    static String movement(JSONObject item){
        int n=item.optInt("change");return n==0?"":(n>0?"  ↑ ":"  ↓ ")+number(Math.abs((long)n));
    }
}

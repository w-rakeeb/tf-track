package com.wrakeeb.tftrack;

import java.util.*;
import org.json.JSONObject;

/** A search covers only published numbered boards. No joins on non-unique platform names. */
final class Seasons {
    static final int FIRST_CLUB=5;
    static String[] modes(boolean club){
        Set<String> ids=new LinkedHashSet<>();
        for(int y=Stats.CURRENT;y>=(club?FIRST_CLUB:1);y--)Collections.addAll(ids,Stats.boards[y]);
        return ids.toArray(new String[0]);
    }
    static class Board {
        final int year;
        final String mode;
        Board(int y,String m){year=y;mode=m;}
    }
    static List<Board> plan(boolean club,String mode){
        List<Board> boards=new ArrayList<>();
        for(int y=Stats.CURRENT;y>=(club?FIRST_CLUB:1);y--)
            for(String id:Stats.boards[y])if(mode.equals("*")||mode.equals(id))boards.add(new Board(y,id));
        return boards;
    }
    static class Result {
        final Board board;
        final Ladder.Club club;
        final JSONObject player;
        final int position;
        Result(Board b,Ladder.Club c,JSONObject p){
            board=b;club=c;player=p;position=c==null?p.optInt("rank"):c.rank;
        }
        String score(){return club==null?Stats.metric(player,false):club.total();}
        String summary(){
            if(club!=null)return score()+"  ·  "+club.members+(club.members==1?" player":" players");
            String league=Stats.value(player,"league");
            return league.isEmpty()?score():league+(score().isEmpty()?"":"  ·  "+score());
        }
    }
    static class History {
        final String id;
        final SortedMap<Integer,Map<String,Result>> years=new TreeMap<>(Collections.reverseOrder());
        Result best,ranked,peak;
        int count;
        History(String id){this.id=id;}
        void add(Result r){
            if(years.computeIfAbsent(r.board.year,k->new TreeMap<>()).putIfAbsent(r.board.mode,r)!=null)return;
            count++;
            if(better(r,best))best=r;
            if(r.board.mode.isEmpty()){
                if(better(r,ranked))ranked=r;
                if(r.player!=null&&r.player.has("rankScore")&&(peak==null||r.player.optLong("rankScore")>peak.player.optLong("rankScore")))peak=r;
            }
        }
        static boolean better(Result r,Result previous){
            if(previous==null||previous.position!=r.position)return previous==null||r.position<previous.position;
            if(previous.board.year!=r.board.year)return r.board.year>previous.board.year;
            return r.board.mode.compareTo(previous.board.mode)<0;
        }
        Map<String,List<Integer>> sightings(String key){
            Map<String,List<Integer>> names=new LinkedHashMap<>();
            years.forEach((year,results)->{
                Set<String> once=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for(Result r:results.values()){
                    if(r.player!=null)once.add(Stats.value(r.player,key));
                    else for(JSONObject member:r.club.rows)once.add(Stats.value(member,key));
                }
                for(String name:once)if(!name.isEmpty())names.computeIfAbsent(name,k->new ArrayList<>()).add(year);
            });
            return names;
        }
    }
    final Map<String,History> matches=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    void accept(Board b,Ladder.Page page){
        for(JSONObject row:page.players){
            String name=Stats.value(row,"name");
            if(!name.isEmpty()&&row.optInt("rank")>0)matches.computeIfAbsent(name,History::new).add(new Result(b,null,row));
        }
        for(Ladder.Club group:page.clubs)matches.computeIfAbsent(group.tag,History::new).add(new Result(b,group,null));
    }
}

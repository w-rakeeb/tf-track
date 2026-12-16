package com.wrakeeb.tftrack;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** One complete crossplay board at a time. No personal searches go into the archive. */
final class Ladder {
    static final String[] metrics={"rankScore","fans","cashouts","points","score","tournamentWins","fame","xp"};
    static final String[] platformKeys={"name","steamName","psnName","xboxName"};
    static final String[] platforms={"All platforms","Embark","Steam","PlayStation","Xbox"};
    static String metric(JSONObject row){for(String k:metrics)if(!row.isNull(k))return k;return "";}
    static boolean matches(JSONObject row,String term,int platform,boolean exact){
        for(int i=0;i<platformKeys.length;i++){
            if(platform!=0&&platform!=i+1)continue;
            String candidate=Stats.value(row,platformKeys[i]);
            if(exact?candidate.equalsIgnoreCase(term):candidate.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))return true;
        }
        return false;
    }
    static class Club {
        final String tag;
        String name="",metric="";
        int rank,members;
        long score;
        final List<JSONObject> rows=new ArrayList<>();
        Club(String tag){this.tag=tag;}
        void add(JSONObject item,boolean retain){
            members++;if(name.isEmpty())name=Stats.value(item,"officialClubName");
            if(metric.isEmpty())metric=metric(item);
            score+=item.optLong(metric);
            if(retain)rows.add(item);
        }
        String total(){
            int i=Arrays.asList(Stats.keys).indexOf(metric);
            if(i<0)return "—";
            return metric.equals("cashouts")?"$"+Stats.number(score):Stats.number(score)+" "+Stats.units[i];
        }
    }
    static List<Club> ranked(Collection<Club> groups){
        List<Club> result=new ArrayList<>(groups);
        result.sort((x,y)->x.score==y.score?x.tag.compareToIgnoreCase(y.tag):Long.compare(y.score,x.score));
        int rank=0;long previous=0;
        for(int i=0;i<result.size();i++){
            Club c=result.get(i);if(i==0||c.score!=previous)rank=i+1;
            c.rank=rank;previous=c.score;
        }
        return result;
    }
    static class Page {
        final List<Club> clubs=new ArrayList<>();
        final List<JSONObject> players=new ArrayList<>();
        boolean capped;
    }
    private static final long ARCHIVE=30L*24*60*60*1000;
    private static final long TTL=4*60*60*1000L;
    private static boolean fresh(File file,long ttl){
        long age=System.currentTimeMillis()-file.lastModified();
        return file.exists()&&age>=0&&age<ttl;
    }
    private static long lastTrim;
    private static synchronized void trim(File dir){
        long now=System.currentTimeMillis();
        if(now-lastTrim<300000)return;
        lastTrim=now;
        File[] files=dir.listFiles((p,n)->n.endsWith(".json"));
        if(files==null)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for(int i=0;i<files.length;i++)if(i<files.length-1500||!fresh(files[i],ARCHIVE))files[i].delete();
    }
    static Page players(File cache,int year,String mode,String q,int platform,boolean exact,boolean refresh)throws Exception{
        if(year==0||q.isEmpty())return filter(Stats.fetch(year,mode,"crossplay",q,false,false,q.isEmpty()?12:250,0),q,platform,exact);
        File dir=new File(cache,"standings");
        dir.mkdirs();trim(dir);
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(q.getBytes("UTF-8"));
        String hash=new java.math.BigInteger(1,digest).toString(16);
        File saved=new File(dir,year+"-"+mode+"-"+hash+".json");
        if(!refresh&&fresh(saved,year==Stats.CURRENT?120000L:ARCHIVE)){
            try{return filter(new JSONObject(new String(java.nio.file.Files.readAllBytes(saved.toPath()),"UTF-8")),q,platform,exact);}
            catch(Exception ignored){saved.delete();}
        }
        JSONObject raw=Stats.fetch(year,mode,"crossplay",q,false,false,250,0);
        Page page=filter(raw,q,platform,exact);
        if(raw.getJSONArray("data").length()<=20){
            try{
                File temp=File.createTempFile("result-", ".part",dir);
                try{java.nio.file.Files.write(temp.toPath(),raw.toString().getBytes("UTF-8"));temp.renameTo(saved);}
                finally{temp.delete();}
            }catch(IOException ignored){} // A full cache should not hide a successful result.
        }
        return page;
    }
    static Page filter(JSONObject raw,String q,int platform,boolean exact)throws Exception{
        Page page=new Page();
        JSONArray rows=raw.getJSONArray("data");
        page.capped=!q.isEmpty()&&raw.optInt("count")>rows.length();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(!Stats.value(row,"name").isEmpty()&&(q.isEmpty()||matches(row,q,platform,exact)))page.players.add(row);
        }
        return page;
    }
    private static final Object[] locks={new Object(),new Object(),new Object(),new Object(),new Object(),new Object(),new Object()};
    static Page clubs(File cache,int year,String mode,String query,boolean exact,boolean refresh)throws Exception{
        // One compressed snapshot per board. Old seasons change infrequently.
        String base="board-"+year+"-"+mode+".gz";
        File file=new File(cache,base);
        synchronized(locks[Math.floorMod(base.hashCode(),locks.length)]){
            if(!refresh&&fresh(file,year==Stats.CURRENT?TTL:ARCHIVE)){
                try{return parse(file,query,exact);}catch(IOException ignored){file.delete();}
            }
            File part=File.createTempFile("ladder-", ".part",cache);
            HttpURLConnection conn=(HttpURLConnection)new URL(Stats.path(year,mode,"crossplay")).openConnection();
            conn.setConnectTimeout(8500);conn.setReadTimeout(17000);conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent","TF-TRACK-Android");
            try{
                if(conn.getResponseCode()!=200)throw new IOException("Board unavailable");
                try(InputStream in=conn.getInputStream();OutputStream out=new GZIPOutputStream(new BufferedOutputStream(new FileOutputStream(part)),32768)){
                    byte[] buffer=new byte[32768];int n,bytes=0;
                    while((n=in.read(buffer))!=-1){
                        if((bytes+=n)>12000000)throw new IOException("Unexpected size");
                        out.write(buffer,0,n);
                    }
                }
                Page page=parse(part,query,exact);
                part.renameTo(file);
                return page;
            }finally{conn.disconnect();part.delete();}
        }
    }
    static Page parse(File file,String term,boolean exact)throws Exception{
        Map<String,Club> groups=new HashMap<>();int count=-1,seen=0;
        try(JsonReader reader=new JsonReader(new InputStreamReader(new GZIPInputStream(new FileInputStream(file),32768),"UTF-8"))){
            reader.beginObject();
            while(reader.hasNext()){
                String name=reader.nextName();
                if(name.equals("count")){count=reader.nextInt();continue;}
                if(!name.equals("data")){reader.skipValue();continue;}
                reader.beginArray();
                while(reader.hasNext()){
                    seen++;JSONObject row=new JSONObject();reader.beginObject();
                    while(reader.hasNext()){
                        String field=reader.nextName();
                        JsonToken t=reader.peek();
                        if(t==JsonToken.NUMBER||t==JsonToken.STRING)row.put(field,reader.nextString());else reader.skipValue();
                    }
                    reader.endObject();
                    String tag=Stats.value(row,"clubTag");if(tag.isEmpty())continue;
                    groups.computeIfAbsent(tag,Club::new).add(row,tag.equalsIgnoreCase(term));
                }
                reader.endArray();
            }
            reader.endObject();
        }
        if(seen!=count)throw new IOException("Incomplete leaderboard");
        Page page=new Page();String needle=term.toLowerCase(Locale.ROOT);
        for(Club group:ranked(groups.values())){
            if(!term.isEmpty()&&!(exact?term.equalsIgnoreCase(group.tag):group.tag.toLowerCase(Locale.ROOT).contains(needle)))continue;
            if(page.clubs.size()<(term.isEmpty()?12:250)||group.tag.equalsIgnoreCase(term))page.clubs.add(group);
            else page.capped=true;
        }
        return page;
    }
}

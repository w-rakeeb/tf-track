package com.wrakeeb.tftrack;
import java.io.*;
import java.net.*;
import java.util.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Cloud {
    static final String HOST="https://tf-track.vercel.app";
    static final String REPO="https://github.com/w-rakeeb/tf-track";
    static String latestVersion()throws Exception{
        try{
            JSONObject r=request("https://api.github.com/repos/w-rakeeb/tf-track/releases/latest",null);
            String tag=r.getString("tag_name").replaceFirst("^v","");
            if(tag.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))return tag;
        }catch(Exception unavailable){
            // Shared networks can exhaust GitHub's anonymous API allowance.
        }
        return request(HOST+"/version.json",null).getString("version");
    }
    static boolean newer(String latest,String installed){
        if(!latest.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))throw new IllegalArgumentException("Invalid release");
        String[] x=latest.split("\\."),y=installed.split("\\.");
        for(int i=0;i<3;i++){int a=Integer.parseInt(x[i]),b=Integer.parseInt(y[i]);if(a!=b)return a>b;}
        return false;
    }
    static String read(InputStream input,int limit)throws IOException{
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new IOException("File too large");out.write(buf,0,n);}
            return new String(out.toByteArray(),UTF_8);
        }
    }
    static JSONObject request(String url,JSONObject body)throws Exception{
        return request(url,body,1600000);
    }
    static JSONObject request(String url,JSONObject body,int limit)throws Exception{
        HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
        con.setRequestProperty("User-Agent","TF-TRACK-Android");con.setConnectTimeout(9000);con.setReadTimeout(26000);con.setUseCaches(false);
        con.setInstanceFollowRedirects(false);
        try{
            if(body!=null){
                con.setDoOutput(true);con.setRequestMethod("POST");con.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=con.getOutputStream()){out.write(body.toString().getBytes(UTF_8));}
            }
            int status=con.getResponseCode();
            if(status!=200)throw new IOException("HTTP "+status);
            return new JSONObject(read(con.getInputStream(),limit));
        }finally{con.disconnect();}
    }
    static byte[] digest(String purpose,String code)throws Exception{
        return MessageDigest.getInstance("SHA-256").digest((purpose+":"+code).getBytes(UTF_8));
    }
    static String address(String code)throws Exception{
        StringBuilder s=new StringBuilder();
        for(byte b:digest("room",code))s.append(String.format(Locale.ROOT,"%02x",b&255));
        return s.toString();
    }
    static String seal(String code,String data)throws Exception{
        byte[] iv=new byte[12];new SecureRandom().nextBytes(iv);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(digest("data",code),"AES"),new GCMParameterSpec(128,iv));
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(iv);out.write(c.doFinal(data.getBytes(UTF_8)));
        if(out.size()>1048576)throw new IOException("Room full");
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
    static String unseal(String code,String data)throws Exception{
        byte[] b=Base64.getDecoder().decode(data);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(digest("data",code),"AES"),new GCMParameterSpec(128,b,0,12));
        return new String(c.doFinal(b,12,b.length-12),UTF_8);
    }
    // The revision is safe to reuse only for the identical local snapshot and room.
    private static String lastRoom="",lastRevision="",lastBody="";
    static synchronized Roster sync(String code,Roster local)throws Exception{
        JSONObject q=new JSONObject().put("key",address(code));
        String body=local.encode();
        boolean unchanged=lastRoom.equals(q.getString("key"))&&lastBody.equals(body)&&!lastRevision.isEmpty();
        if(unchanged)q.put("base",lastRevision);
        JSONObject result=request(HOST+"/api/sync",q);
        String revision=result.getString("rev");
        if(unchanged&&lastRevision.equals(revision))return local;
        String data=result.optString("data","");
        Roster upstream=data.isEmpty()?new Roster():Roster.decode(unseal(code,data));
        Roster combined=local.merged(upstream);
        if(!combined.encode().equals(upstream.encode())){
            q.put("base",result.getString("rev")).put("data",seal(code,combined.encode()));
            revision=request(HOST+"/api/sync",q).getString("rev");
        }
        lastRoom=q.getString("key");lastRevision=revision;lastBody=combined.encode();
        return combined;
    }
}

package com.wrakeeb.tftrack;
import java.nio.file.*;
import java.util.UUID;

// Synthetic data only. Run with tools/web-test.cjs, never with live credentials.
public class WebInterop {
    public static void main(String[] args) throws Exception {
        Path folder = Path.of(args[0]);
        String code = Files.readString(folder.resolve("test.code"));
        Roster r = new Roster();
        if(args[1].equals("start")){
            Roster.Player p = new Roster.Player();
            p.put("tag","Example#0281");
            p.put("photo","/9j/2Q==");
            p.put("extra:Equipment","AKM\nFAMAS");
            p.put("notes","Initial");
            p.put("log:1777777777777:"+UUID.randomUUID(),"3\n[Cashout] Close game");
            r.save(p);
            Files.writeString(folder.resolve("java.json"),r.encode());
            Files.writeString(folder.resolve("java.sealed"),Cloud.seal(code,r.encode()));
            Files.writeString(folder.resolve("java.address"),Cloud.address(code));
        }else{
            String opened = Cloud.unseal(code, Files.readString(folder.resolve("web.sealed")));
            if (!opened.equals(Files.readString(folder.resolve("web.json")))) throw new AssertionError();
            Roster.Player p = Roster.decode(opened).active().get(0);
            if (!p.get("notes").equals("Updated") || p.games()!=3 || !p.get("display").equals("Alex")
                    || !p.get("extra:Equipment").equals("AKM\nFAMAS") || p.get("photo").isEmpty())
                throw new AssertionError();
            System.out.println("Android accepted the web backup and encrypted snapshot.");
        }
    }
}

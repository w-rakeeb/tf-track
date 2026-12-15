package com.wrakeeb.tftrack;
import static com.wrakeeb.tftrack.Roster.*;
public class RosterTest {
    public static void main(String[] args)throws Exception{
        Roster a=Roster.paste("Embark ID: Test#0000\n- Gameplay: Good, Custom\n- Discord Username: @example\n-----\nEmbark ID: Two\n- Behavior: Calm\nEmbark ID: Two");
        assert a.active().size()==2;
        Player one=a.byTag("test#0000");assert one.get("user").equals("example")&&one.tags(0).size()==2;
        Roster b=Roster.decode(a.encode());
        Player p=one.copy();p.put("rank","Ruby");a.save(p);
        p=b.byTag(one.tag()).copy();p.put("games","3");p.put("log:1711111111111:11111111-1111-1111-1111-111111111111","2\nGame");b.save(p);
        Roster c=a.merged(b);
        assert c.encode().equals(b.merged(a).encode())&&c.merged(b).encode().equals(c.encode());
        assert c.byTag(one.tag()).games()==5&&c.byTag(one.tag()).tags(6).contains("Ruby");
        p=c.byTag(one.tag()).copy();p.put("removed","yes");c.save(p);
        assert b.merged(c).active().size()==1;
        assert !c.exportable().encode().contains(one.tag());
        assert !c.encode().contains("Custom");
        assert c.restored(b).byTag(one.tag()).games()==5;
        assert c.restored(b).merged(c).active().size()==2;
        assert discordId("https://discord.com/users/111111111111111111").length()==18;
        assert discordId("username").isEmpty();assert discordId("https://example.com/users/111111111111111111").isEmpty();
        boolean rejected=false;try{Roster.decode("{}");}catch(Exception e){rejected=true;}assert rejected;
        assert Cloud.newer("1.10.0","1.9.9")&&!Cloud.newer("1.1.0","1.1.0");
        Player custom=one.copy();custom.put("extra:Playstyle","Support\\nScout".replace("\\n","\n"));custom.put("photo","aGVsbG8=");
        a.save(custom);
        Player roundtrip=Roster.decode(a.encode()).byTag(custom.tag());
        assert roundtrip.extras().size()==1&&roundtrip.report().contains("Support, Scout");
        assert b.merged(a).byTag(custom.tag()).get("photo").equals("aGVsbG8=");
        assert Roster.paste("Embark ID: Legacy\nMain contestants: Light").byTag("Legacy").tags(3).contains("Light");
        String code="0123456789abcdef0123456789abcdef";String sealed=Cloud.seal(code,c.encode());
        assert Cloud.unseal(code,sealed).equals(c.encode());
        rejected=false;try{Cloud.unseal(code+"1",sealed);}catch(Exception e){rejected=true;}assert rejected;
        System.out.println("PASS  Import, deduplication, profile edits, history, merge, deletion, validation and authenticated encryption");
    }
}

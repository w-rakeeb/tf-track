package com.wrakeeb.tftrack;

import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static com.wrakeeb.tftrack.Roster.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;

final class Filters {
    final MainActivity a;
    final Map<String,Set<String>> facets=new LinkedHashMap<>();
    static final String MODE="sessions";
    Filters(MainActivity a){this.a=a;}
    void store(Bundle b){
        Bundle values=new Bundle();
        facets.forEach((key,set)->values.putStringArrayList(key,new ArrayList<>(set)));
        b.putBundle("facets",values);
    }
    void restore(Bundle b){
        Bundle values=b.getBundle("facets");if(values==null)return;
        for(String k:values.keySet())facets.put(k,new LinkedHashSet<>(values.getStringArrayList(k)));
    }
    void clear(){facets.clear();}
    boolean active(){return count()>0;}
    int count(){int n=0;for(Set<String> tags:facets.values())n+=tags.size();return n;}
    static long last(Player p){List<String> logs=p.logs();return logs.isEmpty()?0:Long.parseLong(logs.get(0).split(":")[1]);}
    static int rank(Player p){int max=-1;for(String v:p.tags(6))max=Math.max(max,Arrays.asList(PRESETS[6]).indexOf(v));return max;}
    static int order(Player x,Player y,int sort){
        switch(sort){
            case 1:return x.tag().compareToIgnoreCase(y.tag());
            case 2:return Integer.compare(y.games(),x.games());
            case 3:return Integer.compare(number(y.get("points")),number(x.get("points")));
            case 4:return Integer.compare(rank(y),rank(x));
            case 5:return Integer.compare(x.games(),y.games());
            case 6:return Long.compare(last(y),last(x));
            default:return Long.compare(y.time(),x.time());
        }
    }
    static String mode(String line){
        String[] parts=line.split(SEP,2);if(parts.length==2)for(String mode:Stats.MODES)if(parts[1].startsWith("["+mode+"]"))return mode;
        return "Unspecified";
    }
    boolean session(String value){Set<String> m=facets.get(MODE);return m==null||m.isEmpty()||m.contains(mode(value));}
    static List<String> tags(Player p,String key){
        if(key.equals(MODE)){List<String> res=new ArrayList<>();for(String log:p.logs())res.add(mode(p.get(log)));return res;}
        return p.get(key).isEmpty()?Collections.emptyList():Arrays.asList(p.get(key).split(SEP));
    }
    boolean include(Player p){return includes(p,facets);}
    static boolean includes(Player p,Map<String,Set<String>> choices){
        for(Map.Entry<String,Set<String>> e:choices.entrySet())if(!e.getValue().isEmpty()&&Collections.disjoint(tags(p,e.getKey()),e.getValue()))return false;
        return true;
    }
    void open(){
        LinearLayout l=a.panel(a.tab==0?"Filter roster":"Filter history");
        EditText search=a.input("Name, tag or keyword",a.query,InputType.TYPE_CLASS_TEXT,90);search.setSingleLine();search.setBackground(a.shape(a.c.raised,12,0));l.addView(search);a.space(l,9);
        int[] sort={a.sort};boolean[] star={a.star};
        if(a.tab==0){
            a.inlineChoice(l,LIST,"Sort by",sorts,sort[0],i->{sort[0]=i;return true;});
        }
        Map<String,Set<String>> next=new LinkedHashMap<>();
        TextView apply=a.button("Apply",null,true,()->{
            a.query=a.value(search);a.sort=sort[0];a.prefs.edit().putInt("sort",a.sort).apply();a.star=star[0];
            clear();next.forEach((k,set)->{if(!set.isEmpty())facets.put(k,set);});a.close();a.limit=36;a.render(false);
        });
        Runnable update=()->{
            int n=0;String q=a.value(search).toLowerCase(Locale.ROOT).replaceFirst("^@","");
            for(Player p:a.data.active())if((!star[0]||p.favorite())&&(q.isEmpty()||p.matches(q))&&includes(p,next)&&(a.tab==0||!p.logs().isEmpty()))n++;
            apply.setText("Show "+n+(n==1?" player":" players"));
        };
        a.space(l,10);
        LinearLayout favorites=a.box(true);a.pad(favorites,14,11);
        ImageView starIcon=a.icon(STAR,a.c.signal,20);favorites.addView(starIcon);a.gap(favorites,12);
        favorites.addView(a.text("Favorites only",15,580,a.c.ink),a.weight());
        android.widget.Switch toggle=new android.widget.Switch(a);
        toggle.setChecked(star[0]);toggle.setClickable(false);toggle.setFocusable(false);
        toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(a.c.ink));
        toggle.setTrackTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{a.c.accent,a.c.border}));
        favorites.addView(toggle);favorites.setMinimumHeight(a.d(49));l.addView(favorites);
        a.touch(favorites,a.c.raised,12,0,()->{star[0]=!star[0];toggle.setChecked(star[0]);update.run();});
        a.space(l,9);
        LinkedHashSet<String> groups=new LinkedHashSet<>();if(a.tab==1)groups.add(MODE);
        for(int i=0;i<7;i++)groups.add(key(i));groups.add(MODE);
        for(Player p:a.data.active())groups.addAll(p.extras());groups.addAll(facets.keySet());
        for(String k:groups){
            Set<String> selected=new LinkedHashSet<>(facets.getOrDefault(k,Collections.emptySet()));next.put(k,selected);
            Set<String> values=new TreeSet<>(selected);for(Player p:a.data.active())values.addAll(tags(p,k));
            if(values.isEmpty())continue;
            LinearLayout r=a.box(true);a.pad(r,3,9);r.setMinimumHeight(a.d(46));l.addView(r);
            r.addView(a.text(k.equals(MODE)?"Game mode":a.category(k),15,610,a.c.ink),a.weight());
            TextView badge=a.text("",13,620,a.c.signal);r.addView(badge);a.gap(r,6);ImageView arrow=a.icon(CHEVRON,a.c.muted,17);r.addView(arrow);
            LinearLayout flow=a.box(false);l.addView(flow);flow.setVisibility(View.GONE);
            int group=Arrays.asList(FIELDS).indexOf(k)-8;
            List<String> defaults=group>=0&&group<PRESETS.length?Arrays.asList(PRESETS[group]):new ArrayList<>(values);
            Set<String> ordered=new LinkedHashSet<>(defaults);ordered.retainAll(values);ordered.addAll(values);
            MainActivity.Flow standard=a.new Flow(),custom=a.new Flow();
            Runnable label=()->badge.setText(selected.isEmpty()?"Any":selected.size()+" selected");label.run();
            a.touch(r,0,9,0,()->{boolean on=flow.getVisibility()==View.GONE;flow.setVisibility(on?View.VISIBLE:View.GONE);arrow.animate().rotation(on?90:0).setDuration(240).start();if(on)Motion.enter(flow,a.d(8));});
            for(String s:ordered){
                TextView t=a.chip(s,selected.contains(s),()->{});
                t.setOnClickListener(v->{boolean on=!selected.remove(s);if(on)selected.add(s);t.setSelected(on);
                    t.setTextColor(on?a.c.onAccent:a.c.ink);t.setBackground(a.shape(on?a.c.accent:a.c.raised,10,0));Motion.pulse(t);label.run();update.run();});
                (defaults.contains(s)?standard:custom).addView(t);
            }
            if(standard.getChildCount()>0)flow.addView(standard);
            if(custom.getChildCount()>0){
                if(standard.getChildCount()>0)a.space(flow,8);
                flow.addView(a.text("Your tags",13,620,a.c.signal));
                a.space(flow,6);flow.addView(custom);
            }
            a.rule(l);
        }
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){update.run();}
            public void afterTextChanged(Editable s){}
        });
        a.space(l,10);LinearLayout actions=a.box(true);l.addView(actions);
        actions.addView(a.button("Reset",null,false,()->{clear();a.star=false;a.query="";a.limit=36;a.sort=0;a.prefs.edit().putInt("sort",0).apply();a.close();a.render(false);}),new LinearLayout.LayoutParams(0,H,.65f));
        a.gap(actions,8);actions.addView(apply,a.weight());update.run();a.show();
    }
}

package com.wrakeeb.tftrack;

import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;

/** The provider maintains the global index UI. Season search remains native. */
final class Directory {
    final MainActivity a;
    final Hub h;
    WebView web;
    TextView title;
    static final String DOMAIN="the-finals-leaderboard.com";
    Directory(Hub hub){h=hub;a=h.a;}
    String url(){
        boolean club=h.screen==Hub.CLUBS;
        String route="https://"+DOMAIN+(club?"/clubs":"/players");
        String q=club?Explorer.clean(h.term):h.term;
        if(q.isEmpty())return route;
        return route+((club||Explorer.exact(q))?"/":"?q=")+Uri.encode(q);
    }
    boolean safe(Uri uri){
        return "https".equals(uri.getScheme())&&DOMAIN.equalsIgnoreCase(uri.getHost())&&uri.getUserInfo()==null&&(uri.getPort()==-1||uri.getPort()==443);
    }
    void open(){String current=web==null?null:web.getUrl();a.open(current!=null&&safe(Uri.parse(current))?current:url());}
    void reload(){if(web!=null)web.reload();else h.redraw();}
    boolean back(){if(web!=null&&web.canGoBack()){web.goBack();return true;}return false;}
    void dispose(){
        WebView old=web;web=null;
        if(old!=null){if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);old.stopLoading();old.destroy();}
    }
    void selector(){
        LinearLayout bar=a.box(false);a.pad(bar,15,6);
        bar.addView(a.segments(new String[]{"Full leaderboard","Season search"},h.live?0:1,i->{
            if(h.live==(i==0))return;
            if(web!=null&&web.getUrl()!=null){
                Uri uri=Uri.parse(web.getUrl());java.util.List<String> parts=uri.getPathSegments();
                if(!parts.isEmpty()&&parts.get(0).equals(h.screen==Hub.CLUBS?"clubs":"players")){
                    String q=parts.size()>1?parts.get(1):uri.getQueryParameter("q");
                    h.term=q==null?"":q;
                }
            }
            h.live=i==0;h.redraw();
        }));
        a.root.addView(bar,1,a.lp(W,H));
    }
    void error(){
        dispose();a.scroller.setVisibility(View.VISIBLE);a.body.removeAllViews();
        a.description(a.body,"Couldn’t load the full leaderboard. Try season search, or use your browser.");
        a.body.addView(a.button("Try again",REFRESH,true,h::redraw));a.space(a.body,10);
        a.body.addView(a.button("Open website",OPEN,false,this::open));
    }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    void render(){
        a.scroller.setVisibility(View.GONE);
        try{web=new WebView(a);}catch(RuntimeException e){error();return;}
        WebSettings config=web.getSettings();config.setJavaScriptEnabled(true);config.setDomStorageEnabled(true);
        config.setAllowContentAccess(false);config.setAllowFileAccess(false);config.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        config.setJavaScriptCanOpenWindowsAutomatically(false);config.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setBackgroundColor(a.c.background);
        ProgressBar loading=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        a.root.addView(loading,a.lp(W,a.d(3)));
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int progress){loading.setProgress(progress);loading.setVisibility(progress<100?View.VISIBLE:View.INVISIBLE);}
        });
        web.setWebViewClient(new WebViewClient(){
            @Override public void doUpdateVisitedHistory(WebView v,String address,boolean reload){
                if(v!=web||address==null)return;
                Uri route=Uri.parse(address);if(!safe(route))return;
                java.util.List<String> segments=route.getPathSegments();
                String base=segments.isEmpty()?"":segments.get(0);
                if(base.equals("players")||base.equals("clubs")){
                    h.screen=base.equals("players")?Hub.PLAYERS:Hub.CLUBS;
                    String search=segments.size()>1?segments.get(1):route.getQueryParameter("q");
                    h.term=search==null?"":search;
                    if(title!=null)title.setText(h.title());
                }else if(title!=null)title.setText("Leaderboard");
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();if(safe(u))return false;
                if(r.isForMainFrame()&&r.hasGesture()&&"https".equals(u.getScheme()))a.open(u.toString());
                return true;
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(v==web&&r.isForMainFrame())a.main.post(()->{if(v==web){loading.setVisibility(View.GONE);error();}});
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(v==web){
                    web=null;
                    if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);
                    v.destroy();loading.setVisibility(View.GONE);error();
                }return true;
            }
        });
        a.root.addView(web,new LinearLayout.LayoutParams(W,0,1));web.loadUrl(url());
    }
}

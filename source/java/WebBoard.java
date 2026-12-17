package com.wrakeeb.tftrack;

import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import static com.wrakeeb.tftrack.MainActivity.*;
import static com.wrakeeb.tftrack.Glyph.Mark.*;

/** The provider maintains the global index UI. Season search remains native. */
final class WebBoard {
    final MainActivity a;
    final Hub h;
    WebView web;
    TextView title;
    static final String DOMAIN="the-finals-leaderboard.com";
    WebBoard(Hub hub){h=hub;a=h.a;}
    String url(){return "https://"+DOMAIN+"/";}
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
    void error(){
        dispose();a.scroller.setVisibility(View.VISIBLE);a.body.removeAllViews();
        a.description(a.body,"Couldn’t load the full leaderboard. Try native standings, or use your browser.");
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

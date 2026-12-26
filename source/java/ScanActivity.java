package com.wrakeeb.tftrack;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.util.*;

/** The OS takes or selects one image. An offline, local-only WebView runs the same OCR as the website. */
public final class ScanActivity extends Activity {
    private static final String ORIGIN="https://appassets.androidplatform.net";
    private static final int ACCESS=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private File photo;
    private Uri source;
    private WebView web;
    private volatile byte[] frame;
    private Uri output(){return Uri.parse("content://"+getPackageName()+".cards/"+photo.getName());}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().getDecorView().setBackgroundColor(0xff17151a);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        if(state!=null){
            String file=state.getString("photo");
            if(file!=null&&file.matches("scan-[a-f0-9-]{36}\\.jpg"))photo=new File(getCacheDir(),file);
            String uri=state.getString("source");
            if(uri!=null)prepare(Uri.parse(uri));
            return;
        }
        boolean camera=getIntent().getBooleanExtra("camera",false);
        try{
            Intent i;
            if(camera){
                File[] stale=getCacheDir().listFiles((d,f)->f.matches("scan-[a-f0-9-]{36}\\.jpg"));
                if(stale!=null)for(File f:stale)if(System.currentTimeMillis()-f.lastModified()>3600000)f.delete();
                photo=new File(getCacheDir(),"scan-"+UUID.randomUUID()+".jpg");
                if(!photo.createNewFile())throw new IOException();
                i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,output()).addFlags(ACCESS);
                i.setClipData(ClipData.newRawUri("Scan",output()));
            }else i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
            startActivityForResult(i,1);
        }catch(Exception e){fail(camera?"Camera unavailable. Try a screenshot.":"Image picker unavailable.");}
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        if(photo!=null)out.putString("photo",photo.getName());
        if(source!=null)out.putString("source",source.toString());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1||result!=RESULT_OK){finish();return;}
        if(photo!=null)revokeUriPermission(output(),ACCESS);
        Uri uri=photo!=null?output():data==null?null:data.getData();
        if(uri==null||!"content".equals(uri.getScheme())){fail("No image selected");return;}
        prepare(uri);
    }
    private void prepare(Uri uri){
        source=uri;
        new Thread(()->{
            try{
                Bitmap image;
                if(Build.VERSION.SDK_INT>=28){
                    image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,src)->{
                        int dim=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        if(dim>2500)decoder.setTargetSize(Math.max(1,(int)(info.getSize().getWidth()*2500.0/dim)),Math.max(1,(int)(info.getSize().getHeight()*2500.0/dim)));
                    });
                }else{
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                    try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opts);}
                    opts.inJustDecodeBounds=false;opts.inSampleSize=1;
                    while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>2500)opts.inSampleSize*=2;
                    try(InputStream in=getContentResolver().openInputStream(uri)){image=BitmapFactory.decodeStream(in,null,opts);}
                }
                if(image==null)throw new IOException();
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                try{if(!image.compress(Bitmap.CompressFormat.JPEG,97,out))throw new IOException();}
                finally{image.recycle();}
                frame=out.toByteArray();
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())openScanner();});
            }catch(IOException|RuntimeException|OutOfMemoryError e){runOnUiThread(()->fail("Can't open that image. Try a smaller screenshot."));}
        },"discord-frame").start();
    }
    private void fail(String message){
        if(isDestroyed()||isFinishing())return;
        Toast.makeText(this,message,Toast.LENGTH_LONG).show();finish();
    }
    private WebResourceResponse resource(Uri uri){
        String path=uri.getPath();
        if("https".equals(uri.getScheme())&&"appassets.androidplatform.net".equals(uri.getAuthority())&&path!=null)try{
            if("/scan/saira.ttf".equals(path))return response("font/ttf",getResources().openRawResource(R.font.saira));
            byte[] jpg=frame;
            if("/frame".equals(path)&&jpg!=null)return response("image/jpeg",new ByteArrayInputStream(jpg));
            if(path.matches("/scan/(index\\.html|scan\\.css|(?:android|scan|recognize)\\.js|eng\\.traineddata|tesseract-core-lstm\\.(?:js|wasm))")){
                String type=path.endsWith(".css")?"text/css":path.endsWith(".js")?"application/javascript":path.endsWith(".html")?"text/html":path.endsWith(".wasm")?"application/wasm":"application/octet-stream";
                return response(type,getAssets().open(path.substring(1)));
            }
        }catch(IOException ignored){}
        return new WebResourceResponse("text/plain","UTF-8",404,"Unavailable",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
    }
    private WebResourceResponse response(String mime,InputStream in){
        Map<String,String> headers=new HashMap<>();headers.put("Cache-Control","no-store");
        headers.put("Content-Security-Policy","default-src 'none'; img-src 'self'; style-src 'self'; script-src 'self' 'wasm-unsafe-eval'; worker-src blob:; font-src 'self'; connect-src 'self'; base-uri 'none'; form-action 'none'");
        return new WebResourceResponse(mime,mime.startsWith("text/")||mime.endsWith("javascript")?"UTF-8":null,200,"OK",headers,in);
    }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private void openScanner(){
        try{
            web=new WebView(this);web.setBackgroundColor(0xff17151a);
            android.widget.FrameLayout host=new android.widget.FrameLayout(this);
            host.addView(web);setContentView(host);
            if(Build.VERSION.SDK_INT>=30){
                host.setOnApplyWindowInsetsListener((v,ins)->{
                    Insets edges=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                    v.setPadding(edges.left,edges.top,edges.right,edges.bottom);return WindowInsets.CONSUMED;
                });
                host.requestApplyInsets();
            }
            WebSettings s=web.getSettings();s.setBlockNetworkLoads(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setJavaScriptEnabled(true);
            web.setWebViewClient(new WebViewClient(){
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return resource(r.getUrl());}
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return true;}
                @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                    if(r.isForMainFrame())fail("Scanner unavailable. Check Android System WebView.");
                }
            });
            web.addJavascriptInterface(new Bridge(),"ScanHost");
            web.loadUrl(ORIGIN+"/scan/index.html");
        }catch(RuntimeException e){fail("Update Android System WebView to use the scanner.");}
    }
    public final class Bridge {
        @JavascriptInterface public void cancelScan(){runOnUiThread(ScanActivity.this::finish);}
        @JavascriptInterface public void applyNames(String name,String user){
            if(name==null||user==null||name.length()>100||user.length()>100)return;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                setResult(RESULT_OK,new Intent().putExtra("display",name.trim()).putExtra("user",user.trim()));finish();
            });
        }
    }
    @Override protected void onDestroy(){
        if(web!=null){web.removeJavascriptInterface("ScanHost");web.stopLoading();web.destroy();web=null;}
        frame=null;
        if(photo!=null&&!isChangingConfigurations()){revokeUriPermission(output(),ACCESS);photo.delete();}
        super.onDestroy();
    }
}

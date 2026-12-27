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
import android.media.ExifInterface;
import android.app.AlertDialog;
import java.io.*;
import java.util.*;

/** The OS takes or selects one image. An offline, local-only WebView runs the same OCR as the website. */
public final class ScanActivity extends Activity {
    private static final String ORIGIN="https://appassets.androidplatform.net";
    private static final int ACCESS=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private File photo;
    private Uri source;
    private boolean returned;
    private volatile String frameType="image/jpeg";
    private static final int MAX_SIDE=2400;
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
            returned=state.getBoolean("returned");
            if(returned)prepare(uri==null?null:Uri.parse(uri),null);
            return;
        }
        launch(getIntent().getBooleanExtra("camera",false));
    }
    private void launch(boolean camera){
        releasePhoto();
        source=null;
        returned=false;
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
        out.putBoolean("returned",returned);
        if(photo!=null)out.putString("photo",photo.getName());
        if(source!=null)out.putString("source",source.toString());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1||result!=RESULT_OK){finish();return;}
        // Some camera apps return a separate URI or a thumbnail even with EXTRA_OUTPUT.
        Uri uri=data==null?null:data.getData();
        if(uri!=null&&(!"content".equals(uri.getScheme())||uri.getAuthority()==null||
           uri.getAuthority().equals(getPackageName()+".cards")))uri=null;
        Bitmap thumbnail=null;
        if(photo!=null&&data!=null)try{
            Object extra=data.getExtras()==null?null:data.getExtras().get("data");
            if(extra instanceof Bitmap)thumbnail=(Bitmap)extra;
        }catch(RuntimeException ignored){}
        returned=true;
        prepare(uri,thumbnail);
    }
    private InputStream stream(File file,Uri uri)throws IOException{
        InputStream input=file!=null?new FileInputStream(file):getContentResolver().openInputStream(uri);
        if(input==null)throw new FileNotFoundException();
        return input;
    }
    private Bitmap decode(File file,Uri uri){
        if(file!=null&&file.length()==0)return null;
        if(Build.VERSION.SDK_INT>=28)try{
            ImageDecoder.Source input=file!=null?ImageDecoder.createSource(file):ImageDecoder.createSource(getContentResolver(),uri);
            return ImageDecoder.decodeBitmap(input,(decoder,info,src)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                double scale=Math.min(1,(double)MAX_SIDE/Math.max(w,h));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                if(scale<1)decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
            });
        }catch(IOException|RuntimeException|OutOfMemoryError ignored){}
        // Older Android versions and some provider-backed JPEGs need a stream decoder.
        try{
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inJustDecodeBounds=true;
            try(InputStream in=stream(file,uri)){BitmapFactory.decodeStream(in,null,opts);}
            if(opts.outWidth<=0||opts.outHeight<=0)return null;
            opts.inJustDecodeBounds=false;
            opts.inSampleSize=1;
            while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>MAX_SIDE)opts.inSampleSize*=2;
            opts.inPreferredConfig=Bitmap.Config.RGB_565;
            Matrix transform=new Matrix();
            try(InputStream in=stream(file,uri)){
                ExifInterface exif=new ExifInterface(in);
                switch(exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)){
                    case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:transform.setScale(-1,1);break;
                    case ExifInterface.ORIENTATION_ROTATE_180:transform.setRotate(180);break;
                    case ExifInterface.ORIENTATION_FLIP_VERTICAL:transform.setScale(1,-1);break;
                    case ExifInterface.ORIENTATION_TRANSPOSE:transform.setScale(1,-1);transform.postRotate(90);break;
                    case ExifInterface.ORIENTATION_ROTATE_90:transform.setRotate(90);break;
                    case ExifInterface.ORIENTATION_TRANSVERSE:transform.setScale(-1,1);transform.postRotate(90);break;
                    case ExifInterface.ORIENTATION_ROTATE_270:transform.setRotate(270);break;
                }
            }catch(IOException|RuntimeException ignored){}
            Bitmap b;
            try(InputStream in=stream(file,uri)){b=BitmapFactory.decodeStream(in,null,opts);}
            if(b==null||transform.isIdentity())return b;
            Bitmap rotated=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),transform,true);
            if(rotated!=b)b.recycle();
            return rotated;
        }catch(IOException|RuntimeException|OutOfMemoryError ignored){return null;}
    }
    private void prepare(Uri uri,Bitmap thumbnail){
        source=uri;
        File capture=photo;
        new Thread(()->{
            Bitmap image=null;
            try{
                // Read our own file directly. Give cameras which finish the write
                // after RESULT_OK a short window before trying alternate results.
                if(capture!=null){
                    for(int delay:new int[]{0,120,320,600}){
                        if(delay>0)SystemClock.sleep(delay);
                        if(isDestroyed()||isFinishing())return;
                        image=decode(capture,null);
                        if(image!=null)break;
                    }
                }
                if(image==null&&uri!=null)image=decode(null,uri);
                if(image==null)image=thumbnail;
                if(image==null)throw new IOException();
                boolean lossless=(long)image.getWidth()*image.getHeight()<=1600000;
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                if(!image.compress(lossless?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,97,out))throw new IOException();
                frameType=lossless?"image/png":"image/jpeg";
                frame=out.toByteArray();
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    if(photo!=null)revokeUriPermission(output(),ACCESS);
                    openScanner();
                });
            }catch(IOException|RuntimeException|OutOfMemoryError e){
                runOnUiThread(()->retry(capture!=null));
            }finally{
                if(image!=null)image.recycle();
                if(thumbnail!=null&&thumbnail!=image)thumbnail.recycle();
            }
        },"discord-frame").start();
    }
    private void retry(boolean camera){
        if(isDestroyed()||isFinishing())return;
        releasePhoto();
        new AlertDialog.Builder(this)
            .setTitle(camera?"No usable photo returned":"Couldn’t read that image")
            .setMessage("Try a new photo or choose a screenshot with both Discord names visible.")
            .setPositiveButton(camera?"Retake photo":"Choose image",(d,w)->launch(camera))
            .setNeutralButton(camera?"Choose image":"Take photo",(d,w)->launch(!camera))
            .setNegativeButton("Cancel",(d,w)->finish()).setOnCancelListener(d->finish()).show();
    }
    private void releasePhoto(){
        if(photo==null)return;
        revokeUriPermission(output(),ACCESS);
        photo.delete();
        photo=null;
    }
    private void fail(String message){
        if(isDestroyed()||isFinishing())return;
        Toast.makeText(this,message,Toast.LENGTH_LONG).show();finish();
    }
    private WebResourceResponse resource(Uri uri){
        String path=uri.getPath();
        if("https".equals(uri.getScheme())&&"appassets.androidplatform.net".equals(uri.getAuthority())&&path!=null)try{
            if("/scan/saira.ttf".equals(path))return response("font/ttf",getResources().openRawResource(R.font.saira));
            byte[] bytes=frame;
            if("/frame".equals(path)&&bytes!=null)return response(frameType,new ByteArrayInputStream(bytes));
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
        if(!isChangingConfigurations())releasePhoto();
        super.onDestroy();
    }
}

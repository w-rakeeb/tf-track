package com.wrakeeb.tftrack;

import android.graphics.*;
import java.io.*;
import java.util.Base64;

final class Media {
    interface Source { InputStream open() throws IOException; }
    static String load(Source source)throws IOException{
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        try(InputStream in=source.open()){BitmapFactory.decodeStream(in,null,opts);}
        if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException("Invalid image");
        opts.inJustDecodeBounds=false;opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>768)opts.inSampleSize*=2;
        Bitmap raw;
        try(InputStream in=source.open()){raw=BitmapFactory.decodeStream(in,null,opts);}
        if(raw==null)throw new IOException("Invalid picture");
        int size=Math.min(raw.getWidth(),raw.getHeight());
        Bitmap thumb=Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(thumb);c.drawColor(0xff262934);int x=(raw.getWidth()-size)/2,y=(raw.getHeight()-size)/2;
        c.drawBitmap(raw,new Rect(x,y,x+size,y+size),new Rect(0,0,112,112),new Paint(Paint.FILTER_BITMAP_FLAG));
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        thumb.compress(Bitmap.CompressFormat.JPEG,78,out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
}

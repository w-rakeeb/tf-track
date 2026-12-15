package com.wrakeeb.tftrack;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Temporary PNGs are available only by an explicit Android read grant. */
public final class CardProvider extends ContentProvider {
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return "image/png";}
    private File resolve(Uri uri){
        String name=uri.getLastPathSegment();
        if(name==null||!name.matches("tf-[a-f0-9-]{36}\\.png")||uri.getPathSegments().size()!=1)throw new IllegalArgumentException();
        return new File(getContext().getCacheDir(),name);
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException();
        File f=resolve(uri);if(System.currentTimeMillis()-f.lastModified()>86400000L)throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri uri,String[] fields,String where,String[] args,String order){
        File f=resolve(uri);if(fields==null)fields=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(fields);MatrixCursor.RowBuilder row=cursor.newRow();
        for(String field:fields)if(OpenableColumns.DISPLAY_NAME.equals(field))row.add("TF-TRACK.png");
            else if(OpenableColumns.SIZE.equals(field))row.add(f.length());else row.add(null);
        return cursor;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}

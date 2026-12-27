package com.wrakeeb.tftrack;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Shared PNGs are read-only. The camera gets a grant for one temporary JPEG. */
public final class CardProvider extends ContentProvider {
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return resolve(uri).getName().endsWith(".jpg")?"image/jpeg":"image/png";}
    private File resolve(Uri uri){
        String name=uri.getLastPathSegment();
        if(name==null||!name.matches("(?:tf-[a-f0-9-]{36}\\.png|scan-[a-f0-9-]{36}\\.jpg)")||uri.getPathSegments().size()!=1)throw new IllegalArgumentException();
        return new File(getContext().getCacheDir(),name);
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        File f=resolve(uri);if(System.currentTimeMillis()-f.lastModified()>86400000L)throw new FileNotFoundException();
        if("r".equals(mode))return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
        if(f.isFile()&&f.getName().endsWith(".jpg")&&mode.matches("w|wt|wa|rw|rwt")){
            // A camera can reopen an existing JPEG in rw mode to update EXIF.
            // Only truncate when the requested mode calls for it.
            return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode));
        }
        throw new FileNotFoundException();
    }
    public Cursor query(Uri uri,String[] fields,String where,String[] args,String order){
        File f=resolve(uri);if(fields==null)fields=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(fields);MatrixCursor.RowBuilder row=cursor.newRow();
        for(String field:fields)if(OpenableColumns.DISPLAY_NAME.equals(field))row.add(f.getName().endsWith(".jpg")?"Discord-scan.jpg":"TF-TRACK.png");
            else if(OpenableColumns.SIZE.equals(field))row.add(f.length());else row.add(null);
        return cursor;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}

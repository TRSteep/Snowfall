package com.trsteep.snowfall;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;

final class Wallpaper {
    private final Context context;
    private final AtomicFile file;

    Wallpaper(Context context) {
        this.context=context;
        file=new AtomicFile(new File(context.getFilesDir(),"wallpaper.jpg"));
    }

    Bitmap read() throws IOException {
        try (InputStream in=file.openRead()) {
            return BitmapFactory.decodeStream(in);
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    void reset() { file.delete(); }

    Bitmap importImage(Uri uri) throws IOException {
        Bitmap image;
        if (Build.VERSION.SDK_INT>=28) {
            ImageDecoder.Source source=ImageDecoder.createSource(context.getContentResolver(),uri);
            image=ImageDecoder.decodeBitmap(source,(decoder,info,src)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                int longest=Math.max(w,h);
                if (longest>2880) decoder.setTargetSize(Math.max(1,(int)(w*2880.0/longest)),
                        Math.max(1,(int)(h*2880.0/longest)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        } else {
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inJustDecodeBounds=true;
            try (InputStream in=context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in,null,opts);
            }
            opts.inSampleSize=1;
            while (Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>2880) opts.inSampleSize*=2;
            opts.inJustDecodeBounds=false;
            try (InputStream in=context.getContentResolver().openInputStream(uri)) {
                image=BitmapFactory.decodeStream(in,null,opts);
            }
        }
        if (image==null) throw new IOException("Image decoding failed");
        FileOutputStream out=file.startWrite();
        try {
            if (!image.compress(Bitmap.CompressFormat.JPEG,94,out)) throw new IOException("Encoding failed");
            file.finishWrite(out);
        } catch (IOException | RuntimeException e) {
            file.failWrite(out);
            throw e;
        }
        return image;
    }
}

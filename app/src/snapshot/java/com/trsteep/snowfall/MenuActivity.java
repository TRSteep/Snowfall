package com.trsteep.snowfall;

import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;

public class MenuActivity extends StartActivity {
    @Override void content() {
        option("Выбрать скриншот",
                "Сделайте обычный скриншот рабочего стола и выберите его здесь. Snowfall Copy найдёт значки и запустит снегопад. Снимок обрабатывается на устройстве.",this::chooseScreenshot);
    }

    private static final int PICK=41;
    private boolean loading;
    void chooseScreenshot() {
        if (loading) return;
        Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try { startActivityForResult(open,PICK); }
        catch (ActivityNotFoundException e) { message("Не найдено приложение для выбора файла"); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PICK || result!=RESULT_OK || data==null || data.getData()==null) return;
        loading=true;
        new Thread(()->{
            Bitmap image=null;
            try {
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inJustDecodeBounds=true;
                try (java.io.InputStream in=getContentResolver().openInputStream(data.getData())) {
                    BitmapFactory.decodeStream(in,null,options);
                }
                int w=options.outWidth,h=options.outHeight;
                if (w>0 && h>0 && w<=32768 && h<=32768) {
                    options.inSampleSize=1;
                    while (Math.max(w,h)/options.inSampleSize>4096 ||
                            (long)w*h/options.inSampleSize/options.inSampleSize>8000000)
                        options.inSampleSize*=2;
                    options.inJustDecodeBounds=false;
                    try (java.io.InputStream in=getContentResolver().openInputStream(data.getData())) {
                        image=BitmapFactory.decodeStream(in,null,options);
                    }
                }
            } catch (java.io.IOException | RuntimeException ignored) { }
            Bitmap decoded=image;
            runOnUiThread(()->{
                loading=false;
                if (isFinishing() || isDestroyed()) return;
                if (decoded==null) message("Не удалось прочитать изображение. Выберите скриншот PNG или JPEG.");
                else selected(decoded);
            });
        },"ReadScreenshot").start();
    }

    private void selected(Bitmap photo) {
        MainActivity.snapshot=photo;
        startActivity(new Intent(this,MainActivity.class));
    }
}

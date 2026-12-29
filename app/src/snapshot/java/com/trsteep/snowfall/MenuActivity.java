package com.trsteep.snowfall;

import android.content.Intent;
import android.graphics.Bitmap;

public class MenuActivity extends StartActivity {
    @Override void content() {
        option("Выбрать скриншот",
                "Сделайте обычный скриншот рабочего стола и выберите его здесь. Snowfall Copy найдёт значки и запустит снегопад. Снимок обрабатывается на устройстве.",this::chooseScreenshot);
    }

    @Override void selected(Bitmap photo) {
        MainActivity.snapshot=photo;
        startActivity(new Intent(this,MainActivity.class));
    }
}

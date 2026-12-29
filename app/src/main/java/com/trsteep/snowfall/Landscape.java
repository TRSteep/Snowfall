package com.trsteep.snowfall;

import android.graphics.*;
import java.util.Random;

final class Landscape {
    static Bitmap draw(int width,int height,float density) {
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        c.scale(density,density);
        float w=width/density,h=height/density;
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Random rng=new Random(51);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{
            0xff07152f,0xff295180,0xff92c4de,0xffffc8b1,0xff385881},
            new float[]{0,.21f,.34f,.408f,.58f},Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        p.setShader(null);
        for(int j=0;j<110;j++) {
            p.setColor(0x66f3faff);
            c.drawCircle(rng.nextFloat()*w,rng.nextFloat()*h*.29f,rng.nextFloat()*.8f,p);
        }
        float mx=w*.78f,my=h*.293f;
        p.setShader(new RadialGradient(mx,my,65,0x88fff7d9,0x00ffead5,Shader.TileMode.CLAMP));
        c.drawCircle(mx,my,65,p);
        p.setShader(null);
        p.setColor(0xfffff6e5);
        c.drawCircle(mx,my,15,p);
        int[] shades={0xff6891b3,0xff426c96,0xff25486e,0xff173456,0xff0b213d};
        Path ridge=new Path();
        for(int j=0;j<shades.length;j++) {
            ridge.rewind();
            ridge.moveTo(0,h);
            float noise=0;
            for(int i=0;i<=300;i++) {
                float t=i/300f,x=t*w;
                noise=.87f*noise+(rng.nextFloat()-.5f)*3;
                float y=h*(.373f+j*.054f+.031f*(float)Math.sin(t*7+j*2)
                        +.016f*(float)Math.sin(t*15+j)+.006f*(float)Math.sin(t*38))+noise;
                ridge.lineTo(x,y);
                if (j>=2 && rng.nextFloat()<.48f) {
                    float s=(j-1)*(4+rng.nextFloat()*14);
                    for(int k=0;k<4;k++) {
                        float top=y-s+k*s*.2f,r=s*(.08f+k*.029f);
                        ridge.lineTo(x-r,top+s*.42f);
                        ridge.lineTo(x,top);
                        ridge.lineTo(x+r,top+s*.42f);
                        ridge.lineTo(x,y);
                    }
                }
            }
            ridge.lineTo(w,h);
            ridge.close();
            p.setColor(shades[j]);
            c.drawPath(ridge,p);
        }
        p.setShader(new LinearGradient(0,h*.36f,0,h,0x00071730,0xdd050f24,Shader.TileMode.CLAMP));
        c.drawRect(0,h*.36f,w,h,p);
        return b;
    }
}

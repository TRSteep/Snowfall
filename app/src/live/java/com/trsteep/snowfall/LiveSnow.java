package com.trsteep.snowfall;

import java.util.Random;

final class LiveSnow {
    static final class Flake {
        float x,y,r,speed,phase;
    }

    private final float width,height;
    final Flake[] flakes;
    private float time;
    private float gx,gy;
    private boolean initialized;
    float downX,downY=1;

    LiveSnow(float width,float height) {
        this.width=width;
        this.height=height;
        Random random=new Random();
        flakes=new Flake[Math.min(650,(int)(width*height/1050)+65)];
        for (int i=0;i<flakes.length;i++) {
            Flake f=flakes[i]=new Flake();
            f.x=random.nextFloat()*width;
            f.y=random.nextFloat()*height;
            f.r=.55f+1.85f*random.nextFloat();
            f.speed=.85f*(25+34*f.r+24*random.nextFloat());
            f.phase=random.nextFloat()*6.28f;
        }
    }

    // Accelerometer axes stay fixed to the device, even when Android rotates the UI.
    void acceleration(float x,float y,int rotation) {
        float blend=initialized?.22f:1f;
        initialized=true;
        gx+=blend*(x-gx);
        gy+=blend*(y-gy);
        float length=(float)Math.hypot(gx,gy);
        if (length<1.2f) return; // Nearly flat, keep the last stable direction.
        float dx=-gx/length,dy=gy/length;
        switch (rotation) {
            case 1: downX=dy; downY=-dx; break;
            case 2: downX=-dx; downY=-dy; break;
            case 3: downX=-dy; downY=dx; break;
            default: downX=dx; downY=dy;
        }
    }

    void step(float dt) {
        time+=dt;
        for (Flake f:flakes) {
            float drift=.13f*(float)Math.sin(f.phase+time*1.8f);
            float distance=dt*f.speed;
            f.x=wrap(f.x+distance*(downX+drift*downY),width,f.r);
            f.y=wrap(f.y+distance*(downY-drift*downX),height,f.r);
        }
    }

    private static float wrap(float value,float size,float radius) {
        if (value < -radius) return value+size+2*radius;
        if (value > size+radius) return value-size-2*radius;
        return value;
    }
}

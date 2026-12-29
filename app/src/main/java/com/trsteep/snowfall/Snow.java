package com.trsteep.snowfall;

import java.util.ArrayList;
import java.util.Random;

final class Snow {
    static final int N = 15;
    static final class Cap {
        final float left, top, step, limit;
        final float[] h = new float[N];
        final float[] surface = new float[N];
        Cap(float x, float y, float size) {
            left = x - size * .47f;
            top = y;
            step = size * .94f / (N - 1);
            limit = size * .31f;
            for (int i=0;i<N;i++) {
                float t=(i-7)/7f;
                surface[i]=step*1.55f*t*t*t*t;
            }
        }
        float base(int i) {
            return top + surface[i];
        }
        float peak() {
            float max = 0;
            for (float v : h) max = Math.max(max, v);
            return max;
        }
    }
    static final class Flake {
        float x, y, r, speed, phase, vx, vy, life;
        boolean loose;
    }

    final ArrayList<Cap> caps = new ArrayList<>();
    final Flake[] flakes;
    final float width, height;
    private final Random random;
    private float time, tilt, cooldown;
    private int cursor;

    Snow(float w, float h, long seed) {
        width = w;
        height = h;
        random = new Random(seed);
        flakes = new Flake[Math.min(650, (int)(w*h/1050)+65)];
        for (int i=0; i<flakes.length; i++) {
            spawn(flakes[i] = new Flake());
            flakes[i].y = random.nextFloat()*height;
        }
    }
    private void spawn(Flake f) {
        f.x = random.nextFloat()*width;
        f.y = -3;
        f.r = .55f + 1.85f*random.nextFloat();
        f.speed = 25 + 34*f.r + 24*random.nextFloat();
        f.phase = random.nextFloat()*6.28f;
        f.loose = false;
    }

    static float slope(float tilt, float w, float h) {
        return Math.max(-1, Math.min(1, tilt))*w/h;
    }

    void update(float dt, float target, float shake) {
        time += dt;
        tilt += (target-tilt)*(1-(float)Math.exp(-dt*7));
        cooldown -= dt;
        boolean shaken = shake > .22f && cooldown <= 0;
        if (shaken) cooldown = .23f;
        float maxSlope = width/height;
        float drift = slope(tilt,width,height);
        for (Flake f : flakes) {
            float old = f.y;
            if (f.loose) {
                f.vy += 490*dt;
                f.vx += 180*tilt*dt;
                f.x += dt*f.vx;
                f.y += dt*f.vy;
                f.life -= dt;
                if (f.life <= 0 || f.y > height+5) spawn(f);
                continue;
            }
            float breeze = .085f*(float)Math.sin(time*.87f)
                    + .13f*(float)Math.sin(f.phase+time*1.8f);
            float dx = drift + breeze*(1-Math.abs(tilt));
            f.x += Math.min(maxSlope,Math.max(-maxSlope,dx))*dt*f.speed;
            f.y += dt*f.speed;
            if (f.x<0) f.x += width;
            if (f.x>=width) f.x -= width;
            if (f.y>height+3) { spawn(f); continue; }
            for (int k=0; k<caps.size(); k++) {
                Cap c = caps.get(k);
                if (f.y<c.top-c.limit-6 || old>c.top+7*c.step) continue;
                int i = Math.round((f.x-c.left)/c.step);
                if (i<0 || i>=N) continue;
                float y = c.base(i)-c.h[i];
                if (old<=y && f.y>=y) {
                    c.h[i] += .95f*f.r;
                    if (i>0) c.h[i-1] += .42f*f.r;
                    if (i<N-1) c.h[i+1] += .42f*f.r;
                    spawn(f);
                    break;
                }
            }
        }
        for (int k=0; k<caps.size(); k++) {
            Cap c = caps.get(k);
            // Transfer excess across neighbouring columns until the slope is stable.
            for (int j=1; j<N; j++) {
                int i = tilt>=0 ? j : N-j;
                float diff = c.h[i-1]-c.h[i]+.25f*(c.base(i)-c.base(i-1))+tilt*c.step*.8f;
                float amount = Math.max(0,Math.abs(diff)-c.step*.6f)*Math.min(.45f,dt*9);
                int src = diff>0 ? i-1 : i;
                amount = Math.min(amount,c.h[src]);
                c.h[src] -= amount;
                c.h[src==i ? i-1 : i] += amount;
            }
            float peak = c.peak();
            if (shaken && peak>.5f) shed(c, Math.min(1,shake*1.6f),true);
            else if (peak>c.limit*(1-.61f*Math.abs(tilt))) shed(c,.68f,false);
        }
    }
    private void shed(Cap c, float fraction, boolean shake) {
        int dir = Math.abs(tilt)>.12f ? (tilt>0 ? 1 : -1) : (random.nextBoolean()?1:-1);
        for (int i=0; i<N; i++) {
            float depth = c.h[i]*fraction;
            c.h[i] -= depth;
            if (depth<.35f) continue;
            Flake f = flakes[cursor++ % flakes.length];
            f.loose = true;
            f.x = c.left+i*c.step;
            f.y = c.base(i)-c.h[i]-depth*.5f;
            f.r = Math.min(4, .8f+depth*.28f);
            f.vx = dir*(40+random.nextFloat()*65)+(shake ? random.nextFloat()*240-120 : 0);
            f.vy = shake ? -random.nextFloat()*130 : random.nextFloat()*28;
            f.life = .48f+random.nextFloat()*.65f;
        }
    }
}

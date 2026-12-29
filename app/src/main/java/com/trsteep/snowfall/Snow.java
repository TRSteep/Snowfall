package com.trsteep.snowfall;

import java.util.ArrayList;
import java.util.Random;

final class Snow {
    static final int N = 15;
    static final class Cap {
        boolean roundedSquare;
        final float left, top, step, limit;
        final float[] h = new float[N];
        final float[] spill = new float[2];
        final float[] slide = new float[2];
        final float[] surface = new float[N];
        Cap(float x, float y, float size) {
            left = x - size * .47f;
            top = y;
            step = size * .94f / (N - 1);
            limit = size * .44f;
            for (int i=0;i<N;i++) {
                float t=(i-7)/7f;
                surface[i]=step*1.55f*t*t*t*t;
            }
        }
        float base(int i) {
            return top + surface[i];
        }
        void outline(boolean square) {
            roundedSquare=square;
            float half=size()*.5f;
            float radius=square?half*.5f:half;
            for (int j=0;j<N;j++) {
                float dx=Math.abs((j-(N-1)*.5f)*step);
                float arc=Math.max(0,dx-(half-radius));
                surface[j]=radius-(float)Math.sqrt(Math.max(0,radius*radius-arc*arc));
            }
        }
        float size() { return step*(N-1)/.94f; }
        float centerX() { return left+step*(N-1)*.5f; }
        float centerY() { return top+size()*.5f; }
        float peak() {
            float max = 0;
            for (float v : h) max = Math.max(max, v);
            return max;
        }
    }
    static final class Flake {
        float x, y, r, speed, phase, vx, vy;
    }

    final ArrayList<Cap> caps = new ArrayList<>();
    // Clock surfaces participate in collisions but not icon cutouts or greeting rows.
    private final ArrayList<Cap> digits = new ArrayList<>();
    private String clockDigits="";

    int surfaceCount() { return caps.size()+digits.size(); }
    Cap surfaceAt(int i) {
        return i<caps.size()?caps.get(i):digits.get(i-caps.size());
    }

    void replaceDigits(String text,ArrayList<Cap> next) {
        // Match from the units of minutes even when 9:59 becomes 10:00.
        for (int i=0;i<digits.size();i++) {
            Cap old=digits.get(i);
            int j=i+next.size()-digits.size();
            if (j>=0 && clockDigits.charAt(i)==text.charAt(j)) {
                Cap c=next.get(j);
                System.arraycopy(old.h,0,c.h,0,N);
                System.arraycopy(old.spill,0,c.spill,0,2);
                System.arraycopy(old.slide,0,c.slide,0,2);
            } else {
                for (int k=0;k<N;k++) {
                    for (float z=.2f;z<old.h[k];z+=1.9f)
                        emit(old.left+k*old.step,old.base(k)-z,tilt*45+scatter.nextFloat()*34-17,
                                scatter.nextFloat()*24,.8f+scatter.nextFloat()*1.25f);
                }
            }
        }
        digits.clear();
        digits.addAll(next);
        clockDigits=text;
    }
    final Flake[] flakes;
    final float width, height;
    private final Random random;
    private float time, tilt, cooldown;
    final Flake[] debris = new Flake[1600];
    int count;
    final float[] ground;
    private final boolean[] slipping;
    private boolean reverse;
    final float spacing, ceiling;
    private final Random scatter;

    Snow(float w, float h, long seed) {
        width = w;
        height = h;
        random = new Random(seed);
        scatter = new Random(~seed);
        ground = new float[Math.max(3,Math.round(w/4)+1)];
        spacing = w/(ground.length-1);
        slipping = new boolean[ground.length];
        // Leave the clock visible even after snow has covered the top icon row.
        ceiling = h*.72f;
        for (int i=0;i<debris.length;i++) debris[i]=new Flake();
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
        f.speed = .85f*(25 + 34*f.r + 24*random.nextFloat());
        f.phase = random.nextFloat()*6.28f;
    }

    // The same amount of fresh snow adds less height as the layer compacts.
    static float growth(float fresh,float depth,float scale) {
        return .72f*fresh/(1+2*depth/scale);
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
            float breeze = .085f*(float)Math.sin(time*.87f)
                    + .13f*(float)Math.sin(f.phase+time*1.8f);
            float dx = drift + breeze*(1-Math.abs(tilt));
            f.x += Math.min(maxSlope,Math.max(-maxSlope,dx))*dt*f.speed;
            f.y += dt*f.speed;
            if (f.x<0) f.x += width;
            if (f.x>=width) f.x -= width;
            if (land(f)) { spawn(f); continue; }
            for (int k=0; k<surfaceCount(); k++) {
                Cap c = surfaceAt(k);
                if (f.y<c.top-2*c.limit || old>c.top+7*c.step) continue;
                int i = Math.round((f.x-c.left)/c.step);
                if (i<0 || i>=N) continue;
                float y = c.base(i)-c.h[i];
                if (old<=y && f.y>=y) {
                    for (int j=Math.max(0,i-1);j<=Math.min(N-1,i+1);j++)
                        c.h[j]+=growth((i==j?.95f:.42f)*f.r,c.h[j],c.limit);
                    spawn(f);
                    break;
                }
            }
        }
        for (int k=0; k<surfaceCount(); k++) {
            Cap c = surfaceAt(k);
            if (shaken) dislodge(c,Math.min(1,shake*1.6f));
            flow(c,dt);
        }
        advanceDebris(dt);
        settle(dt);
    }

    // Snow breaks loose at a steeper angle than the one at which it comes to rest.
    void settle(float dt) {
        settle(dt,tilt);
    }

    void settle(float dt,float inclination) {
        // Resolve the effective slope along gravity. Multiple short transfers let
        // a moving layer travel across the bank without teleporting to the edge.
        float t=Math.max(-1,Math.min(1,inclination));
        float bias=spacing*t*2.5f;
        int passes=Math.max(1,(int)Math.ceil(dt*480*Math.abs(t)));
        float rate=Math.min(.48f,dt*(7+240*Math.abs(t))/passes);
        float maxMove=(48+2400*Math.abs(t))*dt/passes;
        for (int pass=0;pass<passes;pass++) settlePass(bias,rate,maxMove);
    }

    private void settlePass(float bias,float rate,float maxMove) {
        reverse=!reverse;
        for (int n=1;n<ground.length;n++) {
            int i=reverse ? ground.length-n : n;
            float diff=ground[i-1]-ground[i]+bias;
            float slope=Math.abs(diff)/spacing;
            if (slope>.91f) slipping[i]=true;
            if (!slipping[i]) continue;
            if (slope<=.58f) {
                slipping[i]=false;
                continue;
            }
            float excess=Math.abs(diff)-.55f*spacing;
            int from=diff>0?i-1:i;
            int to=diff>0?i:i-1;
            float move=Math.min(Math.min(maxMove,excess*rate),Math.min(ground[from],ceiling-ground[to]));
            if (move<=0) continue;
            ground[from]-=move;
            ground[to]+=move;
        }
    }

    // Only snow that flows past a lip breaks free under gravity.
    private void flow(Cap c,float dt) {
        float limit=c.limit*(1-.58f*Math.abs(tilt));
        for (int j=1;j<N;j++) {
            int i=tilt>=0 ? N-j : j;
            float slope=c.h[i-1]-c.h[i]+.35f*(c.base(i)-c.base(i-1))+tilt*c.step;
            float flux=Math.copySign(Math.max(0,Math.abs(slope)-.52f*c.step),slope);
            int direction=Math.abs(tilt)>.28f ? (tilt>0?1:-1) : (i<=N/2?-1:1);
            float load=c.h[direction>0?i-1:i];
            flux+=direction*Math.max(0,load-limit)*.8f;
            // Loss of support spreads inward from the failing edge over time.
            int side=i<=N/2?0:1;
            int distance=Math.min(i,N-i);
            if (c.slide[side]>0 && c.slide[side]<.72f-distance*.07f) {
                int uphill=side==0?i:i-1;
                float mobile=Math.max(0,c.h[uphill]-limit*.34f);
                flux+=(side==0?-1:1)*Math.min(4,mobile)*(1-distance*.115f);
            }
            int src=flux>0?i-1:i;
            float move=Math.min(c.h[src],Math.min(38*dt,Math.abs(flux)*Math.min(.4f,dt*8)));
            c.h[src]-=move;
            c.h[src==i?i-1:i]+=move;
        }
        for (int side=0;side<2;side++) {
            int dir=side*2-1, edge=side*(N-1);
            c.slide[side]=Math.max(0,c.slide[side]-dt);
            float support=c.limit*(.70f-.46f*dir*tilt);
            if (c.h[edge]>support && c.slide[side]==0) c.slide[side]=.72f;
            if (c.slide[side]>0) support*=.32f;
            float excess=c.h[edge]-support;
            if (excess<=0) continue;
            float drop=Math.min(42*dt,excess*Math.min(1,dt*12));
            c.h[edge]-=drop;
            c.spill[side]+=drop;
            while (c.spill[side]>=1.35f) {
                c.spill[side]-=1.35f;
                emit(c.left+edge*c.step,c.base(edge)-c.h[edge],
                     dir*(7+scatter.nextFloat()*18),scatter.nextFloat()*14,
                     1.2f+scatter.nextFloat()*1.5f);
            }
        }
    }

    private void dislodge(Cap c,float fraction) {
        c.slide[0]=c.slide[1]=0;
        for (int i=0;i<N;i++) {
            float depth=c.h[i]*fraction;
            c.h[i]-=depth;
            for (float z=.25f;z<depth;z+=2.5f) {
                emit(c.left+i*c.step,c.base(i)-c.h[i]-z,
                        tilt*70+scatter.nextFloat()*200-100,-scatter.nextFloat()*125,
                        .8f+scatter.nextFloat()*1.7f);
            }
        }
    }

    private void emit(float x,float y,float vx,float vy,float r) {
        if (count==debris.length) return;
        Flake f=debris[count++];
        f.x=x; f.y=y; f.vx=vx; f.vy=vy; f.r=r;
    }

    private void advanceDebris(float dt) {
        for (int i=count-1;i>=0;i--) {
            Flake f=debris[i];
            f.vy+=(490-f.vy*.95f)*dt;
            f.vx+=(180*tilt-f.vx*.75f)*dt;
            f.x+=dt*f.vx;
            f.y+=dt*f.vy;
            if (f.x<0 || f.x>width || land(f)) {
                debris[i]=debris[--count];
                debris[count]=f;
            }
        }
    }

    private boolean land(Flake f) {
        if (f.y+f.r<height-ceiling) return false;
        int i=Math.max(0,Math.min(ground.length-1,Math.round(f.x/spacing)));
        if (f.y+f.r<height-ground[i]) return false;
        for (int j=Math.max(0,i-2);j<=Math.min(i+2,ground.length-1);j++) {
            float depth=f.r*(3-Math.abs(i-j))*.56f;
            float cap=ceiling*(.91f+.055f*(float)Math.sin(j*.21f)+.035f*(float)Math.cos(j*.49f));
            ground[j]+=Math.min(Math.max(0,cap-ground[j]),growth(depth,ground[j],ceiling));
        }
        return true;
    }
}

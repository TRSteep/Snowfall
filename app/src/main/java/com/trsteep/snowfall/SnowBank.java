package com.trsteep.snowfall;

import java.util.Random;

/** A one-dimensional granular surface. Each bond carries a layer of moving snow.
 * Heights include moving grains so collisions and greetings see the same surface.
 */
final class SnowBank {
    private static final float STEP=1f/240;
    private static final float GRAVITY=16000; // visual scale, dp/s²
    private final float[] height, strength, kinetic, velocity, travel, grain;
    private final float dx, ceiling;
    private final Random rng;
    // Short-lived powder kicked up by a fracture. The transferred mass is
    // already accounted for in height; these flecks never deposit it twice.
    static final class Powder {
        float x,y,vx,vy,r,life;
    }
    final Powder[] powder=new Powder[96];
    private int cursor;
    private float remainder;
    private boolean reverse;

    SnowBank(float[] height,float spacing,float ceiling,long seed) {
        this.height=height;
        this.dx=spacing;
        this.ceiling=ceiling;
        int n=height.length;
        strength=new float[n];
        kinetic=new float[n];
        velocity=new float[n];
        travel=new float[n];
        grain=new float[n];
        rng=new Random(seed^0x534e4f57L);
        for (int i=0;i<powder.length;i++) powder[i]=new Powder();
        // Adjacent grains form patches with different adhesion and fracture sizes.
        float patch=0;
        for (int i=1;i<n;i++) {
            if (i%5==1) patch=rng.nextFloat();
            strength[i]=.70f+.26f*patch+.08f*rng.nextFloat();
            kinetic[i]=.44f+.22f*patch;
            grain[i]=dx*(.62f+.25f*patch+.12f*rng.nextFloat());
        }
    }

    void advance(float dt,float inclination) {
        float gx=Math.max(-.95f,Math.min(.95f,inclination));
        float gy=(float)Math.sqrt(1-gx*gx);
        remainder+=dt;
        while (remainder>=STEP) {
            remainder-=STEP;
            for (Powder p:powder) {
                if (p.life<=0) continue;
                p.life-=STEP;
                p.vx+=gx*650*STEP;
                p.vy-=gy*650*STEP;
                p.x+=p.vx*STEP;
                p.y+=p.vy*STEP;
                int column=Math.round(p.x/dx);
                if (column<0 || column>=height.length || p.y<height[column]) p.life=0;
            }
            reverse=!reverse;
            for (int k=1;k<height.length;k++) {
                int i=reverse?height.length-k:k;
                step(i,gx,gy);
            }
        }
    }

    private void step(int i,float gx,float gy) {
        float drop=height[i-1]-height[i];
        float length=(float)Math.sqrt(dx*dx+drop*drop);
        // Project gravity onto the local tangent and normal. Static friction and
        // a small cohesive term prevent slow creep below the failure threshold.
        float shear=(gx*dx+gy*drop)/length;
        float normal=Math.max(0,(gy*dx-gx*drop)/length);
        float v=velocity[i];
        if (v==0) {
            if (Math.abs(shear)<=strength[i]*normal+.035f) return;
        }
        float direction=v==0?Math.signum(shear):Math.signum(v);
        int from=direction>0?i-1:i, to=direction>0?i:i-1;
        if (height[from]<=0 || height[to]>=ceiling) {
            velocity[i]=travel[i]=0;
            return;
        }
        float friction=kinetic[i];
        float acceleration=GRAVITY*(direction*shear-friction*normal-.025f);
        float speed=Math.abs(v)+acceleration*STEP;
        if (speed<=0) {
            velocity[i]=travel[i]=0;
            return;
        }
        speed=Math.min(speed,dx/STEP);
        velocity[i]=direction*speed;
        travel[i]+=speed*STEP;
        if (travel[i]<dx) return;
        travel[i]-=dx;

        // Move one discrete clump. Prevent an uphill transfer from creating
        // a reverse avalanche on the next step.
        float amount=Math.min(grain[i]+Math.min(6f,height[from]*.08f),
                Math.min(height[from],ceiling-height[to]));
        // Leave a wedge at the dynamic angle of repose. The tangent subtraction
        // combines the screen's roll and the friction angle of the moving layer.
        float grade=(direction*gx-friction*gy)/Math.max(.1f,gy+direction*gx*friction);
        float head=direction*drop+dx*grade;
        if (head<=.25f) {
            velocity[i]=travel[i]=0;
            return;
        }
        amount=Math.min(amount,head*.62f+Math.abs(gx)*.25f*dx);
        height[from]-=amount;
        height[to]+=amount;
        if (amount>1 && speed>85 && rng.nextFloat()<.028f) {
            Powder p=powder[cursor];
            cursor=(cursor+1)%powder.length;
            p.x=from*dx;
            p.y=height[from]+amount+1;
            p.vx=direction*(20+Math.min(130,speed*.22f));
            p.vy=32+rng.nextFloat()*72;
            p.r=.6f+rng.nextFloat()*1.45f;
            p.life=.14f+rng.nextFloat()*.17f;
        }
        int next=i+(int)direction;
        if (next>0 && next<height.length && direction*velocity[next]<speed*.8f)
            velocity[next]=direction*speed*.8f;
    }
}

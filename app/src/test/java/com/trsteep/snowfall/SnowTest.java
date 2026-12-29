package com.trsteep.snowfall;

import org.junit.Test;
import static org.junit.Assert.*;

public class SnowTest {
    @Test public void bankHoldsBelowStaticFriction() {
        Snow s=new Snow(400,840,4);
        java.util.Arrays.fill(s.ground,80f);
        float[] initial=s.ground.clone();
        for(int i=0;i<600;i++) s.settle(1/60f,.5f);
        assertArrayEquals(initial,s.ground,0);
    }
    @Test public void breakawayIsLocalAndComesToRestOnATilt() {
        Snow s=new Snow(400,840,4);
        java.util.Arrays.fill(s.ground,60f);
        for(int i=0;i<6;i++) s.settle(1/60f,.65f);
        int moved=0;
        for(float h:s.ground) if(h!=60f) moved++;
        assertTrue(moved>0 && moved<s.ground.length);
        for(int i=0;i<1200;i++) s.settle(1/60f,.65f);
        float[] resting=s.ground.clone();
        for(int i=0;i<300;i++) s.settle(1/60f,.65f);
        assertArrayEquals(resting,s.ground,0);
    }
    @Test public void bankTimeStepIsIndependentOfRefreshRate() {
        Snow a=new Snow(400,840,8),b=new Snow(400,840,8);
        java.util.Arrays.fill(a.ground,60f);
        java.util.Arrays.fill(b.ground,60f);
        for(int i=0;i<60;i++) a.settle(1/30f,.82f);
        for(int i=0;i<240;i++) b.settle(1/120f,.82f);
        assertArrayEquals(a.ground,b.ground,.001f);
    }
    @Test public void bankMovesBothWaysWithoutLosingSnow() {
        Snow s=new Snow(400,840,4);
        java.util.Arrays.fill(s.ground,60f);
        for(int direction:new int[]{1,-1}) {
            for(int frame=0;frame<180;frame++) s.settle(1/60f,.8f*direction);
            double total=0,moment=0;
            for(int i=0;i<s.ground.length;i++) {
                float depth=s.ground[i];
                assertTrue(depth>=0 && depth<=s.ceiling);
                total+=depth;
                moment+=depth*(i*s.spacing-200);
            }
            assertEquals(60*s.ground.length,total,.05);
            assertTrue(direction*moment/total>25);
        }
    }
    @Test public void nearFullBankCannotOverflowOrGoNegative() {
        Snow s=new Snow(400,840,4);
        java.util.Arrays.fill(s.ground,s.ceiling-2);
        for(int i=0;i<180;i++) s.settle(1/30f,1);
        double sum=0;
        for(float v:s.ground) {
            assertTrue(v>=0 && v<=s.ceiling);
            sum+=v;
        }
        assertEquals((s.ceiling-2)*s.ground.length,sum,.25);
    }
    @Test public void onlyChangedDigitsDropTheirSnow() {
        Snow s=new Snow(400,840,4);
        java.util.ArrayList<Snow.Cap> old=new java.util.ArrayList<>(),next=new java.util.ArrayList<>();
        for(int i=0;i<3;i++) {
            Snow.Cap c=new Snow.Cap(80+50*i,100,32);
            java.util.Arrays.fill(c.h,5f);
            old.add(c);
            next.add(new Snow.Cap(80+50*i,100,32));
        }
        s.replaceDigits("719",old);
        s.replaceDigits("720",next);
        assertEquals(5,next.get(0).peak(),0);
        assertEquals(0,next.get(1).peak(),0);
        assertEquals(0,next.get(2).peak(),0);
        assertTrue(s.caps.isEmpty());
        assertTrue(s.count>0);
        for(int i=0;i<s.count;i++) assertTrue(s.debris[i].x>100 && s.debris[i].vy>=0);
    }
    @Test public void shallowDriftRemainsStill() {
        Snow s=new Snow(400,840,4);
        for(int i=0;i<s.ground.length;i++) s.ground[i]=30+Math.abs(i-50)*2;
        float[] before=s.ground.clone();
        for(int i=0;i<600;i++) s.settle(1/60f);
        assertArrayEquals(before,s.ground,0f);
    }
    @Test public void steepBankSlumpsWithoutBecomingFlat() {
        Snow s=new Snow(400,840,4);
        s.ground[50]=60;
        for(int i=0;i<300;i++) s.settle(1/60f);
        float sum=0;
        for(float v:s.ground) sum+=v;
        assertEquals(60,sum,.001);
        assertTrue(s.ground[49]>0 && s.ground[51]>0 && s.ground[50]>8);
        float[] resting=s.ground.clone();
        for(int i=0;i<300;i++) s.settle(1/60f);
        assertArrayEquals(resting,s.ground,0f);
    }
    @Test public void greetingsTrackEachRowsDepthWithoutATimer() {
        Snow s=new Snow(400,840,4);
        Greetings g=new Greetings();
        s.caps.add(new Snow.Cap(60,530,52));
        s.caps.add(new Snow.Cap(60,700,52));
        s.caps.add(new Snow.Cap(230,700,52));
        int[] depths={0,88,101,114,140,258,284,310,400};
        for (int depth:depths) {
            java.util.Arrays.fill(s.ground,depth);
            for(int frame=0;frame<300;frame++) g.update(s);
            assertEquals(Math.min(1,Math.max(0,(depth-88)/52f)),g.first.progress,.001);
            assertEquals(Math.min(1,Math.max(0,(depth-258)/52f)),g.second.progress,.001);
        }
    }
    @Test public void unevenCoverageIsAveragedWithinTheRow() {
        Snow s=new Snow(400,840,4);
        Greetings g=new Greetings();
        s.caps.add(new Snow.Cap(60,700,52));
        s.caps.add(new Snow.Cap(240,700,52));
        java.util.Arrays.fill(s.ground,0,40,150);
        g.update(s);
        assertEquals(.5f,g.first.progress,.001);
        assertEquals(0,g.second.progress,0);
        s.caps.clear();
        g.update(s);
        assertEquals(0,g.first.progress,0);
    }
    @Test public void deeperSnowCompactsMore() {
        float fresh=Snow.growth(1,0,100);
        float mid=Snow.growth(1,50,100);
        float deep=Snow.growth(1,100,100);
        assertTrue(1>fresh && fresh>mid && mid>deep && deep>0);
    }
    @Test public void driftRisesPastTopIconRow() {
        Snow s=new Snow(390,840,9);
        for(int row=0;row<4;row++) for(int col=0;col<4;col++)
            s.caps.add(new Snow.Cap(60+90*col,350+115*row,54));
        for(int i=0;i<30*1200;i++) s.update(1/30f,0,0);
        for(float depth:s.ground) assertTrue(depth>840-350 && depth<=s.ceiling);
    }
    @Test public void diagonalLimit() {
        assertEquals(390f,Snow.slope(2,390,840)*840,.01);
        assertEquals(-390f,Snow.slope(-2,390,840)*840,.01);
    }
    @Test public void accumulationAndCollapse() {
        Snow s=new Snow(390,840,1);
        Snow.Cap c=new Snow.Cap(180,450,54);
        s.caps.add(c);
        java.util.Arrays.fill(c.h,19);
        s.update(.016f,0,0);
        assertTrue(c.h[0]<19 && c.h[0]>17);
        assertTrue(c.h[7]>17);
        for(int i=0;i<15;i++) s.update(.016f,0,0);
        assertTrue(s.count>0 && c.peak()>12);
        assertTrue(s.debris[0].vy>30);
    }
    @Test public void naturalSnowfallTriggersRepeatedSlides() {
        Snow s=new Snow(390,840,11);
        Snow.Cap c=new Snow.Cap(190,320,54);
        s.caps.add(c);
        int slides=0;
        for(int i=0;i<14400;i++) {
            boolean resting=c.slide[0]==0;
            s.update(1/60f,0,0);
            if(resting && c.slide[0]>0) slides++;
            for(float depth:c.h) assertTrue(depth>=0 && depth<2*c.limit);
        }
        assertTrue(slides>=2);
    }
    @Test public void shakeClearsCap() {
        Snow s=new Snow(390,840,2);
        Snow.Cap c=new Snow.Cap(180,450,54);
        s.caps.add(c);
        java.util.Arrays.fill(c.h,5f);
        Snow control=new Snow(390,840,2);
        control.caps.add(new Snow.Cap(180,450,54));
        java.util.Arrays.fill(control.caps.get(0).h,5f);
        control.update(.016f,0,0);
        s.update(.016f,0,1);
        for(int i=0;i<s.flakes.length;i++) {
            assertEquals(control.flakes[i].x,s.flakes[i].x,0);
            assertEquals(control.flakes[i].y,s.flakes[i].y,0);
        }
        assertEquals(0,c.peak(),.001);
        assertTrue(s.count>=Snow.N);
    }
    @Test public void groundFillsAcrossWidth() {
        Snow s=new Snow(390,840,1);
        for(int i=0;i<1800;i++) s.update(1/60f,0,0);
        for(float depth:s.ground) assertTrue(depth>0 && depth<=s.ceiling);
    }
    @Test public void shakenSnowLands() {
        Snow s=new Snow(390,840,4);
        Snow.Cap c=new Snow.Cap(180,700,54);
        s.caps.add(c);
        java.util.Arrays.fill(c.h,7);
        for(Snow.Flake f:s.flakes) f.y=0;
        s.update(.016f,0,1);
        for(int i=0;i<100;i++) s.update(.016f,0,0);
        assertEquals(0,s.count);
        float total=0;
        for(float depth:s.ground) total+=depth;
        assertTrue(total>0);
    }
    @Test public void slideFollowsTilt() {
        for(int sign:new int[]{-1,1}) {
            Snow s=new Snow(390,840,3);
            Snow.Cap c=new Snow.Cap(180,450,54);
            s.caps.add(c);
            java.util.Arrays.fill(c.h,15f);
            for(int i=0;i<30;i++) s.update(.016f,sign,0);
            assertTrue(s.count>0 && s.debris[0].vx*sign>0);
        }
    }
}

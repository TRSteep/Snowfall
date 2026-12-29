package com.trsteep.snowfall;

import org.junit.Test;
import static org.junit.Assert.*;

public class SnowTest {
    @Test public void diagonalLimit() {
        assertEquals(390f,Snow.slope(2,390,840)*840,.01);
        assertEquals(-390f,Snow.slope(-2,390,840)*840,.01);
    }
    @Test public void accumulationAndCollapse() {
        Snow s=new Snow(390,840,1);
        Snow.Cap c=new Snow.Cap(180,450,54);
        s.caps.add(c);
        boolean grew=false;
        for(int i=0;i<3600;i++) {
            s.update(1/60f,0,0);
            if(c.peak()>10) grew=true;
            if(grew && c.peak()<8) return;
        }
        fail("No avalanche");
    }
    @Test public void shakeClearsCap() {
        Snow s=new Snow(390,840,2);
        Snow.Cap c=new Snow.Cap(180,450,54);
        s.caps.add(c);
        java.util.Arrays.fill(c.h,5f);
        s.update(.016f,0,1);
        assertEquals(0,c.peak(),.001);
        assertTrue(s.flakes[0].loose);
    }
    @Test public void slideFollowsTilt() {
        for(int sign:new int[]{-1,1}) {
            Snow s=new Snow(390,840,3);
            Snow.Cap c=new Snow.Cap(180,450,54);
            s.caps.add(c);
            java.util.Arrays.fill(c.h,11f);
            for(int i=0;i<30;i++) s.update(.016f,sign,0);
            assertTrue(s.flakes[0].loose && s.flakes[0].vx*sign>0);
        }
    }
}

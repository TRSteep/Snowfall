package com.trsteep.snowfall;

import org.junit.Test;
import static org.junit.Assert.*;

public class LiveSnowTest {
    private void check(float x,float y,int rotation,float expectedX,float expectedY) {
        LiveSnow snow=new LiveSnow(360,800);
        snow.acceleration(x,y,rotation);
        assertEquals(expectedX,snow.downX,.001f);
        assertEquals(expectedY,snow.downY,.001f);
        LiveSnow.Flake f=snow.flakes[0];
        f.x=180;
        f.y=400;
        snow.step(.04f);
        assertEquals(.04f*f.speed,(f.x-180)*expectedX+(f.y-400)*expectedY,.001f);
    }

    @Test public void lockedPortrait() {
        check(0,9,0,0,1);
        check(9,0,0,-1,0);
        check(0,-9,0,0,-1);
        check(-9,0,0,1,0);
        check(8,6,0,-.8f,.6f);
    }

    @Test public void rotatedDisplay() {
        check(9,0,1,0,1);
        check(0,-9,2,0,1);
        check(-9,0,3,0,1);
    }

    @Test public void reverseAndRecycleWithoutSettling() {
        LiveSnow snow=new LiveSnow(360,800);
        snow.acceleration(0,9,0);
        for (int i=0;i<30;i++) snow.acceleration(0,-9,0);
        for (int i=0;i<30;i++) snow.acceleration(0,0,0);
        assertEquals(-1,snow.downY,.001f);
        LiveSnow.Flake f=snow.flakes[0];
        f.y=-f.r;
        snow.step(.04f);
        assertTrue(f.y>790);
        for (int i=0;i<1000;i++) snow.step(.04f);
        for (LiveSnow.Flake flake:snow.flakes) {
            assertTrue(flake.x>=-flake.r && flake.x<=360+flake.r);
            assertTrue(flake.y>=-flake.r && flake.y<=800+flake.r);
        }
    }
}

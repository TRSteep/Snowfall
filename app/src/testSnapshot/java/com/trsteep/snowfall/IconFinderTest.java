package com.trsteep.snowfall;

import org.junit.Test;
import static org.junit.Assert.*;

public class IconFinderTest {
    @Test public void detectsFoldersByTilePitchEvenOnMatchingWallpaper() {
        int w=480,h=600;
        int[] pixels=new int[w*h];
        for (int row=0;row<2;row++) for (int col=0;col<4;col++) {
            int count=col==1?2:9;
            for (int k=0;k<count;k++) {
                int x=70+112*col+(k%3-1)*18;
                int y=180+114*row+(k/3-1)*18;
                for (int j=-7;j<=7;j++) for (int i=-7;i<=7;i++)
                    pixels[(y+j)*w+x+i]=0xff00aaff;
            }
        }
        java.util.List<IconFinder.Circle> icons=IconFinder.find(pixels,w,h);
        assertEquals(8,icons.size());
        for (IconFinder.Circle c:icons) {
            assertTrue(c.square);
            assertEquals(37,c.r,2);
            assertEquals(0,Math.IEEEremainder(c.x-70,112),3);
            assertEquals(0,Math.IEEEremainder(c.y-180,114),3);
        }
    }

    @Test public void snowRestsOnFlatTopAndCurvedShoulders() {
        Snow.Cap cap=new Snow.Cap(50,100,60);
        cap.outline(true);
        assertEquals(100,cap.base(4),.001);
        assertEquals(100,cap.base(10),.001);
        assertEquals(cap.base(0),cap.base(Snow.N-1),.001);
        assertTrue(cap.base(0)>100);
    }
    @Test public void preferOuterRimToHighContrastInnerLogo() {
        int[] pixels=new int[200*400];
        for (int y=0;y<400;y++) for (int x=0;x<200;x++) {
            int d=(x-100)*(x-100)+(y-200)*(y-200);
            pixels[y*200+x]=d<=17*17?0xffeeeeee:d<=30*30?0xff555555:0xff000000;
        }
        java.util.List<IconFinder.Circle> icons=IconFinder.find(pixels,200,400);
        assertEquals(1,icons.size());
        assertEquals(30,icons.get(0).r,3);
    }
    @Test public void detectsRoundedSquare() {
        int[] pixels=new int[200*400];
        for (int y=165;y<235;y++) for (int x=65;x<135;x++) {
            int a=Math.max(0,Math.abs(x-100)-18),b=Math.max(0,Math.abs(y-200)-18);
            if (a*a+b*b<=144) pixels[y*200+x]=0xffffffff;
        }
        java.util.List<IconFinder.Circle> icons=IconFinder.find(pixels,200,400);
        assertEquals(1,icons.size());
        assertEquals(30,icons.get(0).r,3);
    }
    @Test public void findCircleOnceAndIgnoreStraightEdge() {
        int[] pixels=new int[240*410];
        for (int y=0;y<410;y++)
            for (int x=0;x<240;x++)
                if ((x-122)*(x-122)+(y-185)*(y-185)<=30*30 || y>330)
                    pixels[y*240+x]=0xffffffff;
        java.util.List<IconFinder.Circle> icons=IconFinder.find(pixels,240,410);
        assertEquals(1,icons.size());
        assertEquals(122,icons.get(0).x,3);
        assertFalse(icons.get(0).square);
        assertEquals(185,icons.get(0).y,3);
        assertEquals(30,icons.get(0).r,3);
    }
}

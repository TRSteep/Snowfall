package com.trsteep.snowfall;

import org.junit.Test;
import static org.junit.Assert.*;

public class IconFinderTest {
    @Test public void findCircleOnceAndIgnoreStraightEdge() {
        int[] pixels=new int[240*410];
        for (int y=0;y<410;y++)
            for (int x=0;x<240;x++)
                if ((x-122)*(x-122)+(y-185)*(y-185)<=30*30 || y>330)
                    pixels[y*240+x]=0xffffffff;
        java.util.List<IconFinder.Circle> icons=IconFinder.find(pixels,240,410);
        assertEquals(1,icons.size());
        assertEquals(122,icons.get(0).x,3);
        assertEquals(185,icons.get(0).y,3);
        assertEquals(30,icons.get(0).r,3);
    }
}

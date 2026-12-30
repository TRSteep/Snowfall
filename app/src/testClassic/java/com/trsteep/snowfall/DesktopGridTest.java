package com.trsteep.snowfall;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DesktopGridTest {
    @Test public void randomLayoutAllowsEmptyUpperRowsAndNoDuplicates() {
        List<Integer> apps=new ArrayList<>();
        for(int i=0;i<40;i++) apps.add(i);
        Random rng=new Random(4);
        DesktopGrid<Integer> grid=new DesktopGrid<>();
        boolean emptyTop=false,fullTop=false;
        for(int run=0;run<100;run++) {
            grid.shuffle(apps,rng);
            int top=0;
            Set<Integer> seen=new HashSet<>();
            for(int i=0;i<16;i++) {
                List<Integer> cell=grid.cells.get(i);
                if(i>=8) assertFalse(cell.isEmpty());
                else if (!cell.isEmpty()) top++;
                for(int item:cell) assertTrue(seen.add(item));
            }
            emptyTop|=top==0;
            fullTop|=top==8;
        }
        assertTrue(emptyTop && fullTop);
    }

    @Test public void fewAppsUseLowerRowsOnly() {
        DesktopGrid<String> grid=new DesktopGrid<>();
        grid.shuffle(Arrays.asList("A","B","C"),new Random(9));
        for(int i=0;i<8;i++) assertTrue(grid.cells.get(i).isEmpty());
        assertEquals(3,grid.cells.stream().mapToInt(List::size).sum());
    }

    @Test public void dragAndSelectionMoveShortcutsAndFolders() {
        DesktopGrid<String> grid=new DesktopGrid<>();
        grid.choose(1,"One");
        grid.choose(3,"Two");
        grid.move(1,3);
        assertEquals("One",grid.cells.get(3).get(0));
        assertEquals("Two",grid.cells.get(1).get(0));
        grid.choose(6,"One");
        assertTrue(grid.cells.get(3).isEmpty());
        grid.cells.get(6).add("Three");
        grid.move(6,12);
        assertEquals(Arrays.asList("One","Three"),grid.cells.get(12));
        grid.choose(7,"Three");
        assertEquals(Collections.singletonList("One"),grid.cells.get(12));
        assertEquals(Collections.singletonList("Three"),grid.cells.get(7));
    }
}

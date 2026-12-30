package com.trsteep.snowfall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class DesktopGrid<T> {
    static final int COUNT=16;
    final ArrayList<List<T>> cells=new ArrayList<>(COUNT);

    DesktopGrid() {
        for (int i=0;i<COUNT;i++) cells.add(new ArrayList<>());
    }

    void shuffle(List<T> available,Random random) {
        for (List<T> cell:cells) cell.clear();
        ArrayList<T> pool=new ArrayList<>(available);
        Collections.shuffle(pool,random);
        ArrayList<Integer> positions=new ArrayList<>();
        for (int i=8;i<COUNT;i++) positions.add(i);
        Collections.shuffle(positions,random);
        ArrayList<Integer> upper=new ArrayList<>();
        for (int i=0;i<8;i++) upper.add(i);
        Collections.shuffle(upper,random);
        positions.addAll(upper.subList(0,random.nextInt(9)));
        int count=Math.min(positions.size(),pool.size());
        for (int i=0;i<count;i++) cells.get(positions.get(i)).add(pool.get(i));

        // Extra applications can form up to two folders anywhere in the grid.
        Collections.shuffle(positions,random);
        int offset=count;
        for (int i=0;i<2 && offset<pool.size();i++) {
            List<T> folder=cells.get(positions.get(i));
            int extra=Math.min(pool.size()-offset,1+random.nextInt(3));
            folder.addAll(pool.subList(offset,offset+extra));
            offset+=extra;
        }
    }

    void move(int from,int to) {
        if (from!=to) Collections.swap(cells,from,to);
    }

    void choose(int to,T entry) {
        // Selecting a visible shortcut swaps positions. A folder member can
        // also be brought out to the desktop without creating duplicates.
        for (int i=0;i<COUNT;i++) {
            List<T> cell=cells.get(i);
            if (!cell.contains(entry)) continue;
            if (cell.size()==1) {
                move(i,to);
                return;
            }
            cell.remove(entry);
            break;
        }
        cells.get(to).clear();
        cells.get(to).add(entry);
    }
}

package com.trsteep.snowfall;

import java.util.ArrayList;
import java.util.Comparator;

// Compare pixels on both sides of a circular or rounded-square launcher outline.
final class IconFinder {
    static class Circle {
        final int x,y,r,score;
        Circle(int x,int y,int r,int score) {
            this.x=x; this.y=y; this.r=r; this.score=score;
        }
    }

    private static int contrast(int a,int b) {
        return Math.abs((a&255)-(b&255)) + Math.abs(((a>>8)&255)-((b>>8)&255))
                + Math.abs(((a>>16)&255)-((b>>16)&255));
    }

    static ArrayList<Circle> find(int[] pixels,int width,int height) {
        ArrayList<Circle> candidates=new ArrayList<>();
        int n=32;
        int[] inside=new int[n],outside=new int[n];
        for (int shape=0;shape<2;shape++) for (int r=17;r<=37;r+=2) {
            for (int k=0;k<n;k++) {
                double angle=k*2*Math.PI/n;
                double x=Math.cos(angle),y=Math.sin(angle);
                if (shape==1) {
                    double scale=Math.pow(x*x*x*x+y*y*y*y,-.25);
                    x*=scale;
                    y*=scale;
                }
                inside[k]=(int)Math.round(x*(r-3))+width*(int)Math.round(y*(r-3));
                outside[k]=(int)Math.round(x*(r+3))+width*(int)Math.round(y*(r+3));
            }
            for (int y=r+30;y<height-r-15;y+=2) {
                for (int x=r+3;x<width-r-3;x+=2) {
                    int center=y*width+x,score=0,hits=0;
                    for (int k=0;k<n;k++) {
                        int value=contrast(pixels[center+inside[k]],pixels[center+outside[k]]);
                        if (value>=105) hits++;
                        score+=Math.min(360,value);
                        if (k-hits>=6) break;
                    }
                    if (hits>=26 && score>5300) candidates.add(new Circle(x,y,r,score));
                }
            }
        }
        // A logo inside an icon may have higher contrast than its outer rim.
        candidates.sort(Comparator.comparingInt((Circle c)->c.score*c.r).reversed());
        ArrayList<Circle> found=new ArrayList<>();
        next: for (Circle c:candidates) {
            for (Circle prior:found) {
                int dx=c.x-prior.x,dy=c.y-prior.y,r=c.r+prior.r;
                if (dx*dx+dy*dy<r*r) continue next;
            }
            found.add(c);
            if (found.size()==60) break;
        }
        return found;
    }
}

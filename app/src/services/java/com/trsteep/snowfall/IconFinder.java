package com.trsteep.snowfall;

import java.util.ArrayList;
import java.util.Comparator;

// Compare pixels on both sides of a circular or rounded-square launcher outline.
final class IconFinder {
    static class Circle {
        final int x,y,r,score;
        final boolean square;
        Circle(int x,int y,int r,int score,boolean square) {
            this.x=x; this.y=y; this.r=r; this.score=score;
            this.square=square;
        }
    }

    private static int contrast(int a,int b) {
        return Math.abs((a&255)-(b&255)) + Math.abs(((a>>8)&255)-((b>>8)&255))
                + Math.abs(((a>>16)&255)-((b>>16)&255));
    }

    // A folder has a nearly uniform backing between the tiles, even when
    // the wallpaper and the backing are too similar to separate at the rim.
    private static int folderScore(int[] p,int w,int center,int pitch) {
        int gap=(pitch+1)/2;
        int bg=p[center-gap-gap*w];
        int first=center-pitch*(w+1);
        if (contrast(bg,p[first])<34 && contrast(bg,p[first+pitch/4])<34
                && contrast(bg,p[first-pitch/4])<34) return 0;
        int delta=0;
        for (int j=-1;j<=1;j++) {
            int line=center+j*pitch*w;
            for (int i=-1;i<=1;i++) {
                int tile=line+i*pitch;
                int a=contrast(bg,p[tile-gap]);
                int b=contrast(bg,p[tile-gap*w]);
                if (a>95 || b>95) return 0;
                delta+=a+b;
            }
        }
        int rim=Math.round(pitch*1.77f);
        for (int k=-pitch;k<=pitch;k+=pitch) {
            int d=contrast(bg,p[center+k-rim*w])+contrast(bg,p[center+k+rim*w])
                +contrast(bg,p[center+k*w-rim])+contrast(bg,p[center+k*w+rim]);
            if (d>220) return 0;
            delta+=d;
        }
        int inset=Math.round(.29f*pitch),score=0,hits=0;
        for (int j=-1;j<=1;j++) for (int i=-1;i<=1;i++) {
            int c=center+j*pitch*w+i*pitch;
            int sum=0;
            for (int v=-1;v<=1;v++) for (int u=-1;u<=1;u++)
                sum+=Math.min(240,contrast(bg,p[c+inset*(u+v*w)]));
            if (sum>470) {
                hits++;
                score+=sum;
            } else if (j==-1 && i<=0 && sum<230) return 0;
        }
        return hits>=2 ? score-delta*2 : 0;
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
                    if (hits>=26 && score>5300) candidates.add(new Circle(x,y,r,score,shape==1));
                }
            }
        }
        ArrayList<Circle> folders=new ArrayList<>();
        int best=0;
        for (int pitch=10;pitch<=22;pitch++) {
            int r=Math.round(pitch*2.03f);
            ArrayList<Circle> matches=new ArrayList<>();
            for (int y=r+24;y<height-r-16;y++) for (int x=r;x<width-r;x++) {
                int score=folderScore(pixels,width,y*width+x,pitch);
                if (score>700) matches.add(new Circle(x,y,r,score,true));
            }
            matches.sort(Comparator.comparingInt((Circle c)->c.score).reversed());
            ArrayList<Circle> distinct=unique(matches);
            int quality=0;
            for (Circle c:distinct) quality+=Math.max(0,c.score-6000);
            if (quality>best) { best=quality; folders=distinct; }
        }
        // A logo inside an icon may have higher contrast than its outer rim.
        candidates.sort(Comparator.comparingInt((Circle c)->c.score*c.r).reversed());
        // A shared tile pitch and aligned neighbours distinguish folders with
        // only two thumbnails from clusters of text on a widget.
        ArrayList<Circle> confirmed=new ArrayList<>();
        for (Circle c:folders) {
            if (c.score<1700) continue;
            if (c.score>=9000) {
                confirmed.add(c);
                continue;
            }
            for (Circle anchor:folders) {
                if (anchor.score<6500) continue;
                int dx=Math.abs(c.x-anchor.x),dy=Math.abs(c.y-anchor.y);
                int distance=Math.max(dx,dy);
                if (Math.min(dx,dy)<c.r*.25f && distance>c.r*2.15f && distance<c.r*3.65f) {
                    confirmed.add(c);
                    break;
                }
            }
        }
        if (confirmed.size()>=3) {
            int radius=confirmed.get(0).r;
            for (Circle c:candidates) {
                if (Math.abs(c.r-radius)<=radius*.16f && c.score>6800) confirmed.add(c);
            }
            return unique(confirmed);
        }
        return unique(candidates);
    }

    private static ArrayList<Circle> unique(ArrayList<Circle> candidates) {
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

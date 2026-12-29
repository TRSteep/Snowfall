package com.trsteep.snowfall;

final class Greetings {
    static final class Row {
        float center,top,bottom,progress;
        boolean full;

        void locate(Snow snow,float before) {
            Snow.Cap lowest=null;
            for (int i=0;i<snow.caps.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                if (c.centerY()<before && (lowest==null || c.centerY()>lowest.centerY()))
                    lowest=c;
            }
            if (lowest==null) {
                center=top=bottom=progress=0;
                full=false;
                return;
            }
            if (Math.abs(center-lowest.centerY())>lowest.size()*.5f) progress=0;
            center=lowest.centerY();
            top=lowest.top;
            bottom=lowest.top+lowest.size();
            full=true;
            for (int i=0;i<snow.caps.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                if (center-c.centerY()>lowest.size()*.55f || c.centerY()>=before) continue;
                top=Math.min(top,c.top);
                bottom=Math.max(bottom,c.top+c.size());
                // Check the local snow line on both sides, not the highest drift on screen.
                int a=Math.max(0,Math.round(c.left/snow.spacing));
                int b=Math.min(snow.ground.length-1,Math.round((c.left+(Snow.N-1)*c.step)/snow.spacing));
                for (int j=a;j<=b;j++)
                    if (snow.height-snow.ground[j]>c.top) full=false;
            }
        }
    }

    final Row first=new Row(),second=new Row();
    void update(Snow snow,float dt) {
        first.locate(snow,Float.POSITIVE_INFINITY);
        second.locate(snow,first.center-(first.bottom-first.center)*1.1f);
        if (first.full || first.progress>0)
            first.progress=Math.min(1,first.progress+dt/5f);
        if (first.progress>=1 && (second.full || second.progress>0))
            second.progress=Math.min(1,second.progress+dt/5f);
    }
}

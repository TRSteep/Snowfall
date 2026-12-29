package com.trsteep.snowfall;

final class Greetings {
    static final class Row {
        float center,top,bottom,progress;

        void locate(Snow snow,float before) {
            Snow.Cap lowest=null;
            for (int i=0;i<snow.caps.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                if (c.centerY()<before && (lowest==null || c.centerY()>lowest.centerY()))
                    lowest=c;
            }
            if (lowest==null) {
                center=top=bottom=progress=0;
                return;
            }
            center=lowest.centerY();
            top=lowest.top;
            bottom=lowest.top+lowest.size();
            float coverage=0;
            int samples=0;
            for (int i=0;i<snow.caps.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                if (center-c.centerY()>lowest.size()*.55f || c.centerY()>=before) continue;
                top=Math.min(top,c.top);
                bottom=Math.max(bottom,c.top+c.size());
                // Average the covered fraction across the icon footprints in this row.
                int a=Math.max(0,Math.round(c.left/snow.spacing));
                int b=Math.min(snow.ground.length-1,Math.round((c.left+(Snow.N-1)*c.step)/snow.spacing));
                float base=c.top+c.size();
                for (int j=a;j<=b;j++) {
                    float surface=snow.height-snow.ground[j];
                    coverage+=Math.max(0,Math.min(1,(base-surface)/c.size()));
                    samples++;
                }
            }
            progress=samples==0?0:coverage/samples;
        }
    }

    final Row first=new Row(),second=new Row();
    void update(Snow snow) {
        first.locate(snow,Float.POSITIVE_INFINITY);
        second.locate(snow,first.center-(first.bottom-first.center)*1.1f);
    }
}

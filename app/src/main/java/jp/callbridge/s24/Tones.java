package jp.callbridge.s24;

/** Reads a 13-step Android tonal palette (tones 100 … 0) at any tone by linear interpolation. */
final class Tones {
    static final int[] STEPS={100,99,95,90,80,70,60,50,40,30,20,10,0};
    private Tones(){}
    static int at(int[] palette,double tone){
        if(palette.length!=STEPS.length)throw new IllegalArgumentException("A palette has 13 tones");
        if(tone>=STEPS[0])return palette[0]|0xff000000;
        for(int i=1;i<STEPS.length;i++){
            if(tone>=STEPS[i])return mix(palette[i-1],palette[i],(STEPS[i-1]-tone)/(STEPS[i-1]-STEPS[i]));
        }
        return palette[STEPS.length-1]|0xff000000;
    }
    /** Blends two colours channel by channel; t=0 gives a, t=1 gives b. The result is opaque. */
    static int mix(int a,int b,double t){
        int out=0xff000000;
        for(int shift=0;shift<24;shift+=8){
            int x=(a>>shift)&0xff, y=(b>>shift)&0xff;
            out|=((int)Math.round(x+(y-x)*t)&0xff)<<shift;
        }
        return out;
    }
}

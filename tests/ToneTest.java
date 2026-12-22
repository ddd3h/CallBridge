package jp.callbridge.s24;

public final class ToneTest {
    private static int count;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);count++;}
    public static void main(String[] args){
        int[] gray=new int[13];
        for(int i=0;i<13;i++){int v=(int)Math.round(Tones.STEPS[i]*2.55);gray[i]=0xff000000|v<<16|v<<8|v;}
        for(int i=0;i<13;i++)check(Tones.at(gray,Tones.STEPS[i])==gray[i],"exact tone "+Tones.STEPS[i]);
        // Tone 98 lies a quarter of the way from tone 99 to tone 95.
        check(Tones.at(gray,98)==Tones.mix(gray[1],gray[2],.25),"tone 98");
        check(Tones.at(gray,94)==Tones.mix(gray[2],gray[3],.2),"tone 94");
        check(Tones.at(gray,6)==Tones.mix(gray[11],gray[12],.4),"tone 6");
        check(Tones.at(gray,17)==Tones.mix(gray[10],gray[11],.3),"tone 17");
        check(Tones.at(gray,120)==gray[0],"clamp high");
        check(Tones.at(gray,-5)==gray[12],"clamp low");
        check(Tones.mix(0xff000000,0xffffffff,.5)==0xff808080,"midpoint rounds half up");
        check(Tones.mix(0xff102030,0xff102030,.7)==0xff102030,"same colour");
        check(Tones.mix(0xff112233,0xffaabbcc,0)==0xff112233,"t=0");
        check(Tones.mix(0xff112233,0xffaabbcc,1)==0xffaabbcc,"t=1");
        check((Tones.mix(0x00000000,0x00ffffff,1)>>>24)==0xff,"result is opaque");
        try{Tones.at(new int[3],50);throw new AssertionError("short palette accepted");}
        catch(IllegalArgumentException expected){count++;}
        System.out.println("Passed "+count+" tone cases");
    }
}

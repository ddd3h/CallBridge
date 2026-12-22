package jp.callbridge.s24;

import java.util.Arrays;

public final class PhotoTest {
    // Values of android.graphics.drawable.Icon.TYPE_*; 0 stands for a missing icon.
    private static final int NONE=0, BITMAP=1, RESOURCE=2, DATA=3, URI=4, ADAPTIVE_BITMAP=5, URI_ADAPTIVE=6;
    private static int count;
    private static void check(String what,Object want,Object actual){
        if(!want.equals(actual))throw new AssertionError(what+": want "+want+", got "+actual);
        count++;
    }
    public static void main(String[] args){
        // The caller's own picture wins over the large icon.
        check("person first",PhotoPolicy.Source.PERSON,PhotoPolicy.select(BITMAP,BITMAP));
        for(int type:new int[]{BITMAP,DATA,ADAPTIVE_BITMAP}){
            check("person "+type,PhotoPolicy.Source.PERSON,PhotoPolicy.select(type,NONE));
            check("large icon "+type,PhotoPolicy.Source.LARGE_ICON,PhotoPolicy.select(NONE,type));
        }
        // An app resource is a logo or placeholder, never a profile picture.
        check("resource person falls back",PhotoPolicy.Source.LARGE_ICON,PhotoPolicy.select(RESOURCE,BITMAP));
        for(int type:new int[]{RESOURCE,URI,URI_ADAPTIVE,99}){
            check("unsupported person "+type,PhotoPolicy.Source.UNSUPPORTED,PhotoPolicy.select(type,NONE));
            check("unsupported large icon "+type,PhotoPolicy.Source.UNSUPPORTED,PhotoPolicy.select(NONE,type));
        }
        check("no picture",PhotoPolicy.Source.NONE,PhotoPolicy.select(NONE,NONE));

        // A photo identifies the caller, so it never shows where the name setting hides them.
        for(int flags=0;flags<16;flags++){
            boolean photo=(flags&1)!=0, name=(flags&2)!=0, locked=(flags&4)!=0, lockName=(flags&8)!=0;
            boolean want=flags==3 || flags==11 || flags==15;
            check("show "+flags,want,PhotoPolicy.show(photo,name,locked,lockName));
        }

        // The centre square, so the picture is never stretched.
        check("square",Arrays.asList(0,0,100),box(100,100));
        check("wide",Arrays.asList(50,0,100),box(200,100));
        check("tall",Arrays.asList(0,50,100),box(100,200));
        check("odd",Arrays.asList(1,0,2),box(5,2));
        check("one pixel",Arrays.asList(0,0,1),box(1,1));
        for(int[] bad:new int[][]{{0,10},{10,0},{-1,-1}})
            check("empty "+Arrays.toString(bad),true,PhotoPolicy.crop(bad[0],bad[1])==null);
        System.out.println("Passed "+count+" caller-photo cases");
    }
    private static java.util.List<Integer> box(int w,int h){
        int[] r=PhotoPolicy.crop(w,h);
        return Arrays.asList(r[0],r[1],r[2]);
    }
}

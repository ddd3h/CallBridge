package jp.callbridge.s24;

/** Pure decisions about the caller's picture, free of Android types so they run on a plain JVM. */
final class PhotoPolicy {
    private PhotoPolicy(){}
    enum Source { PERSON, LARGE_ICON, UNSUPPORTED, NONE }
    /** Icon.TYPE_BITMAP, TYPE_DATA and TYPE_ADAPTIVE_BITMAP carry their pixels with them. */
    private static boolean readable(int type){return type==1 || type==3 || type==5;}
    /**
     * Picks the picture from the icon types of the call person and the large icon; 0 stands for a missing icon.
     * A resource is a logo or placeholder of the app, and a URI would need file access while the phone rings.
     */
    static Source select(int person,int large){
        if(readable(person))return Source.PERSON;
        if(readable(large))return Source.LARGE_ICON;
        return person==0 && large==0?Source.NONE:Source.UNSUPPORTED;
    }
    /** A photo identifies the caller, so it follows the name settings as well as its own. */
    static boolean show(boolean photo,boolean name,boolean locked,boolean lockName){
        return photo && name && (!locked || lockName);
    }
    /** Left, top and side of the centre square, or null for an empty picture. */
    static int[] crop(int width,int height){
        if(width<=0 || height<=0)return null;
        int side=Math.min(width,height);
        return new int[]{(width-side)/2,(height-side)/2,side};
    }
}

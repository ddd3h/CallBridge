package jp.callbridge.s24;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

/** The installed version, read from the package so it always matches app/build.gradle. */
final class AppVersion {
    private AppVersion(){}
    private static PackageInfo info(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0);}
        catch(PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
    }
    static String name(Context c){return info(c).versionName;}
    static long code(Context c){return info(c).getLongVersionCode();}
}

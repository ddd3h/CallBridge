package jp.callbridge.s24;
import android.content.Context;
import android.content.SharedPreferences;
final class Prefs {
    static final String ENABLED="enabled", RING="ring", FULL="full", NAME="name", LOCK_NAME="lock_name", DIAG="diag", COMPAT="compat", BAR="bar";
    static SharedPreferences get(Context c){ return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean is(Context c,String key){ return get(c).getBoolean(key,RING.equals(key)||NAME.equals(key)||FULL.equals(key)||LOCK_NAME.equals(key)); }
    static String displayName(Context c, String caller, boolean locked){
        return DisplayPolicy.caller(caller,locked,is(c,NAME),is(c,LOCK_NAME));
    }
    static void set(Context c,String key,boolean value){ get(c).edit().putBoolean(key,value).apply(); }
}

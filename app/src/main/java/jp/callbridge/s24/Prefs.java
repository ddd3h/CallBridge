package jp.callbridge.s24;
import android.content.Context;
import android.content.SharedPreferences;
final class Prefs {
    static final String ENABLED="enabled", RING="ring", FULL="full", NAME="name", LOCK_NAME="lock_name", PHOTO="photo", DIAG="diag", COMPAT="compat", BAR="bar", BLUETOOTH="bluetooth";
    static final String AUTO_UPDATE="auto_update", UPDATE_WAITING="update_waiting", UPDATE_STATUS="update_status", LAST_CHECK="update_last_check", UPDATE_SESSION="update_session";
    static SharedPreferences get(Context c){ return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean is(Context c,String key){ return get(c).getBoolean(key,RING.equals(key)||NAME.equals(key)||FULL.equals(key)||LOCK_NAME.equals(key)||PHOTO.equals(key)||AUTO_UPDATE.equals(key)||BLUETOOTH.equals(key)); }
    static String displayName(Context c, String caller, boolean locked){
        return DisplayPolicy.caller(caller,locked,is(c,NAME),is(c,LOCK_NAME));
    }
    static boolean showPhoto(Context c,boolean locked){
        return PhotoPolicy.show(is(c,PHOTO),is(c,NAME),locked,is(c,LOCK_NAME));
    }
    static void set(Context c,String key,boolean value){ get(c).edit().putBoolean(key,value).apply(); }
    static long getLong(Context c,String key){ return get(c).getLong(key,0L); }
    static void setLong(Context c,String key,long value){ get(c).edit().putLong(key,value).apply(); }
    static String getString(Context c,String key){ return get(c).getString(key,""); }
    static void setString(Context c,String key,String value){ get(c).edit().putString(key,value).apply(); }
}

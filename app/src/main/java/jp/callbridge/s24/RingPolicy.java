package jp.callbridge.s24;
import static android.app.NotificationManager.*;
import static android.media.AudioManager.*;

/** A mute exception is decided by the OS for a posted notification, never a raw player. */
final class RingPolicy {
    enum Route { DIRECT, CHANNEL, QUIET }
    private RingPolicy(){}
    static Route route(boolean enabled,int filter,int mode){
        if(!enabled || (mode!=MODE_NORMAL && mode!=MODE_RINGTONE))return Route.QUIET;
        if(filter==INTERRUPTION_FILTER_PRIORITY)return Route.CHANNEL;
        if(filter==INTERRUPTION_FILTER_ALL)return Route.DIRECT;
        return Route.QUIET;
    }
    static String block(int ringer,int level,int filter,int mode){
        if(mode==MODE_IN_CALL)return "電話で通話中のため消音";
        if(mode==MODE_IN_COMMUNICATION)return "アプリの通話モード中のため消音";
        if(mode!=MODE_NORMAL && mode!=MODE_RINGTONE)return "通話用の音声モードのため消音";
        if(filter==INTERRUPTION_FILTER_PRIORITY)return "通知のミュート中は端末の通知設定に従います";
        if(filter==INTERRUPTION_FILTER_NONE)return "すべての通知がミュートされています";
        if(filter==INTERRUPTION_FILTER_ALARMS)return "アラームのみ許可されています";
        if(filter!=INTERRUPTION_FILTER_ALL)return "通知の状態を確認できません";
        if(ringer==RINGER_MODE_VIBRATE)return "バイブ設定のため消音";
        if(ringer!=RINGER_MODE_NORMAL)return "サイレント設定のため消音";
        if(level<=0)return "着信音量がゼロです";
        return null;
    }
    static final int LINK_TRIES=5;
    static final long LINK_WAIT=4000L;
    /** The communication device API exists from Android 12 (API 31). */
    static boolean bluetooth(boolean enabled,int sdk){return enabled && sdk>=31;}
    /** On the lock screen the notification rings, unless the app must play for the hands-free link. */
    static boolean lockTone(boolean locked,boolean full,Route route,boolean compat,boolean bluetooth){
        return locked && full && route==Route.DIRECT && !compat && !bluetooth;
    }
    /** Repeat a request that got no link. A link that was up and then closed was ended in the car. */
    static boolean requestLink(boolean linked,int tries,long sinceLast){
        return !linked && tries<LINK_TRIES && (tries==0 || sinceLast>=LINK_WAIT);
    }
    enum Link { IDLE, BORROW, RESTORE, REQUEST }
    /**
     * Android accepts the request only from the app that last changed the audio mode. When LINE
     * holds the ringing mode, setting the same mode again changes nothing, so switch to the
     * communication mode for one step and back before the request.
     */
    static Link nextLink(Link last,boolean claimed,int mode,boolean due){
        if(last==Link.BORROW)return Link.RESTORE;
        if(last==Link.RESTORE)return Link.REQUEST;
        if(!due)return Link.IDLE;
        return !claimed && mode==MODE_RINGTONE?Link.BORROW:Link.REQUEST;
    }
    /** The communication mode set by this app for one step is not a call. */
    static int ringMode(int mode,Link last){return last==Link.BORROW?MODE_RINGTONE:mode;}
    /** Lowering the ring volume to zero also changes the ringer mode, which block() still checks. */
    static int level(int level,boolean linked){return linked?Math.max(1,level):level;}
    static String linkStatus(boolean headset,boolean media,boolean linked,int tries){
        if(linked)return "Bluetoothの通話用接続でも鳴らしました";
        if(headset)return tries<LINK_TRIES?"Bluetoothの通話用接続へ切り替え中":"Bluetoothの通話用接続を使えませんでした";
        return media?"Bluetoothは音楽用のみ接続中。車の設定で通話用の接続も許可してください":"";
    }
}

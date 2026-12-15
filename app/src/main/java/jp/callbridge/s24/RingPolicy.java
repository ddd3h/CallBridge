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
}

package jp.callbridge.s24;

import android.app.*;
import android.content.Context;
import android.media.*;
import android.provider.Settings;

/** Android decides whether a notification is permitted through the user's mute filter. */
final class PrioritySound {
    static final String ID="line_ring_priority_1";
    static final String BAR_SOUND="line_ring_bar_v1", BAR_QUIET="line_bar_status_v1", LOCK="line_ring_lock_v1";
    static final int INCOMING=3025, PREVIEW=3026;
    private PrioritySound(){}
    static void create(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        create(nm,ID,"ミュート中の着信音","ロック中や着信バーを使わない場合の優先通知",NotificationManager.IMPORTANCE_HIGH,true);
        create(nm,LOCK,"ロック画面の着信","ロック中の着信音と全画面通知",NotificationManager.IMPORTANCE_HIGH,true);
        create(nm,BAR_SOUND,"バー表示中の着信音","ミュート中に着信バーと併用する通知音",NotificationManager.IMPORTANCE_DEFAULT,true);
        create(nm,BAR_QUIET,"着信バーの補助通知","着信バーを使用中の通知欄への表示",NotificationManager.IMPORTANCE_LOW,false);
    }
    private static void create(NotificationManager nm,String id,String title,String description,int importance,boolean sound){
        if(nm.getNotificationChannel(id)!=null)return;
        NotificationChannel ch=new NotificationChannel(id,title,importance);
        ch.setDescription(description);
        if(sound)ch.setSound(Settings.System.DEFAULT_RINGTONE_URI,new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        else ch.setSound(null,null);
        ch.enableVibration(false);ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }
    static RingPolicy.Route route(Context c,boolean enabled){
        return RingPolicy.route(enabled,c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter(),
                c.getSystemService(AudioManager.class).getMode());
    }
    static boolean high(Context c,String id){
        NotificationChannel ch=c.getSystemService(NotificationManager.class).getNotificationChannel(id);
        return ch!=null && ch.getImportance()>=NotificationManager.IMPORTANCE_HIGH;
    }
    static String issue(Context c,String id){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel ch=nm.getNotificationChannel(id);
        if(!nm.areNotificationsEnabled())return "アプリの通知がオフです";
        if(ch==null)return "通知カテゴリを確認してください";
        if(ch.getImportance()==NotificationManager.IMPORTANCE_NONE)return "「"+ch.getName()+"」の通知がオフです";
        if(ch.getImportance()<NotificationManager.IMPORTANCE_DEFAULT || ch.getSound()==null)
            return "「"+ch.getName()+"」がサイレントです";
        return null;
    }
    static String result(Context c,String id,boolean allowed){
        if(!allowed)return "端末が通知をミュートしました。Call Bridge の許可を確認してください";
        String problem=issue(c,id);
        if(problem!=null)return problem;
        AudioManager a=c.getSystemService(AudioManager.class);
        if(a.getRingerMode()!=AudioManager.RINGER_MODE_NORMAL)return "通知は許可済み。サウンドモードを確認してください";
        if(a.getStreamVolume(AudioManager.STREAM_RING)==0)return "通知は許可済み。着信音量がゼロです";
        return "着信音の通知を許可　着信音量 "+RingEngine.levels(c);
    }
    static void preview(Context c,long token,String channel){
        Notification n=new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_call)
                .setContentTitle("着信音のテスト").setContentText("通知のミュート設定を確認中です")
                .setCategory(Notification.CATEGORY_CALL).setTimeoutAfter(5000)
                .setVisibility(Notification.VISIBILITY_PRIVATE).build();
        n.extras.putLong("bridge.token",token);
        n.flags|=Notification.FLAG_INSISTENT;
        c.getSystemService(NotificationManager.class).notify(PREVIEW,n);
    }
}

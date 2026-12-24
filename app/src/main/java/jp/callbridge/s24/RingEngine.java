package jp.callbridge.s24;

import android.app.NotificationManager;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import java.util.function.Consumer;

/**
 * One bounded, cancellable playback session. Main looper only. Audio goes through
 * the system ringtone volume group, with no change to device settings. BluetoothRing adds the
 * hands-free link of a connected car or headset for the length of the session.
 */
final class RingEngine {
    private static final AudioAttributes ATTR = new AudioAttributes.Builder()
            .setLegacyStreamType(AudioManager.STREAM_RING)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private final Context context;
    private final AudioManager audio;
    private final NotificationManager notifications;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Consumer<String> report;
    private final boolean preferNative;
    private final BluetoothRing link;
    private MediaPlayer player;
    private Ringtone ringtone;
    private boolean running, nativePath, retried, started;
    private long start;
    private String details, message, linkStatus="";
    RingEngine(Context c, Consumer<String> listener) {
        context=c.getApplicationContext();
        audio=context.getSystemService(AudioManager.class);
        notifications=context.getSystemService(NotificationManager.class);
        preferNative=Prefs.is(context,Prefs.COMPAT);
        link=new BluetoothRing(context);
        report=listener;
    }
    static String levels(Context c) {
        AudioManager a=c.getSystemService(AudioManager.class);
        return a.getStreamVolume(AudioManager.STREAM_RING)+" / "+a.getStreamMaxVolume(AudioManager.STREAM_RING);
    }
    private String block() {
        return RingPolicy.block(audio.getRingerMode(),
                RingPolicy.level(audio.getStreamVolume(AudioManager.STREAM_RING),link.linked()),
                notifications.getCurrentInterruptionFilter(), link.mode());
    }
    private String state(){
        return "着信音量 "+levels(context)+"  ·  モード "+audio.getMode();
    }
    void play(int millis) {
        if(running) return;
        running=true;
        start=SystemClock.elapsedRealtime();
        try {
            details=state();
            String reason=block();
            if(reason!=null){fail(reason);return;}
            if(RingtoneManager.getActualDefaultRingtoneUri(context,RingtoneManager.TYPE_RINGTONE)==null){
                fail("標準着信音が未設定です");return;
            }
            message="準備中　"+details;publish();
            handler.postDelayed(this::stop,millis);
            handler.postDelayed(this::check,300L);
            attempt(preferNative);
        } catch(RuntimeException error) { fail("着信音の設定を確認できません"); }
    }
    private void attempt(boolean useNative) {
        if(!running)return;
        nativePath=useNative;
        started=false;
        try {
            String reason=block();
            if(reason!=null){fail(reason);return;}
            Uri uri=Settings.System.DEFAULT_RINGTONE_URI;
            if(useNative) {
                ringtone=RingtoneManager.getRingtone(context,uri);
                if(ringtone==null){retry();return;}
                ringtone.setAudioAttributes(ATTR);
                ringtone.setLooping(true);
                ringtone.setVolume(1f);
                ringtone.play();
                started=true;
            } else {
                MediaPlayer p=player=new MediaPlayer();
                p.setAudioAttributes(ATTR);
                p.setOnErrorListener((mp,what,extra)->{if(mp==player)retry();return true;});
                p.setOnPreparedListener(mp->{
                    if(!running || mp!=player)return;
                    try{
                        String why=block();
                        if(why!=null){fail(why);return;}
                        mp.setLooping(true);
                        mp.setVolume(1f,1f);
                        mp.start();
                        started=true;
                    } catch(RuntimeException error){retry();}
                });
                p.setDataSource(context,uri);
                p.prepareAsync();
            }
            handler.postDelayed(verify,1500L);
        } catch(Exception error) {retry();}
    }
    private final Runnable verify=this::verifyPlaying;
    private void verifyPlaying(){
        if(!running)return;
        try{
            if(started && ((player!=null && player.isPlaying()) || (ringtone!=null && ringtone.isPlaying()))) {
                message=(nativePath?"互換再生":"標準再生")+"を確認　"+details;publish();
                return;
            }
        }catch(RuntimeException ignored){}
        retry();
    }
    private void retry(){
        if(!running)return;
        handler.removeCallbacks(verify);
        releasePlayers();
        if(retried || SystemClock.elapsedRealtime()-start>=5000L) {
            fail("再生を確認できません。端末の着信音設定を確認してください");
            return;
        }
        retried=true;
        attempt(!nativePath);
    }
    private void check(){
        if(!running)return;
        try{
            String reason=block();
            if(reason!=null){details=state();fail(reason);return;}
        }catch(RuntimeException error){fail("音量を確認できないため停止");return;}
        if(started){
            String now=link.step(SystemClock.elapsedRealtime());
            if(!now.equals(linkStatus)){linkStatus=now;publish();}
        }
        handler.postDelayed(this::check,300L);
    }
    private void publish(){report.accept(linkStatus.isEmpty()?message:message+"\n"+linkStatus);}
    private void fail(String reason){
        if(!running)return;
        stop();
        report.accept(reason+(details==null?"":"\n"+details));
    }
    boolean active(){return running;}
    void stop(){
        running=false;
        handler.removeCallbacksAndMessages(null);
        releasePlayers();
        link.close();
    }
    private void releasePlayers(){
        if(player!=null){
            MediaPlayer p=player;player=null;
            try{p.setOnPreparedListener(null);p.setOnErrorListener(null);p.release();}catch(RuntimeException ignored){}
        }
        if(ringtone!=null){
            try{ringtone.stop();}catch(RuntimeException ignored){}
            ringtone=null;
        }
    }
}

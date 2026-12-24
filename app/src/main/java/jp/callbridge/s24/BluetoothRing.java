package jp.callbridge.s24;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;

/**
 * Holds the hands-free (SCO) link of a car or headset for one ringing session. A car plays the
 * music link only while Bluetooth is its selected source, but it switches to the hands-free link
 * by itself, as for a phone call. While the link is up, Android sends the ringtone to both the
 * phone speaker and the car. Without a link the ring stays on the usual outputs.
 */
final class BluetoothRing {
    private final Context context;
    private final AudioManager audio;
    private final boolean enabled;
    private RingPolicy.Link state=RingPolicy.Link.IDLE;
    private boolean requested, claimed, linked;
    private int tries;
    private long last;
    BluetoothRing(Context c){
        context=c.getApplicationContext();
        audio=context.getSystemService(AudioManager.class);
        enabled=RingPolicy.bluetooth(Prefs.is(context,Prefs.BLUETOOTH),Build.VERSION.SDK_INT);
    }
    /** True when a hands-free device is connected and the setting allows its use. */
    static boolean ready(Context c){
        try{
            return RingPolicy.bluetooth(Prefs.is(c,Prefs.BLUETOOTH),Build.VERSION.SDK_INT)
                    && headset(c.getSystemService(AudioManager.class))!=null;
        }catch(RuntimeException error){return false;}
    }
    private static AudioDeviceInfo headset(AudioManager audio){
        for(AudioDeviceInfo d:audio.getAvailableCommunicationDevices())
            if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO)return d;
        return null;
    }
    private boolean media(){
        for(AudioDeviceInfo d:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
            if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)return true;
        return false;
    }
    private boolean connected(){
        Intent state=context.registerReceiver(null,new IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED));
        return state!=null && state.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE,
                AudioManager.SCO_AUDIO_STATE_ERROR)==AudioManager.SCO_AUDIO_STATE_CONNECTED;
    }
    boolean linked(){return linked;}
    /** The audio mode without the short change that this class makes itself. */
    int mode(){return RingPolicy.ringMode(audio.getMode(),state);}
    /**
     * Call repeatedly while the ringtone plays: Android 15+ ignores a request from a silent app.
     * Returns the text for the settings screen. Never throws, so it cannot stop the ring.
     */
    String step(long now){
        if(!enabled)return "";
        try{
            if(requested && !linked)linked=connected();
            AudioDeviceInfo device=headset(audio);
            boolean due=device!=null && RingPolicy.requestLink(linked,tries,now-last);
            state=RingPolicy.nextLink(state,claimed,audio.getMode(),due);
            if(state==RingPolicy.Link.BORROW){
                claimed=true;
                audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
            }else if(state==RingPolicy.Link.RESTORE){
                audio.setMode(AudioManager.MODE_RINGTONE);
            }else if(state==RingPolicy.Link.REQUEST && device!=null){
                tries++;last=now;requested=true;
                audio.setCommunicationDevice(device);
            }
            return RingPolicy.linkStatus(device!=null,device==null && media(),linked,tries);
        }catch(RuntimeException error){return "";}
    }
    /** Releases the link and the mode, so that LINE or the phone can take the car's audio. */
    void close(){
        state=RingPolicy.Link.IDLE;
        if(requested){
            requested=false;
            try{audio.clearCommunicationDevice();}catch(RuntimeException ignored){}
        }
        if(claimed){
            claimed=false;
            try{audio.setMode(AudioManager.MODE_NORMAL);}catch(RuntimeException ignored){}
        }
    }
}

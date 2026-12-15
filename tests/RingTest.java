package jp.callbridge.s24;
import static android.app.NotificationManager.*;
import static android.media.AudioManager.*;
import static android.app.Notification.CallStyle.*;
public final class RingTest {
    private static int count;
    private static void check(boolean ok,String label){ count++;if(!ok)throw new AssertionError(label); }
    public static void main(String[] args){
        int[] modes={MODE_NORMAL,MODE_RINGTONE,MODE_IN_CALL,MODE_IN_COMMUNICATION,MODE_INVALID};
        for(int mode:modes){
            boolean expected=mode==MODE_NORMAL || mode==MODE_RINGTONE;
            check((RingPolicy.block(RINGER_MODE_NORMAL,5,INTERRUPTION_FILTER_ALL,mode)==null)==expected,"normal/ringing gate "+mode);
            check(RingPolicy.block(RINGER_MODE_VIBRATE,5,INTERRUPTION_FILTER_ALL,mode)!=null,"vibrate");
            check(RingPolicy.block(RINGER_MODE_SILENT,5,INTERRUPTION_FILTER_ALL,mode)!=null,"silent");
            check(RingPolicy.block(RINGER_MODE_NORMAL,0,INTERRUPTION_FILTER_ALL,mode)!=null,"zero ring volume");
            check(RingPolicy.block(RINGER_MODE_NORMAL,5,INTERRUPTION_FILTER_NONE,mode)!=null,"DND");
            check(RingPolicy.block(RINGER_MODE_NORMAL,5,INTERRUPTION_FILTER_PRIORITY,mode)!=null,"priority never uses direct player");
            check(RingPolicy.route(true,INTERRUPTION_FILTER_ALL,mode)==(expected?RingPolicy.Route.DIRECT:RingPolicy.Route.QUIET),"standard");
            check(RingPolicy.route(true,INTERRUPTION_FILTER_PRIORITY,mode)==(expected?RingPolicy.Route.CHANNEL:RingPolicy.Route.QUIET),"OS checks exception");
            for(int filter:new int[]{INTERRUPTION_FILTER_NONE,INTERRUPTION_FILTER_ALARMS,INTERRUPTION_FILTER_UNKNOWN})
                check(RingPolicy.route(true,filter,mode)==RingPolicy.Route.QUIET,"silent state");
            check(RingPolicy.route(false,INTERRUPTION_FILTER_PRIORITY,mode)==RingPolicy.Route.QUIET,"toggle disabled");
            check(RingPolicy.block(RINGER_MODE_NORMAL,5,INTERRUPTION_FILTER_ALARMS,mode)!=null,"alarms only");
        }
        check(CallClassifier.isRinging(CALL_TYPE_INCOMING,false,false,false,false,false,"",""),"native incoming");
        check(!CallClassifier.isRinging(CALL_TYPE_ONGOING,true,true,false,true,true,"","着信中"),"native ongoing");
        check(!CallClassifier.isRinging(CALL_TYPE_SCREENING,true,true,false,true,true,"","着信中"),"screening");
        check(!CallClassifier.isRinging(CALL_TYPE_INCOMING,true,true,true,true,true,"","着信中"),"summary");
        check(CallClassifier.isRinging(0,true,true,false,true,true,"","着信中"),"legacy");
        check(!CallClassifier.isRinging(0,false,false,false,false,false,"","着信中"),"chat");
        System.out.println("Passed "+count+" audio and call-state cases");
    }
}

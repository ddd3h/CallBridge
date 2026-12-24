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
        bluetooth();
        check(CallClassifier.isRinging(CALL_TYPE_INCOMING,false,false,false,false,false,"",""),"native incoming");
        check(!CallClassifier.isRinging(CALL_TYPE_ONGOING,true,true,false,true,true,"","着信中"),"native ongoing");
        check(!CallClassifier.isRinging(CALL_TYPE_SCREENING,true,true,false,true,true,"","着信中"),"screening");
        check(!CallClassifier.isRinging(CALL_TYPE_INCOMING,true,true,true,true,true,"","着信中"),"summary");
        check(CallClassifier.isRinging(0,true,true,false,true,true,"","着信中"),"legacy");
        check(!CallClassifier.isRinging(0,false,false,false,false,false,"","着信中"),"chat");
        System.out.println("Passed "+count+" audio and call-state cases");
    }
    private static void bluetooth(){
        check(RingPolicy.bluetooth(true,31) && RingPolicy.bluetooth(true,36),"hands-free ring from Android 12");
        check(!RingPolicy.bluetooth(true,30),"no communication device before Android 12");
        check(!RingPolicy.bluetooth(false,36),"hands-free ring turned off");

        RingPolicy.Route direct=RingPolicy.Route.DIRECT;
        check(RingPolicy.lockTone(true,true,direct,false,false),"lock screen rings through the notification");
        check(!RingPolicy.lockTone(true,true,direct,false,true),"the app must play to hold the hands-free link");
        check(!RingPolicy.lockTone(true,true,direct,true,false),"compatible playback");
        check(!RingPolicy.lockTone(true,false,direct,false,false),"full screen off");
        check(!RingPolicy.lockTone(false,true,direct,false,false),"unlocked");
        check(!RingPolicy.lockTone(true,true,RingPolicy.Route.CHANNEL,false,false),"muted device keeps the priority channel");
        check(!RingPolicy.lockTone(true,true,RingPolicy.Route.QUIET,false,false),"quiet");

        check(RingPolicy.requestLink(false,0,0),"first request at once");
        check(!RingPolicy.requestLink(false,1,RingPolicy.LINK_WAIT-1),"wait for the car to answer");
        check(RingPolicy.requestLink(false,1,RingPolicy.LINK_WAIT),"ask again when the car did not connect");
        check(!RingPolicy.requestLink(false,RingPolicy.LINK_TRIES,Long.MAX_VALUE),"give up after the last try");
        check(!RingPolicy.requestLink(true,1,Long.MAX_VALUE),"a link closed from the car stays closed");
        check((RingPolicy.LINK_TRIES-1)*RingPolicy.LINK_WAIT<35000L,"every try fits in one incoming call");

        RingPolicy.Link idle=RingPolicy.Link.IDLE, borrow=RingPolicy.Link.BORROW, restore=RingPolicy.Link.RESTORE, request=RingPolicy.Link.REQUEST;
        check(RingPolicy.nextLink(idle,false,MODE_RINGTONE,true)==borrow,"LINE holds the ringing mode, so take it over first");
        check(RingPolicy.nextLink(borrow,true,MODE_IN_COMMUNICATION,false)==restore,"return to the ringing mode at the next step");
        check(RingPolicy.nextLink(restore,true,MODE_RINGTONE,false)==request,"request the car once the mode is ours");
        check(RingPolicy.nextLink(request,true,MODE_RINGTONE,true)==request,"take the mode over only once");
        check(RingPolicy.nextLink(request,true,MODE_RINGTONE,false)==idle,"nothing to do between tries");
        for(int mode:new int[]{MODE_NORMAL,MODE_IN_CALL,MODE_IN_COMMUNICATION,MODE_INVALID}){
            check(RingPolicy.nextLink(idle,false,mode,true)==request,"no takeover in mode "+mode);
            check(RingPolicy.nextLink(idle,false,mode,false)==idle,"not due in mode "+mode);
        }
        check(RingPolicy.ringMode(MODE_IN_COMMUNICATION,borrow)==MODE_RINGTONE,"the borrowed mode is not a LINE call");
        for(RingPolicy.Link at:new RingPolicy.Link[]{idle,restore,request})
            check(RingPolicy.ringMode(MODE_IN_COMMUNICATION,at)==MODE_IN_COMMUNICATION,"a real call still stops the ring "+at);

        check(RingPolicy.level(0,false)==0 && RingPolicy.level(4,false)==4,"phone volume as is");
        check(RingPolicy.level(0,true)>0 && RingPolicy.level(4,true)==4,"a volume the car has never stored must not stop the ring");

        String none=RingPolicy.linkStatus(false,false,false,0), media=RingPolicy.linkStatus(false,true,false,0);
        String trying=RingPolicy.linkStatus(true,true,false,1), failed=RingPolicy.linkStatus(true,true,false,RingPolicy.LINK_TRIES);
        String linked=RingPolicy.linkStatus(true,true,true,1);
        check(none.isEmpty(),"nothing to say without Bluetooth");
        check(media.contains("音楽用のみ"),"media-only connection is explained");
        check(linked.contains("鳴らしました"),"connected");
        check(!trying.equals(linked) && !trying.equals(failed) && !failed.equals(linked) && !trying.isEmpty() && !failed.isEmpty(),"each state reads differently");
    }
}

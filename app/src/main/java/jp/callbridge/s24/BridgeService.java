package jp.callbridge.s24;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.*;
import java.util.HashSet;

public final class BridgeService extends NotificationListenerService {
    static final String LINE="jp.naver.line.android", CHANNEL="incoming_v1";
    static final int NOTICE=3024;
    static final long LIMIT=35000L;
    static volatile BridgeService instance;
    static volatile CallData current;
    static volatile String diagnostic="まだLINEの通知を確認していません。";
    static volatile String lastPhoto="まだ着信はありません";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final HashSet<String> seen=new HashSet<>();
    private RingEngine sound;
    private IncomingBar bar;
    private int activeId=NOTICE;
    private long deadline;
    static long previewToken;
    static String previewStatus="";
    static long fullScreenToken;
    static volatile String lastDisplay="まだ着信はありません";
    static volatile String lastChannel="";
    private boolean fullRequested, fullOpened;
    private DisplayPolicy.Target arrival;
    private DisplayPolicy.Target target(){
        KeyguardManager k=getSystemService(KeyguardManager.class);
        return DisplayPolicy.select(getSystemService(PowerManager.class).isInteractive(),
                k.isKeyguardLocked(),k.isDeviceLocked(),bar!=null && bar.mounted());
    }
    private final BroadcastReceiver screenState=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){syncBar();}
    };
    @Override public void onCreate(){
        super.onCreate();
        IntentFilter events=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        events.addAction(Intent.ACTION_SCREEN_ON);events.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screenState,events,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenState,events);
    }
    private boolean unlocked(){
        return getSystemService(PowerManager.class).isInteractive() &&
                !getSystemService(KeyguardManager.class).isKeyguardLocked() &&
                !getSystemService(KeyguardManager.class).isDeviceLocked();
    }
    private void syncBar(){
        if(current==null || fullScreenToken==current.token || !Prefs.is(this,Prefs.BAR)
                || !unlocked() || !Settings.canDrawOverlays(this)){
            if(bar!=null)bar.hide();
            return;
        }
        if(bar==null)bar=new IncomingBar(this);
        bar.sync(current);
    }
    static void screenChanged(long token,boolean foreground){
        if(foreground)fullScreenToken=token;
        else if(token==fullScreenToken)fullScreenToken=0;
        if(instance!=null){
            if(foreground && current!=null && current.token==token){
                instance.fullOpened=true;
                lastDisplay=instance.arrival==DisplayPolicy.Target.LOCK?"ロック中に着信画面を表示":"着信画面を表示";
            }
            instance.syncBar();
        }
    }
    static void barAction(long token,String action){
        BridgeService b=instance;
        if(b==null || current==null || current.token!=token || !b.unlocked())return;
        if("close".equals(action)){b.end();return;}
        try{
            Intent i=new Intent(b,CallActivity.class).putExtra("token",token).putExtra("barAction",action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            b.startActivity(i);
        } catch(RuntimeException error){
            android.widget.Toast.makeText(b,"着信通知をタップしてください",android.widget.Toast.LENGTH_SHORT).show();
        }
    }
    static volatile String lastAudio="まだ着信はありません";
    static final class CallData {
        final String key, name, lockName;
        final PendingIntent answer, decline, open;
        final long token;
        final boolean video;
        /** LINE can mark an action as one that needs the unlock. */
        final boolean answerAuth, declineAuth;
        /** lockPhoto comes from the newest notification only, like lockName. */
        final Bitmap photo, lockPhoto;
        CallData(String key,String name,String lockName,Bitmap photo,Bitmap lockPhoto,PendingIntent answer,PendingIntent decline,PendingIntent open,long token,boolean video,boolean answerAuth,boolean declineAuth){
            this.key=key;this.name=name;this.lockName=lockName;this.answer=answer;this.decline=decline;this.open=open;this.token=token;this.video=video;
            this.photo=photo;this.lockPhoto=lockPhoto;this.answerAuth=answerAuth;this.declineAuth=declineAuth;
        }
    }
    static boolean hasAccess(Context c) {
        return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(
                new ComponentName(c,BridgeService.class));
    }
    static void makeChannel(Context c){
        PrioritySound.create(c);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"LINE着信の補助表示",NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("検知したLINE着信の補助画面");
        channel.setSound(null,null);channel.enableVibration(false);channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        c.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
    static boolean canNotify(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && channel!=null && channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static boolean fullAllowed(Context c){
        return Build.VERSION.SDK_INT<34 || c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }
    static void stopCurrent(){
        BridgeService b=instance;
        if(b!=null)b.handler.post(()->b.end());
    }
    static void silence(long token){
        BridgeService b=instance;
        if(b!=null && current!=null && current.token==token){
            b.muteCurrent("補助音を消音しました");
        }
    }
    /**
     * Stops the ring before LINE answers, so that LINE can take the hands-free link for the call.
     * The settings screen keeps the report of how this call rang.
     */
    static void releaseSound(long token){
        BridgeService b=instance;
        if(b==null || current==null || current.token!=token)return;
        String heard=lastAudio;
        b.muteCurrent(heard);
        lastAudio=heard;
    }
    static void dismiss(long token) {
        BridgeService b=instance;
        if(b!=null)b.handler.post(()->{if(current!=null && current.token==token)b.end();});
    }
    @Override public void onListenerConnected(){
        instance=this;makeChannel(this);UpdateJob.schedule(this);
        // Do not replay notifications present before connection.
        try {
            for(StatusBarNotification n:getActiveNotifications()) if(LINE.equals(n.getPackageName()) && Notification.CATEGORY_CALL.equals(n.getNotification().category))seen.add(n.getKey());
        }catch(RuntimeException ignored){}
    }
    @Override public void onListenerDisconnected(){end();seen.clear();if(instance==this)instance=null;}
    @Override public void onDestroy(){unregisterReceiver(screenState);end();seen.clear();if(instance==this)instance=null;super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification sbn,RankingMap rankings){
        if(sbn==null)return;
        if(getPackageName().equals(sbn.getPackageName())){
            if(sbn.getId()!=PrioritySound.INCOMING && sbn.getId()!=PrioritySound.PREVIEW && sbn.getId()!=NOTICE)return;
            long token=sbn.getNotification().extras.getLong("bridge.token",0L);
            Ranking rank=new Ranking();
            if(token==0 || rankings==null || !rankings.getRanking(sbn.getKey(),rank))return;
            if(current!=null && token==current.token && sbn.getId()==activeId && fullRequested && !fullOpened){
                if((rank.getSuppressedVisualEffects() & NotificationManager.Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT)!=0)
                    lastDisplay="通知のミュート設定で全画面表示が制限されています";
                else if(rank.getImportance()<NotificationManager.IMPORTANCE_HIGH)
                    lastDisplay="通知の重要度が全画面表示に不足しています";
                else if(!rank.matchesInterruptionFilter())lastDisplay="端末が着信通知をミュートしました";
            }
            if(sbn.getId()==NOTICE)return;
            String result=PrioritySound.result(this,sbn.getNotification().getChannelId(),rank.matchesInterruptionFilter());
            if(sbn.getId()==PrioritySound.PREVIEW && token==previewToken)previewStatus=result;
            if(sbn.getId()==PrioritySound.INCOMING && activeId==PrioritySound.INCOMING &&
                    current!=null && token==current.token)lastAudio=result;
            return;
        }
        onNotificationPosted(sbn);
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null || !LINE.equals(sbn.getPackageName()))return;
        if(!Prefs.is(this,Prefs.ENABLED) && !Prefs.is(this,Prefs.DIAG))return;
        Notification n=sbn.getNotification();
        if(n==null)return;
        boolean cat=Notification.CATEGORY_CALL.equals(n.category);
        boolean full=n.fullScreenIntent!=null;
        boolean group=(n.flags & Notification.FLAG_GROUP_SUMMARY)!=0;
        PendingIntent answer=null,decline=null;
        boolean answerAuth=false,declineAuth=false;
        int actions=0;
        if(n.actions!=null)for(Notification.Action a:n.actions){
            if(a==null)continue;
            actions++;
            if(a.actionIntent==null || !LINE.equals(a.actionIntent.getCreatorPackage()))continue;
            boolean auth=Build.VERSION.SDK_INT>=31 && a.isAuthenticationRequired();
            if(CallClassifier.answer(a.title)){answer=a.actionIntent;answerAuth=auth;}
            if(CallClassifier.decline(a.title)){decline=a.actionIntent;declineAuth=auth;}
        }
        Bundle ex=n.extras;
        CharSequence title=ex==null?null:ex.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence body=ex==null?null:ex.getCharSequence(Notification.EXTRA_TEXT);
        int type=ex==null?0:ex.getInt(Notification.EXTRA_CALL_TYPE,0);
        boolean video=(ex!=null && ex.getBoolean(Notification.EXTRA_CALL_IS_VIDEO,false)) ||
            CallClassifier.containsAny(CallClassifier.norm(body)+"|"+CallClassifier.norm(title),"ビデオ通話","videocall");
        boolean valid=CallClassifier.isRinging(type,cat,full,group,answer!=null,decline!=null,title,body);
        String key=sbn.getKey();
        if(Prefs.is(this,Prefs.DIAG) && !group){
            // No title, message, channel ID, person or notification key is logged.
            diagnostic="通話カテゴリ: "+(cat?"あり":"なし")+" / 全画面指定: "+(full?"あり":"なし")
                +"\n操作数: "+actions+" / 応答: "+(answer!=null?"あり":"なし")+" / 拒否: "+(decline!=null?"あり":"なし")
                +"\n着信判定: "+(valid?"着信と判定":"対象外");
        }
        if(!valid){
            seen.remove(key);
            if(current!=null && key.equals(current.key))end();
            return;
        }
        CallerPhoto picture=CallerPhoto.of(n);
        Bitmap photo=picture.load(this);
        lastPhoto=CallerPhoto.describe(picture.source,photo!=null);
        if(!Prefs.is(this,Prefs.ENABLED) || !canNotify(this))return;
        if(System.currentTimeMillis()-sbn.getPostTime()>LIMIT)return;
        CharSequence who=null;
        if(ex!=null && Build.VERSION.SDK_INT>=31){
            try{
                Person person=ex.getParcelable(Notification.EXTRA_CALL_PERSON);
                if(person!=null)who=person.getName();
            }catch(RuntimeException ignored){}
        }
        CharSequence sub=ex==null?null:ex.getCharSequence(Notification.EXTRA_SUB_TEXT);
        boolean showName=Prefs.is(this,Prefs.NAME);
        String name=showName?CallerName.find(who,title,body,sub):"";
        // A redacted notification update must not reuse a previously visible lock-screen name.
        String lockName=showName && Prefs.is(this,Prefs.LOCK_NAME)?CallerName.findOnLock(who,title,body,sub):"";
        if(current!=null && key.equals(current.key)){
            if(name.isEmpty() && showName)name=current.name;
            current=new CallData(key,name,lockName,photo!=null?photo:current.photo,photo,answer,decline,n.contentIntent,current.token,video,answerAuth,declineAuth);
            syncBar();
            return;
        }
        if(!seen.add(key) || current!=null)return;
        current=new CallData(key,name,lockName,photo,photo,answer,decline,n.contentIntent,SystemClock.elapsedRealtimeNanos(),video,answerAuth,declineAuth);
        show(current);
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn){
        if(sbn==null)return;
        if(LINE.equals(sbn.getPackageName())){
            seen.remove(sbn.getKey());
            if(current!=null && sbn.getKey().equals(current.key))end();
        } else if(getPackageName().equals(sbn.getPackageName()) && sbn.getId()==activeId && current!=null
                && sbn.getNotification().extras!=null && sbn.getNotification().extras.getLong("bridge.token")==current.token){
            end();
        }
    }
    private Notification buildNotice(CallData data,String channel,boolean systemRing,boolean full){
        Intent i=new Intent(this,CallActivity.class).putExtra("token",data.token)
            .setData(android.net.Uri.parse("callbridge:incoming/"+data.token))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent open=PendingIntent.getActivity(this,1,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        boolean onLock=full || !unlocked();
        String identity=Prefs.displayName(this,onLock?data.lockName:data.name,onLock);
        boolean named=!identity.isEmpty();
        String kind=data.video?"LINE ビデオ通話":"LINE 音声通話";
        String hint="タップして着信画面を開く";
        Notification.Builder b=new Notification.Builder(this,channel).setSmallIcon(R.drawable.ic_call)
            .setContentTitle(named && !onLock?identity:kind)
            .setContentText(!named?hint:onLock?identity:kind+"の着信")
            .setCategory(Notification.CATEGORY_CALL)
            .setVisibility(!named?Notification.VISIBILITY_PUBLIC:
                    onLock?Notification.VISIBILITY_PRIVATE:Notification.VISIBILITY_SECRET)
            .setContentIntent(open).setAutoCancel(false).setOngoing(true)
            .setOnlyAlertOnce(!full).setTimeoutAfter(Math.max(1L,deadline-SystemClock.elapsedRealtime()));
        Bundle metadata=new Bundle();metadata.putLong("bridge.token",data.token);b.addExtras(metadata);
        if(named && onLock){
            // Leave the caller out of the public preview when Android hides sensitive content.
            b.setPublicVersion(new Notification.Builder(this,channel).setSmallIcon(R.drawable.ic_call)
                    .setContentTitle(kind).setContentText(hint).setCategory(Notification.CATEGORY_CALL)
                    .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open).build());
        }
        if(full)b.setFullScreenIntent(open,true);
        Notification n=b.build();
        if(systemRing)n.flags|=Notification.FLAG_INSISTENT;
        return n;
    }
    private void show(CallData data){
        NotificationManager nm=getSystemService(NotificationManager.class);
        deadline=SystemClock.elapsedRealtime()+LIMIT;
        fullOpened=false;fullRequested=false;
        syncBar();
        arrival=target();
        boolean locked=arrival==DisplayPolicy.Target.LOCK;
        boolean compact=arrival==DisplayPolicy.Target.BAR;
        boolean enabled=Prefs.is(this,Prefs.RING);
        boolean wantFull=Prefs.is(this,Prefs.FULL);
        RingPolicy.Route route=PrioritySound.route(this,enabled);
        boolean priority=route==RingPolicy.Route.CHANNEL;
        boolean lockTone=RingPolicy.lockTone(locked,wantFull,route,Prefs.is(this,Prefs.COMPAT),BluetoothRing.ready(this));
        String quietChannel=compact?PrioritySound.BAR_QUIET:CHANNEL;
        String ringChannel=priority?(compact?PrioritySound.BAR_SOUND:PrioritySound.ID):PrioritySound.LOCK;
        String issue=(priority || lockTone)?PrioritySound.issue(this,ringChannel):null;
        boolean systemRing=(priority || lockTone) && issue==null;
        String channel=systemRing?ringChannel:quietChannel;
        lastChannel=channel;
        boolean permitted=fullAllowed(this);
        boolean high=PrioritySound.high(this,channel);
        fullRequested=DisplayPolicy.requestFull(arrival,wantFull,permitted,high);
        if(compact)lastDisplay=high?"着信バーを表示。通知カテゴリのポップアップをオフにしてください":"着信バーを表示";
        else if(!locked)lastDisplay="通知を表示。着信バーの設定と権限を確認してください";
        else if(!wantFull)lastDisplay="「全画面で表示」がオフです";
        else if(!permitted)lastDisplay="端末の「全画面通知」が未許可です";
        else if(!high)lastDisplay="通知カテゴリの重要度を上げてください";
        else lastDisplay="全画面を要求しました。起動は未確認です";
        activeId=systemRing?PrioritySound.INCOMING:NOTICE;
        try{
            nm.cancel(PrioritySound.PREVIEW);
            nm.notify(activeId,buildNotice(data,channel,systemRing,fullRequested));
        }catch(RuntimeException e){lastDisplay="着信通知の表示に失敗しました";lastAudio="補助通知を表示できません";end();return;}
        if(issue!=null)lastAudio=issue;
        else if(systemRing)lastAudio="端末に着信音の再生を依頼しました";
        else if(enabled){
            sound=new RingEngine(this,m->lastAudio=m);
            sound.play((int)LIMIT);
        }else lastAudio="標準着信音がオフです";
        handler.postDelayed(timeout,LIMIT);
        handler.postDelayed(guard,350L);
    }
    private void muteCurrent(String reason){
        if(sound!=null && sound.active())lastAudio=reason;
        stopRing();
        if(current!=null && activeId==PrioritySound.INCOMING){
            lastAudio=reason;
            activeId=NOTICE;
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.cancel(PrioritySound.INCOMING);
            try{nm.notify(NOTICE,buildNotice(current,PrioritySound.BAR_QUIET,false,false));}catch(RuntimeException ignored){}
        }
    }
    private final Runnable timeout=this::end;
    private final Runnable guard=new Runnable(){
        @Override public void run(){
            if(current==null)return;
            if(!Prefs.is(BridgeService.this,Prefs.ENABLED) || !hasAccess(BridgeService.this)
                    || SystemClock.elapsedRealtime()>=deadline){end();return;}
            if(!Prefs.is(BridgeService.this,Prefs.RING))muteCurrent("標準着信音がオフです");
            else if(activeId==PrioritySound.INCOMING && PrioritySound.route(BridgeService.this,true)==RingPolicy.Route.QUIET)
                muteCurrent("通話状態または通知の設定により停止しました");
            syncBar();handler.postDelayed(this,350L);
        }
    };
    private void stopRing(){
        if(sound!=null){sound.stop();sound=null;}
    }
    private void end(){
        if(sound!=null && sound.active() && lastAudio.startsWith("準備中"))lastAudio="再生確認前に着信が終了しました";
        current=null;handler.removeCallbacks(timeout);handler.removeCallbacks(guard);stopRing();
        if(bar!=null)bar.hide();
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.cancel(NOTICE);nm.cancel(PrioritySound.INCOMING);
        }catch(RuntimeException ignored){}
    }
}

package jp.callbridge.s24;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final String DIAG_TEXT="直近のLINE通知の種類、操作と画像の有無を一時表示します。";
    private static final String FOOTER="LINE非公式の補助アプリです。通知アクセスは他のアプリの通知も読める権限です。連携に使うのはLINEの通知だけで、通知内容を保存したり外部へ送信したりしません。インターネットには、アプリの更新を確認するときだけ接続します（接続先はGitHubのみ）。";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private RingEngine preview;
    private long previewEnd;
    private Palette p;
    private boolean isPreviewing(){return preview!=null || previewEnd!=0;}
    private TextView level,status,previewInfo;
    private SettingsList.Tile barTile,lastTile,diagTile,photoTile,lockNameTile;
    private SettingsList.Tile checkTile;
    private SettingsList.Group display;
    private Button previewButton;
    private M3Switch enabled;
    private IncomingBar previewBar;
    private final Runnable hideBar=()->{if(previewBar!=null)previewBar.hide();};
    private String result="";
    private final Runnable refresh=new Runnable(){
        @Override public void run(){
            update();
            handler.postDelayed(this,700L);
        }
    };
    private int dp(float v){return Ui.dp(this,v);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        BridgeService.makeChannel(this);
    }
    @Override protected void onResume(){
        super.onResume();
        render();
        UpdateJob.schedule(this);
        boolean waiting=Prefs.is(this,Prefs.UPDATE_WAITING)&&getPackageManager().canRequestPackageInstalls();
        boolean stale=System.currentTimeMillis()-Prefs.getLong(this,Prefs.LAST_CHECK)>24L*60*60*1000;
        if(Prefs.is(this,Prefs.AUTO_UPDATE)&&(waiting||stale))Updater.check(this,true,null);
        handler.removeCallbacks(refresh);handler.post(refresh);
    }
    @Override protected void onPause(){
        handler.removeCallbacks(refresh);
        handler.removeCallbacks(hideBar);hideBar.run();
        stopPreview();
        super.onPause();
    }
    private void update(){
        if(level==null)return;
        if(BridgeService.current!=null)hideBar.run();
        if(BridgeService.current!=null && isPreviewing()){stopPreview();result="";}
        boolean on=Prefs.is(this,Prefs.ENABLED);
        boolean listening=on&&BridgeService.instance!=null && BridgeService.canNotify(this);
        status.setText(!on?"オフ":listening?"着信を待機中":"通知の許可・接続を確認");
        Ui.chipDot(status,listening?p.primary:p.outline);
        level.setText(RingEngine.levels(this));
        lastTile.setDetail(BridgeService.lastAudio.equals(BridgeService.lastDisplay)?BridgeService.lastAudio:BridgeService.lastAudio+"\n"+BridgeService.lastDisplay);
        diagTile.setDetail(Prefs.is(this,Prefs.DIAG)?DIAG_TEXT+"\n\n"+BridgeService.diagnostic+"\n前回の着信の画像: "+BridgeService.lastPhoto:DIAG_TEXT);
        if(preview!=null && !preview.active())stopPreview();
        if(previewEnd!=0){
            result=BridgeService.previewStatus;
            if(SystemClock.elapsedRealtime()>=previewEnd)stopPreview();
        }
        barTile.setDetail(!Prefs.is(this,Prefs.BAR)?"名前をタップすると全画面で開きます。":
            Settings.canDrawOverlays(this)?"ロック解除中、着信が続く間だけ画面上部に表示します。":"下の「他のアプリの上に表示」を許可してください。");
        previewButton.setText(isPreviewing()?"試聴を停止":"着信音を試す");
        previewInfo.setVisibility(result.isEmpty()?View.GONE:View.VISIBLE);
        previewInfo.setText(result);
        String state=Updater.status(this);
        long last=Prefs.getLong(this,Prefs.LAST_CHECK);
        String when=last==0?"まだ確認していません":"最終確認: "+DateFormat.format("M月d日 H:mm",last);
        checkTile.setDetail(state.isEmpty()?when:state+"\n"+when);
    }
    private void render(){
        p=Palette.of(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(p.surface));
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(p.surface);scroll.setFillViewport(true);
        LinearLayout page=Ui.col(this);Ui.pad(page,16,8);Ui.safeInsets(page);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        header(page);
        statusCard(page);
        SettingsList.Group audio=new SettingsList.Group(page,p,"着信音");
        audio.toggle("標準着信音を鳴らす","電話の着信音量に従います。LINEの音と重なる場合があります。",Prefs.RING,()->{});
        if(Build.VERSION.SDK_INT>=31)audio.toggle("Bluetooth機器でも鳴らす",
                "車などの通話用の接続を使い、端末と両方で鳴らします。着信中は車の音楽やラジオが止まります。",Prefs.BLUETOOTH,()->{stopPreview();result="";update();});
        audio.link("ミュート中の着信音","ロック中に使うミュート例外です。解除中にバーが出る場合は「バー表示中の着信音」を使います。",null,
                ()->channelSettings(PrioritySound.ID));
        audio.toggle("互換再生を優先","通常時の着信音をアプリで再生します。ロック中も補助通知を使います。",Prefs.COMPAT,()->{stopPreview();result="";update();});
        lastTile=audio.tile("前回の着信","");
        audio.link("前回の通知カテゴリ",null,null,()->{
            if(BridgeService.lastChannel.isEmpty())Toast.makeText(this,"着信後に確認できます",Toast.LENGTH_SHORT).show();
            else channelSettings(BridgeService.lastChannel);
        });
        display=new SettingsList.Group(page,p,"着信画面");
        barTile=display.toggle("着信バーを表示","",Prefs.BAR,()->{
            if(Prefs.is(this,Prefs.BAR) && !Settings.canDrawOverlays(this))overlayPermission();
            update();
        });
        display.link("他のアプリの上に表示",null,Settings.canDrawOverlays(this),this::overlayPermission);
        display.toggle("全画面で表示","ロック中・画面消灯中のみ全画面を要求します。",Prefs.FULL,()->{
            if(Prefs.is(this,Prefs.FULL)&&!BridgeService.fullAllowed(this))fullPermission();
        });
        display.toggle("発信者名を表示","LINEの着信通知から名前を取得できたときに表示します。",Prefs.NAME,()->{
            photoTile.setEnabled(Prefs.is(this,Prefs.NAME));lockNameTile.setEnabled(Prefs.is(this,Prefs.NAME));
        });
        photoTile=display.toggle("プロフィール画像を表示",
                "LINEの着信通知に相手の画像が含まれるときに表示します。画像は保存しません。",Prefs.PHOTO,()->{});
        photoTile.setEnabled(Prefs.is(this,Prefs.NAME));
        lockNameTile=display.toggle("ロック中も発信者名を表示",
                "ロックを解除する前でも、着信画面に相手の名前と画像が表示されます。周囲の人にも見えます。",Prefs.LOCK_NAME,()->{});
        lockNameTile.setEnabled(Prefs.is(this,Prefs.NAME));
        display.link("ロック画面の着信",null,null,()->channelSettings(PrioritySound.LOCK));
        display.link("バー表示中の着信音",null,null,()->channelSettings(PrioritySound.BAR_SOUND));
        display.link("ロック画面のプレビュー",null,null,()->startActivity(new Intent(this,CallActivity.class)
                .putExtra("demo",true).putExtra("locked",true)));
        display.link("着信バーのプレビュー",null,null,this::previewBar);
        SettingsList.Group perms=new SettingsList.Group(page,p,"端末の設定");
        perms.link("通知へのアクセス",null,BridgeService.hasAccess(this),()->open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        perms.link("アプリの通知",null,BridgeService.canNotify(this),this::noticePermission);
        if(Build.VERSION.SDK_INT>=34)perms.link("全画面通知",null,BridgeService.fullAllowed(this),this::fullPermission);
        perms.link("サウンド設定",null,null,()->open(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        SettingsList.Group updates=new SettingsList.Group(page,p,"アプリの更新");
        updates.toggle("自動で更新","1日1回、新しいバージョンを確認して自動でインストールします。",Prefs.AUTO_UPDATE,()->UpdateJob.schedule(this));
        checkTile=updates.tile("今すぐ確認","");
        checkTile.trailing("確認",p.primary);
        checkTile.setOnClickListener(v->{
            if(!Updater.check(this,false,null))Toast.makeText(this,"確認中です",Toast.LENGTH_SHORT).show();
            update();
        });
        updates.link("アプリのインストールを許可","自動更新でAPKをインストールするために必要です。",
                getPackageManager().canRequestPackageInstalls(),
                ()->open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()))));
        SettingsList.Group details=new SettingsList.Group(page,p,"診断");
        diagTile=details.toggle("通知の種類を診断する",DIAG_TEXT,Prefs.DIAG,()->{
            if(!Prefs.is(this,Prefs.DIAG))BridgeService.diagnostic="まだLINEの通知を確認していません。";
            update();
        });
        TextView foot=Ui.text(this,FOOTER,12,p.onSurfaceVariant,false);
        foot.setPadding(dp(16),dp(24),dp(16),dp(16));
        Ui.add(page,foot);
        setContentView(Ui.underSystemBars(scroll,p.surface));update();
    }
    private void header(LinearLayout page){
        LinearLayout top=Ui.row(this);top.setPadding(dp(8),dp(28),dp(8),dp(24));
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_bridge);
        top.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout names=Ui.col(this);names.setPadding(dp(16),0,0,0);
        TextView title=Ui.text(this,"Call Bridge",32,p.onSurface,false);
        title.setAccessibilityHeading(true);
        Ui.add(names,title);
        Ui.add(names,Ui.text(this,"v"+AppVersion.name(this),14,p.onSurfaceVariant,false));
        top.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        Ui.add(page,top);
    }
    private void statusCard(LinearLayout page){
        LinearLayout card=Ui.col(this);Ui.pad(card,20,20);card.setBackground(Ui.bg(this,p.primaryContainer,28));
        Ui.add(page,card);
        LinearLayout top=Ui.row(this);
        TextView name=Ui.text(this,"LINE着信の連携",20,p.onPrimaryContainer,false);name.setTypeface(Ui.MEDIUM);
        top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        enabled=new M3Switch(this,p,Prefs.is(this,Prefs.ENABLED));
        enabled.setContentDescription("LINE着信の連携");
        enabled.setListener(on->{Prefs.set(this,Prefs.ENABLED,on);changeListening();});
        top.addView(enabled);
        Ui.add(card,top);
        Ui.gap(card,6);
        status=Ui.chip(this,"",Ui.alpha(p.onPrimaryContainer,.08f),p.onPrimaryContainer,p.primary);
        card.addView(status,new LinearLayout.LayoutParams(-2,-2));
        Ui.gap(card,20);
        LinearLayout row=Ui.row(this);
        row.addView(Ui.text(this,"電話の着信音量",15,p.onPrimaryContainer,false),new LinearLayout.LayoutParams(0,-2,1));
        level=Ui.text(this,"",22,p.onPrimaryContainer,false);level.setTypeface(Ui.MEDIUM);row.addView(level);
        Ui.add(card,row);
        Ui.gap(card,16);
        LinearLayout actions=Ui.row(this);
        previewButton=Ui.filled(this,p,"着信音を試す");
        Button screen=Ui.button(this,"画面を見る",p.surface,p.primary);
        previewButton.setOnClickListener(v->preview());
        screen.setOnClickListener(v->startActivity(new Intent(this,CallActivity.class).putExtra("demo",true)));
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,dp(56),1f);left.setMarginEnd(dp(8));
        actions.addView(previewButton,left);actions.addView(screen,new LinearLayout.LayoutParams(0,dp(56),1f));
        Ui.add(card,actions);
        previewInfo=Ui.text(this,result,13,p.onPrimaryContainer,false);previewInfo.setPadding(0,dp(12),0,0);
        Ui.add(card,previewInfo);
    }
    private void changeListening(){
        if(enabled.isChecked()&&(!BridgeService.hasAccess(this)||!BridgeService.canNotify(this))){
            enabled.setChecked(false);
            Toast.makeText(this,"「端末の設定」で通知へのアクセスとアプリの通知を許可してください",Toast.LENGTH_LONG).show();
        }
        if(!enabled.isChecked())BridgeService.stopCurrent();
        update();
    }
    private void channelSettings(String channel){
        open(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID,channel));
    }
    private void noticePermission(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !Prefs.is(this,"notifAsked")){
            Prefs.set(this,"notifAsked",true);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},123);
        }else{
            boolean blocked=getSystemService(NotificationManager.class).getNotificationChannel(BridgeService.CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE;
            open(new Intent(blocked?Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS:Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,BridgeService.CHANNEL));
        }
    }
    private void overlayPermission(){
        new AlertDialog.Builder(this).setTitle("着信バーを表示するには")
                .setMessage("他のアプリを使用中も、LINEの着信中だけ画面上部に操作ボタンと発信者名を表示します。端末の設定で Call Bridge を選んで許可してください。")
                .setPositiveButton("設定を開く",(d,w)->open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))))
                .setNegativeButton("閉じる",null).show();
    }
    private void fullPermission(){
        if(Build.VERSION.SDK_INT>=34)open(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));
    }
    private void open(Intent i){try{startActivity(i);}catch(RuntimeException e){Toast.makeText(this,"端末の設定から開いてください",Toast.LENGTH_LONG).show();}}
    private void preview(){
        if(isPreviewing()){stopPreview();result="";update();return;}
        if(BridgeService.current!=null){Toast.makeText(this,"着信中は試聴できません",Toast.LENGTH_SHORT).show();return;}
        if(PrioritySound.route(this,true)==RingPolicy.Route.CHANNEL){
            String channel=Prefs.is(this,Prefs.BAR) && Settings.canDrawOverlays(this)?PrioritySound.BAR_SOUND:PrioritySound.ID;
            String issue=PrioritySound.issue(this,channel);
            if(issue!=null){result=issue;update();return;}
            BridgeService.previewToken=SystemClock.elapsedRealtimeNanos();
            BridgeService.previewStatus="端末に試聴通知を送りました";
            previewEnd=SystemClock.elapsedRealtime()+5000;
            try{PrioritySound.preview(this,BridgeService.previewToken,channel);}
            catch(RuntimeException e){stopPreview();result="試聴通知を表示できません";}
            update();return;
        }
        setVolumeControlStream(AudioManager.STREAM_RING);
        preview=new RingEngine(this,s->result=s);
        // A car needs a few seconds to switch to the hands-free link.
        preview.play(BluetoothRing.ready(this)?12000:5000);update();
    }
    private void previewBar(){
        if(BridgeService.current!=null){Toast.makeText(this,"着信中は表示できません",Toast.LENGTH_SHORT).show();return;}
        if(!Settings.canDrawOverlays(this)){overlayPermission();return;}
        if(previewBar==null)previewBar=new IncomingBar(this);
        handler.removeCallbacks(hideBar);
        if(previewBar.demo(Prefs.displayName(this,"佐藤 はるか",false),()->handler.removeCallbacks(hideBar)))
            handler.postDelayed(hideBar,5000);
        else Toast.makeText(this,"着信バーを表示できません",Toast.LENGTH_SHORT).show();
    }
    private void stopPreview(){
        if(previewEnd!=0){
            previewEnd=0;BridgeService.previewToken=0;
            getSystemService(NotificationManager.class).cancel(PrioritySound.PREVIEW);
        }
        if(preview!=null){
            preview.stop();preview=null;
            if(result.startsWith("準備中"))result="";
            setVolumeControlStream(AudioManager.USE_DEFAULT_STREAM_TYPE);
        }
    }
    @Override public void onRequestPermissionsResult(int r,String[] a,int[] results){super.onRequestPermissionsResult(r,a,results);render();}
}

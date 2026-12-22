package jp.callbridge.s24;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

import static jp.callbridge.s24.Ui.*;

public final class MainActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private RingEngine preview;
    private long previewEnd;
    private TextView barState,displayResult;
    private boolean isPreviewing(){return preview!=null || previewEnd!=0;}
    private TextView level,last,diag,status,previewInfo;
    private Button previewButton;
    private Switch enabled,lockName;
    private String result="";
    private final Runnable refresh=new Runnable(){
        @Override public void run(){
            update();
            handler.postDelayed(this,700L);
        }
    };
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        theme(getWindow());
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        BridgeService.makeChannel(this);
    }
    @Override protected void onResume(){
        super.onResume();
        render();
        handler.removeCallbacks(refresh);handler.post(refresh);
    }
    @Override protected void onPause(){
        handler.removeCallbacks(refresh);
        stopPreview();
        super.onPause();
    }
    private void update(){
        if(level==null)return;
        if(BridgeService.current!=null && isPreviewing()){stopPreview();result="";}
        boolean listening=Prefs.is(this,Prefs.ENABLED)&&BridgeService.instance!=null && BridgeService.canNotify(this);
        status.setText(!Prefs.is(this,Prefs.ENABLED)?"オフ":listening?"着信を待機中":"通知の許可・接続を確認");
        status.setTextColor(listening?MINT:SUB);
        level.setText(RingEngine.levels(this));
        last.setText(BridgeService.lastAudio);
        displayResult.setText(BridgeService.lastDisplay);
        diag.setText(Prefs.is(this,Prefs.DIAG)?BridgeService.diagnostic:"");
        diag.setVisibility(Prefs.is(this,Prefs.DIAG)?View.VISIBLE:View.GONE);
        if(preview!=null && !preview.active())stopPreview();
        if(previewEnd!=0){
            result=BridgeService.previewStatus;
            if(SystemClock.elapsedRealtime()>=previewEnd)stopPreview();
        }
        barState.setText(!Prefs.is(this,Prefs.BAR)?"名前をタップすると全画面で開きます。":
            Settings.canDrawOverlays(this)?"ロック解除中、着信が続く間だけ画面上部に表示します。":"下の「他のアプリの上に表示」を許可してください。");
        previewButton.setText(isPreviewing()?"試聴を停止":"着信音を試す");
        previewInfo.setVisibility(result.isEmpty()?View.GONE:View.VISIBLE);
        previewInfo.setText(result);
    }
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.setFillViewport(true);
        LinearLayout page=col(this);pad(page,20,16);safeInsets(page);scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        LinearLayout top=row(this);
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_bridge);
        top.addView(icon,new LinearLayout.LayoutParams(dp(this,40),dp(this,40)));
        TextView title=text(this,"Call Bridge",24,TEXT,true);
        title.setPadding(dp(this,12),0,0,0);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(text(this,"v"+AppVersion.name(this),13,SUB,false));
        add(page,top);gap(page,20);
        LinearLayout hero=card(page);
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff184858,0xff19334d,0xff192f43});
        g.setCornerRadius(dp(this,24));hero.setBackground(g);
        enabled=toggle(hero,"LINE着信の連携",Prefs.ENABLED,"",this::changeListening);
        status=text(this,"",13,MINT,false);add(hero,status);
        gap(hero,16);
        LinearLayout row=row(this);
        row.addView(text(this,"電話の着信音量",15,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        level=text(this,"",20,TEXT,true);row.addView(level);add(hero,row);
        gap(hero,10);
        LinearLayout actions=row(this);
        previewButton=button(this,"着信音を試す",true);
        Button screen=button(this,"画面を見る",false);
        screen.setBackground(bg(this,0xff335269,18));
        previewButton.setOnClickListener(v->preview());
        screen.setOnClickListener(v->startActivity(new Intent(this,CallActivity.class).putExtra("demo",true)));
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1f);left.rightMargin=dp(this,8);
        actions.addView(previewButton,left);actions.addView(screen,new LinearLayout.LayoutParams(0,-2,1f));add(hero,actions);
        previewInfo=text(this,result,13,MINT,false);previewInfo.setPadding(0,dp(this,10),0,0);add(hero,previewInfo);
        section(page,"着信音");
        LinearLayout audio=card(page);
        toggle(audio,"標準着信音を鳴らす",Prefs.RING,"電話の着信音量に従います。LINEの音と重なる場合があります。",()->{});
        line(audio);
        setting(audio,"ミュート中の着信音",null,()->open(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,PrioritySound.ID)));
        add(audio,text(this,"ロック中に使うミュート例外です。解除中にバーが出る場合は「バー表示中の着信音」を使います。",13,SUB,false));
        line(audio);
        toggle(audio,"互換再生を優先",Prefs.COMPAT,"通常時の着信音をアプリで再生します。ロック中も補助通知を使います。",()->{stopPreview();result="";update();});
        line(audio);
        add(audio,text(this,"前回の着信",14,MINT,true));gap(audio,5);
        last=text(this,"",14,TEXT,false);add(audio,last);
        gap(audio,5);displayResult=text(this,"",14,TEXT,false);add(audio,displayResult);
        setting(audio,"前回の通知カテゴリ",null,()->{
            if(BridgeService.lastChannel.isEmpty())Toast.makeText(this,"着信後に確認できます",Toast.LENGTH_SHORT).show();
            else channelSettings(BridgeService.lastChannel);
        });
        section(page,"着信画面");
        LinearLayout display=card(page);
        toggle(display,"着信バーを表示",Prefs.BAR,"",()->{
            if(Prefs.is(this,Prefs.BAR) && !Settings.canDrawOverlays(this))overlayPermission();
        });
        barState=text(this,"",13,SUB,false);add(display,barState);
        setting(display,"他のアプリの上に表示",Settings.canDrawOverlays(this),this::overlayPermission);
        line(display);
        toggle(display,"全画面で表示",Prefs.FULL,"ロック中・画面消灯中のみ全画面を要求します。",()->{
            if(Prefs.is(this,Prefs.FULL)&&!BridgeService.fullAllowed(this))fullPermission();
        });
        line(display);
        toggle(display,"発信者名を表示",Prefs.NAME,"LINEの着信通知から名前を取得できたときに表示します。",
                ()->lockName.setEnabled(Prefs.is(this,Prefs.NAME)));
        line(display);
        lockName=toggle(display,"ロック中も発信者名を表示",Prefs.LOCK_NAME,
                "ロックを解除する前でも、着信画面に相手の名前と頭文字が表示されます。周囲の人にも見えます。",()->{});
        lockName.setEnabled(Prefs.is(this,Prefs.NAME));
        line(display);
        setting(display,"ロック画面の着信",null,()->channelSettings(PrioritySound.LOCK));
        setting(display,"バー表示中の着信音",null,()->channelSettings(PrioritySound.BAR_SOUND));
        line(display);
        setting(display,"ロック画面のプレビュー",null,()->startActivity(new Intent(this,CallActivity.class)
                .putExtra("demo",true).putExtra("locked",true)));
        section(page,"端末の設定");
        LinearLayout perms=card(page);
        setting(perms,"通知へのアクセス",BridgeService.hasAccess(this),()->open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        line(perms);
        setting(perms,"アプリの通知",BridgeService.canNotify(this),this::noticePermission);
        if(Build.VERSION.SDK_INT>=34){line(perms);setting(perms,"全画面通知",BridgeService.fullAllowed(this),this::fullPermission);}
        line(perms);
        setting(perms,"サウンド設定",null,()->open(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        section(page,"診断");
        LinearLayout details=card(page);
        toggle(details,"通知の種類を診断する",Prefs.DIAG,"直近のLINE通知の種類と操作の有無を一時表示します。",()->{
            if(!Prefs.is(this,Prefs.DIAG))BridgeService.diagnostic="まだLINEの通知を確認していません。";
            update();
        });
        diag=text(this,"",13,SUB,false);diag.setPadding(0,dp(this,10),0,0);add(details,diag);
        gap(page,18);
        add(page,text(this,"LINE非公式の補助アプリです。通知アクセスは他のアプリの通知も読める権限です。連携に使うのはLINEの通知だけで、通知内容を保存したり外部へ送信したりしません。",12,SUB,false));
        gap(page,12);setContentView(scroll);update();
    }
    private void changeListening(){
        if(enabled.isChecked()&&(!BridgeService.hasAccess(this)||!BridgeService.canNotify(this))){
            enabled.setChecked(false);
            Toast.makeText(this,"「端末の設定」で通知へのアクセスとアプリの通知を許可してください",Toast.LENGTH_LONG).show();
        }
        if(!enabled.isChecked())BridgeService.stopCurrent();
        update();
    }
    private LinearLayout card(LinearLayout page){
        LinearLayout l=col(this);pad(l,17,14);l.setBackground(bg(this,PANEL,22));add(page,l);return l;
    }
    private void section(LinearLayout p,String name){gap(p,20);add(p,text(this,name,17,TEXT,true));gap(p,9);}
    private void line(LinearLayout p){
        gap(p,10);View v=new View(this);v.setBackgroundColor(0x20d4edff);p.addView(v,new LinearLayout.LayoutParams(-1,1));gap(p,10);
    }
    private Switch toggle(LinearLayout parent,String title,String key,String detail,Runnable after){
        Switch sw=new Switch(this);sw.setText(title);sw.setTextColor(TEXT);sw.setTextSize(16);
        sw.setSwitchPadding(dp(this,10));sw.setMinHeight(dp(this,46));sw.setChecked(Prefs.is(this,key));add(parent,sw);
        if(!detail.isEmpty())add(parent,text(this,detail,13,SUB,false));
        sw.setOnCheckedChangeListener((b,v)->{Prefs.set(this,key,v);after.run();});return sw;
    }
    private void setting(LinearLayout p,String title,Boolean ready,Runnable action){
        LinearLayout r=row(this);r.setMinimumHeight(dp(this,48));
        r.addView(text(this,title,15,TEXT,false),new LinearLayout.LayoutParams(0,-2,1f));
        TextView detail=text(this,ready==null?"開く  ›":ready?"許可済み  ›":"設定する  ›",14,Boolean.TRUE.equals(ready)?SUB:MINT,false);
        r.addView(detail);r.setOnClickListener(v->action.run());r.setFocusable(true);r.setContentDescription(title+" "+detail.getText());add(p,r);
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
        preview.play(5000);update();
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

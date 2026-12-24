package jp.callbridge.s24;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class CallActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean demo, busy, front, muted, canAnswer, canDecline, video, slider;
    private long token;
    private TextView who, muteText;
    private CallArt.Avatar avatar;
    private Palette p;
    private CallArt.Glyph muteIcon;
    private LinearLayout muteButton;
    private static final int BOTH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (isFinishing() || demo) return;
            BridgeService.CallData c = BridgeService.current;
            if (c == null || c.token != token) { finish(); return; }
            if (canAnswer != (c.answer != null) || canDecline != (c.decline != null) || video != c.video
                    || slider != (canAnswer && locked())) {
                render(c);
            } else {
                updateIdentity(c);
            }
            handler.postDelayed(this, 250);
        }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setNavigationBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::closeScreen);
        readIntent();
        if (state != null && state.getLong("call", -1) == token && state.getBoolean("quiet")) markMuted();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putLong("call", token); out.putBoolean("quiet", muted); super.onSaveInstanceState(out);
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i); setIntent(i); readIntent();
    }
    private void readIntent() {
        handler.removeCallbacks(check);
        demo = getIntent().getBooleanExtra("demo", false);
        long incoming = getIntent().getLongExtra("token", 0);
        muted = muted && incoming == token;
        token = incoming;
        busy = false;
        BridgeService.CallData c = demo ? null : BridgeService.current;
        if (!demo && (c == null || c.token != token)) { finish(); return; }
        if(!demo)BridgeService.screenChanged(token,true);
        setShowWhenLocked(!demo); setTurnScreenOn(!demo);
        if (!demo) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        render(c);
        handler.post(check);
        handleBarAction();
    }
    @Override protected void onResume(){
        super.onResume();
        front=true;
        if(!demo)BridgeService.screenChanged(token,true);
        handleBarAction();
    }
    @Override protected void onPause(){
        front=false;
        if(!demo)BridgeService.screenChanged(token,false);
        super.onPause();
    }
    private void handleBarAction(){
        if(demo || isFinishing() || !hasWindowFocus())return;
        String op=getIntent().getStringExtra("barAction");
        if(op==null)return;
        getIntent().removeExtra("barAction");
        if(locked())return;
        if("decline".equals(op) && canDecline)action(true);
        if(("answer".equals(op) && canAnswer) || ("line".equals(op) && !canAnswer))action(false);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)handleBarAction();
    }
    private boolean locked() {
        return demo ? getIntent().getBooleanExtra("locked",false)
                : getSystemService(KeyguardManager.class).isDeviceLocked() || getSystemService(KeyguardManager.class).isKeyguardLocked();
    }
    private void updateIdentity(BridgeService.CallData c) {
        boolean onLock = locked();
        String source = demo ? "佐藤 はるか" : (onLock ? c.lockName : c.name);
        String identity = Prefs.displayName(this, source, onLock);
        String display = identity.isEmpty() ? "着信中" : identity;
        avatar.setPhoto(demo || !Prefs.showPhoto(this, onLock) ? null : onLock ? c.lockPhoto : c.photo);
        if (TextUtils.equals(display, who.getText())) return;
        who.setText(display);
        avatar.setInitial(CallArt.initial(identity));
    }
    private int dp(float value) { return Ui.dp(this, value); }
    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(sp); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        return t;
    }
    private LinearLayout stack() {
        LinearLayout l = Ui.col(this); l.setGravity(Gravity.CENTER_HORIZONTAL); return l;
    }
    private void flex(LinearLayout l, int min, float weight) {
        l.addView(new View(this),new LinearLayout.LayoutParams(1, dp(min),weight));
    }
    private RippleDrawable ripple(int color, int radius) {
        GradientDrawable core = Ui.bg(this, color, radius);
        return new RippleDrawable(ColorStateList.valueOf(0x52ffffff),core,Ui.bg(this,Color.WHITE,radius));
    }
    private void render(BridgeService.CallData c) {
        canAnswer = demo || c.answer != null;
        canDecline = demo || c.decline != null;
        slider = canAnswer && locked();
        video = demo ? getIntent().getBooleanExtra("video", false) : c.video;
        int width = getResources().getConfiguration().screenWidthDp;
        int height = getResources().getConfiguration().screenHeightDp;
        boolean wide = width > height && width >= 560;
        // About 115dp of the layout is text, which grows with the font scale.
        boolean compact = wide || height < 520 + 115 * getResources().getConfiguration().fontScale;
        int pad = width < 340 ? 12 : 22;
        p = Palette.dark(this);
        CallArt.Sky root = new CallArt.Sky(this, p);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false); scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        Ui.pad(scroll, pad, compact ? 10 : 14);
        Ui.safeInsets(scroll);
        root.addView(scroll,new FrameLayout.LayoutParams(BOTH,BOTH));
        LinearLayout shell = wide ? Ui.row(this) : stack();
        scroll.addView(shell, new ScrollView.LayoutParams(BOTH,WRAP));
        LinearLayout head = stack();
        if (!wide) flex(shell, 4, 1.2f);
        if (demo) {
            TextView demoTag = label(slider ? "ロック画面のプレビュー" : "プレビュー",13,p.onSurface);
            demoTag.setLetterSpacing(.04f);
            Ui.pad(demoTag,13,5);demoTag.setBackground(Ui.bg(this,Ui.alpha(p.onSurface,.12f),24));
            head.addView(demoTag,new LinearLayout.LayoutParams(WRAP,WRAP));Ui.gap(head,compact ? 8 : 14);
        }
        avatar = new CallArt.Avatar(this, p, true);
        int size = compact ? 106 : Math.min(212, Math.max(146, width/2));
        head.addView(avatar,new LinearLayout.LayoutParams(dp(size),dp(size)));
        Ui.gap(head,compact ? 6 : 15);
        who = label("",compact ? 28 : 36,p.onSurface);
        who.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        who.setMaxLines(2); who.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(who,new LinearLayout.LayoutParams(BOTH,WRAP));
        updateIdentity(c);
        Ui.gap(head,compact ? 7 : 12);
        LinearLayout kind = Ui.row(this);kind.setGravity(Gravity.CENTER);
        CallArt.Glyph glyph = new CallArt.Glyph(this, video ? CallArt.VIDEO : CallArt.ANSWER, .9f);
        glyph.setColor(p.onSurfaceVariant);kind.addView(glyph,dp(19),dp(19));
        TextView type = label(video ? "LINE ビデオ通話" : "LINE 音声通話",17,p.onSurfaceVariant);
        type.setLetterSpacing(.025f);type.setPadding(dp(7),0,0,0);kind.addView(type);
        head.addView(kind);
        if (wide) shell.addView(head,new LinearLayout.LayoutParams(0,WRAP,1));
        else { Ui.add(shell,head); flex(shell,20,2f); }
        LinearLayout controls = stack();
        muteButton = Ui.row(this);muteButton.setGravity(Gravity.CENTER);muteButton.setMinimumHeight(dp(48));
        Ui.pad(muteButton,18,8);muteButton.setBackground(ripple(p.secondaryContainer,40));
        muteIcon = new CallArt.Glyph(this,CallArt.SILENT,1f);muteIcon.setColor(p.onSecondaryContainer);muteButton.addView(muteIcon,dp(20),dp(20));
        muteText = label("消音",15,p.onSecondaryContainer);muteText.setPadding(dp(7),0,0,0);muteButton.addView(muteText);
        muteButton.setContentDescription("補助着信音を消音");muteButton.setFocusable(true);
        muteButton.setOnClickListener(v -> silence());
        int maxControls = Math.min(412,Math.max(220,(width-2*pad)/(wide ? 2 : 1)));
        if (slider) {
            LinearLayout tools = Ui.row(this);
            tools.setGravity(Gravity.CENTER);
            LinearLayout decline = Ui.row(this);decline.setGravity(Gravity.CENTER);
            decline.setMinimumHeight(dp(48));decline.setFocusable(true);
            Ui.pad(decline,10,8); Ui.pad(muteButton,10,8);
            String text = canDecline ? "拒否" : "閉じる";
            decline.setContentDescription(canDecline ? text : "補助画面を閉じる");
            decline.setBackground(ripple(canDecline ? Palette.DECLINE : p.surfaceContainerHighest,40));
            CallArt.Glyph declineIcon = new CallArt.Glyph(this,canDecline ? CallArt.DECLINE : CallArt.CLOSE,1);
            declineIcon.setColor(canDecline ? Color.WHITE : p.onSurface);
            decline.addView(declineIcon,dp(23),dp(23));
            TextView actionLabel = label(text,15,canDecline ? Color.WHITE : p.onSurface);
            actionLabel.setPadding(dp(7),0,0,0);decline.addView(actionLabel);
            decline.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (demo || !canDecline) closeScreen(); else action(true);
            });
            tools.addView(decline,new LinearLayout.LayoutParams(0,WRAP,1));
            tools.addView(new View(this),dp(16),1);
            tools.addView(muteButton,new LinearLayout.LayoutParams(0,WRAP,1));
            controls.addView(tools,new LinearLayout.LayoutParams(dp(Math.min(maxControls,264)),WRAP));
            Ui.gap(controls,compact?21:34);
            SwipeAnswer swipe = new SwipeAnswer(this,p,video,compact,v -> {
                if (demo) finish(); else action(false);
            });
            controls.addView(swipe,new LinearLayout.LayoutParams(dp(maxControls),WRAP));
        } else {
            controls.addView(muteButton,new LinearLayout.LayoutParams(WRAP,WRAP));
            Ui.gap(controls,compact ? 23 : 48);
            LinearLayout actions = Ui.row(this); actions.setGravity(Gravity.TOP);
            int d = compact || width < 345 ? 70 : 80;
            actions.addView(control(canDecline ? CallArt.DECLINE : CallArt.CLOSE,
                    canDecline ? "拒否" : "画面を閉じる",canDecline ? Palette.DECLINE : p.surfaceContainerHighest,canDecline ? Color.WHITE : p.onSurface,d,
                    v -> { if (demo || !canDecline) closeScreen(); else action(true); }),
                    new LinearLayout.LayoutParams(0,WRAP,1));
            actions.addView(control(!canAnswer ? CallArt.OPEN : video ? CallArt.VIDEO : CallArt.ANSWER,
                    canAnswer ? "応答" : "LINEを開く",Palette.ANSWER,Color.WHITE,d,
                    v -> { if (demo) finish(); else action(false); }),
                    new LinearLayout.LayoutParams(0,WRAP,1));
            controls.addView(actions,new LinearLayout.LayoutParams(dp(maxControls),WRAP));
        }
        if (muted) markMuted();
        if (!canDecline || !canAnswer) {
            Ui.gap(controls,16);
            controls.addView(label(!canAnswer ? "LINEで着信に応答できます" : "画面を閉じても着信は続きます",13,p.onSurfaceVariant));
        }
        if (wide) shell.addView(controls,new LinearLayout.LayoutParams(0,WRAP,1));
        else {Ui.add(shell,controls);flex(shell,compact? 5 : 25,.64f);}
        setContentView(root);
    }
    private LinearLayout control(int icon, String title, int color, int ink, int diameter, View.OnClickListener action) {
        LinearLayout target = stack();
        CallArt.Glyph symbol = new CallArt.Glyph(this,icon,.50f);
        symbol.setColor(ink);
        symbol.setBackground(ripple(color,diameter/2));
        symbol.setElevation(dp(4));
        symbol.setFocusable(true);symbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        symbol.setContentDescription(title);symbol.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);action.onClick(v);
        });
        target.addView(symbol,new LinearLayout.LayoutParams(dp(diameter),dp(diameter)));
        Ui.gap(target,10);
        TextView caption = label(title,16,p.onSurface);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        caption.setOnClickListener(v -> symbol.performClick());target.addView(caption);
        return target;
    }
    private void markMuted() {
        muted=true;
        if(muteButton==null) return;
        muteIcon.setKind(CallArt.TICK);muteText.setText(slider ? "消音済み" : "補助音を消音済み");
        muteButton.setContentDescription("補助音を消音済み");muteButton.setEnabled(false);
        muteButton.setAlpha(.84f);
    }
    private void silence() {
        if(!demo) BridgeService.silence(token);
        markMuted();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (!demo && (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP
                || key == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) silence();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    private void closeScreen() {
        if (!demo) BridgeService.dismiss(token);
        finish();
    }
    private void action(boolean reject) {
        if (busy || demo) return;
        BridgeService.CallData c = BridgeService.current;
        if (c == null || c.token != token) { finish(); return; }
        busy = true;
        long selectedToken = token;
        PendingIntent selected = reject ? c.decline : (canAnswer ? c.answer : c.open);
        boolean opening = !reject && !canAnswer;
        if (DisplayPolicy.unlockFirst(deviceLocked(), opening, reject ? c.declineAuth : c.answerAuth))
            unlock(selectedToken, selected, opening, reject);
        else dispatch(selectedToken, selected, opening, reject);
    }
    private boolean deviceLocked() { return getSystemService(KeyguardManager.class).isDeviceLocked(); }
    private void unlock(long selectedToken, PendingIntent selected, boolean opening, boolean reject) {
        getSystemService(KeyguardManager.class).requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { dispatch(selectedToken, selected, opening, reject); }
            @Override public void onDismissCancelled() { if(token == selectedToken) busy=false; }
            @Override public void onDismissError() {
                if(token != selectedToken) return;
                busy=false;Toast.makeText(CallActivity.this,"ロックを解除してから操作してください",Toast.LENGTH_SHORT).show();
            }
        });
    }
    private void openLine() {
        Intent launch=getPackageManager().getLaunchIntentForPackage(BridgeService.LINE);
        if(launch==null)throw new IllegalStateException();
        startActivity(launch);
    }
    private void dispatch(long selectedToken, PendingIntent selected, boolean opening, boolean reject) {
        if (token != selectedToken || isFinishing() || isDestroyed() || demo) return;
        BridgeService.CallData c=BridgeService.current;
        if(c==null || c.token!=token){finish();return;}
        PendingIntent latest=reject ? c.decline : (opening ? c.open : c.answer);
        if (!java.util.Objects.equals(selected,latest)) {
            busy=false;
            Toast.makeText(this,"着信の状態が変わりました。もう一度操作してください",Toast.LENGTH_SHORT).show();
            return;
        }
        boolean onLock=deviceLocked();
        BridgeService.releaseSound(token);
        try {
            if(selected!=null && BridgeService.LINE.equals(selected.getCreatorPackage())) {
                ActivityOptions op=ActivityOptions.makeBasic();
                if(Build.VERSION.SDK_INT>=34)op.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                selected.send(this,0,null,null,null,null,op.toBundle());
            } else if(opening) openLine();
            else throw new IllegalStateException();
        } catch(Exception ex) {
            if(onLock){unlock(selectedToken,selected,opening,reject);return;}
            Toast.makeText(this,"LINE本体から操作してください",Toast.LENGTH_LONG).show();
            if(!reject) try { openLine(); } catch(RuntimeException ignored) {}
        }
        if(!onLock){closeScreen();return;}
        // Stay over the lock screen until LINE takes the call; "check" then closes this screen.
        handler.postDelayed(()->{
            if(token!=selectedToken || isFinishing() || isDestroyed())return;
            BridgeService.CallData now=BridgeService.current;
            if(DisplayPolicy.unlockAfter(now!=null && now.token==selectedToken,front))unlock(selectedToken,selected,opening,reject);
            else closeScreen();
        },DisplayPolicy.LOCK_WAIT);
    }
    @Override public void onBackPressed(){closeScreen();}
    @Override protected void onDestroy(){handler.removeCallbacks(check);super.onDestroy();}
}

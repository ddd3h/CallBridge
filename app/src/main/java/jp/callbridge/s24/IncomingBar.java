package jp.callbridge.s24;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A bounded incoming call surface. All call operations stay in BridgeService. */
final class IncomingBar {
    private static final int TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    private final Context ctx;
    private final WindowManager wm;
    private final KeyguardManager keyguard;
    private final PowerManager power;
    private View bar;
    private String label;
    private long token;
    private int width, controls, density;
    private float fontScale;

    IncomingBar(Context service) {
        Context window = service;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Display display = service.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                if (display != null) window = service.createDisplayContext(display).createWindowContext(TYPE, null);
            } catch (RuntimeException unavailable) { window = service; }
        }
        ctx = window;
        wm = ctx.getSystemService(WindowManager.class);
        keyguard = service.getSystemService(KeyguardManager.class);
        power = service.getSystemService(PowerManager.class);
    }

    private boolean unlocked() {
        return keyguard != null && power != null && power.isInteractive()
                && !keyguard.isKeyguardLocked() && !keyguard.isDeviceLocked();
    }

    boolean mounted(){return bar!=null && bar.getParent()!=null && unlocked();}

    boolean visible() {
        return bar != null && bar.isAttachedToWindow() && bar.isShown() && unlocked();
    }

    void hide() {
        View old = bar;
        bar = null;
        label = null;
        token = 0;
        if (old != null) {
            old.setVisibility(View.GONE);
            try { wm.removeViewImmediate(old); } catch (RuntimeException alreadyRemoved) { /* window invalidated */ }
        }
    }

    private int dp(int value) { return Ui.dp(ctx, value); }

    void sync(BridgeService.CallData data) {
        try {
            if (data == null || wm == null || !unlocked() || !Settings.canDrawOverlays(ctx)) {
                hide();
                return;
            }
            String next = Prefs.displayName(ctx, data.name, false);
            if (next.isEmpty()) next = "LINE着信";
            int options = (data.answer != null ? 1 : 0) | (data.decline != null ? 2 : 0) | (data.video ? 4 : 0);
            int available = Build.VERSION.SDK_INT >= 30 ? wm.getCurrentWindowMetrics().getBounds().width()
                    : ctx.getResources().getDisplayMetrics().widthPixels;
            int w = Math.min(dp(452), available - dp(24));
            if (w < dp(228)) { hide(); return; }
            int dpi = ctx.getResources().getConfiguration().densityDpi;
            float scale = ctx.getResources().getConfiguration().fontScale;
            if (bar != null && bar.isAttachedToWindow() && token == data.token && width == w
                    && controls == options && next.equals(label) && dpi == density && scale == fontScale) return;
            hide();
            token = data.token;
            label = next;
            width = w;
            controls = options;
            density = dpi;
            fontScale = scale;
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(w,
                    WindowManager.LayoutParams.WRAP_CONTENT, TYPE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_SECURE, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            p.y = dp(8);
            if (Build.VERSION.SDK_INT >= 30) {
                p.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                p.setFitInsetsIgnoringVisibility(true);
            }
            p.setTitle("Call Bridge");
            bar = build(data, next);
            if (!unlocked()) { hide(); return; }
            wm.addView(bar, p);
        } catch (RuntimeException invalidWindow) { hide(); }
    }

    private void bind(View view, long id, String action, String description) {
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        view.setContentDescription(description);
        view.setFocusable(true);
        view.setFilterTouchesWhenObscured(true);
        view.setOnClickListener(v -> {
            if (id == token && visible() && v.isAttachedToWindow() && Settings.canDrawOverlays(ctx))
                BridgeService.barAction(id, action);
        });
    }

    private TextView line(String s, int size, int color, boolean bold) {
        TextView t = Ui.text(ctx, s, size, color, bold);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    private View build(BridgeService.CallData data, String name) {
        LinearLayout row = Ui.row(ctx);
        row.setPadding(dp(16),dp(11),dp(12),dp(11));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff193c51,0xff122a40,0xff101e32});
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), 0x405b98b2);
        row.setBackground(bg);
        LinearLayout info = Ui.col(ctx);
        info.setMinimumHeight(dp(50));
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(0,0,dp(8),0);
        Ui.add(info,line(name,19,Color.WHITE,true));
        Ui.gap(info,4);
        String type = data.video ? "LINE ビデオ通話" : "LINE 音声通話";
        Ui.add(info,line(type,13,0xffb6e7ed,false));
        bind(info,data.token,"open",name+"、"+type+"、着信画面を開く");
        row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        boolean decline = data.decline != null, answer = data.answer != null;
        button(row,data.token,decline ? "decline" : "close",decline ? "拒否" : "補助表示を閉じる",
                decline ? CallArt.DECLINE : CallArt.CLOSE,decline ? 0xffe54656 : 0xff48617a);
        row.addView(new View(ctx),dp(10),1);
        button(row,data.token,answer ? "answer" : "line",answer ? "応答" : "LINEを開く",
                !answer ? CallArt.OPEN : data.video ? CallArt.VIDEO : CallArt.ANSWER,0xff109c69);
        return row;
    }

    private void button(LinearLayout row,long id,String action,String title,int glyph,int fill) {
        CallArt.Glyph icon = new CallArt.Glyph(ctx,glyph,.53f);
        icon.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),
                Ui.bg(ctx,fill,25),Ui.bg(ctx,Color.WHITE,25)));
        bind(icon,id,action,title);
        row.addView(icon,dp(50),dp(50));
    }
}

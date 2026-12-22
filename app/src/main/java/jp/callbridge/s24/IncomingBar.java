package jp.callbridge.s24;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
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
import android.widget.FrameLayout;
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
    private CallArt.Avatar avatar;
    private String label;
    private long token;
    private int width, controls, density;
    private float fontScale;
    private Runnable demoClosed;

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
        avatar = null;
        label = null;
        token = 0;
        demoClosed = null;
        if (old != null) {
            old.setVisibility(View.GONE);
            try { wm.removeViewImmediate(old); } catch (RuntimeException alreadyRemoved) { /* window invalidated */ }
        }
    }

    private int dp(int value) { return Ui.dp(ctx, value); }

    private int barWidth() {
        int available = Build.VERSION.SDK_INT >= 30 ? wm.getCurrentWindowMetrics().getBounds().width()
                : ctx.getResources().getDisplayMetrics().widthPixels;
        return Math.min(dp(452), available - dp(24));
    }

    private WindowManager.LayoutParams params(int w, boolean demo) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w,
                WindowManager.LayoutParams.WRAP_CONTENT, TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | (demo ? 0 : WindowManager.LayoutParams.FLAG_SECURE), PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = dp(4);
        if (Build.VERSION.SDK_INT >= 30) {
            p.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            p.setFitInsetsIgnoringVisibility(true);
        }
        p.setTitle("Call Bridge");
        return p;
    }

    void sync(BridgeService.CallData data) {
        try {
            if (data == null || wm == null || !unlocked() || !Settings.canDrawOverlays(ctx)) {
                hide();
                return;
            }
            String identity = Prefs.displayName(ctx, data.name, false);
            String next = identity.isEmpty() ? "LINE着信" : identity;
            Bitmap photo = Prefs.showPhoto(ctx, false) ? data.photo : null;
            int options = (data.answer != null ? 1 : 0) | (data.decline != null ? 2 : 0) | (data.video ? 4 : 0);
            int w = barWidth();
            if (w < dp(228)) { hide(); return; }
            int dpi = ctx.getResources().getConfiguration().densityDpi;
            float scale = ctx.getResources().getConfiguration().fontScale;
            if (bar != null && bar.isAttachedToWindow() && token == data.token && width == w
                    && controls == options && next.equals(label) && dpi == density && scale == fontScale) {
                avatar.setPhoto(photo);
                return;
            }
            hide();
            token = data.token;
            label = next;
            width = w;
            controls = options;
            density = dpi;
            fontScale = scale;
            bar = build(next, CallArt.initial(identity), data.video, data.answer != null, data.decline != null, data.token, false);
            avatar.setPhoto(photo);
            if (!unlocked()) { hide(); return; }
            wm.addView(bar, params(w, false));
        } catch (RuntimeException invalidWindow) { hide(); }
    }

    /** A sample bar for the settings screen. Its buttons only close it; nothing reaches BridgeService. */
    boolean demo(String identity, Runnable closed) {
        try {
            if (wm == null || !unlocked() || !Settings.canDrawOverlays(ctx)) return false;
            int w = barWidth();
            if (w < dp(228)) return false;
            hide();
            String name = identity.isEmpty() ? "LINE着信" : identity;
            label = name;
            width = w;
            demoClosed = closed;
            bar = build(name, CallArt.initial(identity), false, true, true, 0, true);
            wm.addView(bar, params(w, true));
            return true;
        } catch (RuntimeException invalidWindow) { hide(); return false; }
    }

    private void bind(View view, long id, String action, String description, boolean demo) {
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        view.setContentDescription(description);
        view.setFocusable(true);
        view.setFilterTouchesWhenObscured(true);
        view.setOnClickListener(v -> {
            if (demo) {
                Runnable closed = demoClosed;
                hide();
                if (closed != null) closed.run();
                return;
            }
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

    private View build(String name, String initial, boolean video, boolean answer, boolean decline, long id, boolean demo) {
        Palette p = Palette.of(ctx);
        FrameLayout frame = new FrameLayout(ctx);
        frame.setPadding(dp(8), dp(4), dp(8), dp(12)); // room for the card's shadow
        frame.setClipToPadding(false);
        LinearLayout row = Ui.row(ctx);
        row.setPadding(dp(12), dp(10), dp(10), dp(10));
        row.setBackground(Ui.bg(ctx, p.surfaceContainerHigh, 28));
        row.setElevation(dp(6));
        avatar = new CallArt.Avatar(ctx, p, false);
        avatar.setInitial(initial);
        row.addView(avatar, dp(40), dp(40));
        LinearLayout info = Ui.col(ctx);
        info.setMinimumHeight(dp(48));
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(dp(12), 0, dp(8), 0);
        TextView who = line(name, 17, p.onSurface, false);
        who.setTypeface(Ui.MEDIUM);
        Ui.add(info, who);
        Ui.gap(info, 3);
        String type = video ? "LINE ビデオ通話" : "LINE 音声通話";
        Ui.add(info, line(type, 13, p.onSurfaceVariant, false));
        bind(info, id, "open", name + "、" + type + "、着信画面を開く", demo);
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        button(row, id, decline ? "decline" : "close", decline ? "拒否" : "補助表示を閉じる",
                decline ? CallArt.DECLINE : CallArt.CLOSE, decline ? Palette.DECLINE : p.surfaceContainerHighest,
                decline ? Color.WHITE : p.onSurface, demo);
        row.addView(new View(ctx), dp(8), 1);
        button(row, id, answer ? "answer" : "line", answer ? "応答" : "LINEを開く",
                !answer ? CallArt.OPEN : video ? CallArt.VIDEO : CallArt.ANSWER, Palette.ANSWER, Color.WHITE, demo);
        frame.addView(row, new FrameLayout.LayoutParams(-1, -2));
        return frame;
    }

    private void button(LinearLayout row, long id, String action, String title, int glyph, int fill, int ink, boolean demo) {
        CallArt.Glyph icon = new CallArt.Glyph(ctx, glyph, .5f);
        icon.setColor(ink);
        icon.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),
                Ui.bg(ctx, fill, 24), Ui.bg(ctx, Color.WHITE, 24)));
        bind(icon, id, action, title, demo);
        row.addView(icon, dp(48), dp(48));
    }
}

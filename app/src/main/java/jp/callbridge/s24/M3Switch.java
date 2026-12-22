package jp.callbridge.s24;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import android.widget.Switch;

/** Material 3 switch: a 52×32dp track; the thumb is 16dp off, 24dp on and 28dp while pressed. */
final class M3Switch extends View implements Checkable {
    interface Listener { void changed(boolean on); }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tick=new Path();
    private final Palette p;
    private boolean checked;
    private float progress;
    private ValueAnimator motion;
    private Listener listener;

    M3Switch(Context c,Palette palette,boolean on){
        super(c);p=palette;checked=on;progress=on?1:0;
        setClickable(true);setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        if(Build.VERSION.SDK_INT>=30)setStateDescription(on?"オン":"オフ");
    }
    void setListener(Listener l){listener=l;}
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    @Override protected void onMeasure(int w,int h){
        setMeasuredDimension(resolveSize(Math.round(dp(52)),w),resolveSize(Math.round(dp(48)),h));
    }
    @Override public boolean isChecked(){return checked;}
    @Override public void toggle(){setChecked(!checked);}
    /** Changes the state and tells the listener, like the platform Switch. */
    @Override public void setChecked(boolean on){
        if(on==checked)return;
        checked=on;
        if(motion!=null)motion.cancel();
        if(isLaidOut()){
            motion=ValueAnimator.ofFloat(progress,on?1:0).setDuration(150);
            motion.addUpdateListener(a->{progress=(float)a.getAnimatedValue();invalidate();});
            motion.start();
        }else{progress=on?1:0;invalidate();}
        if(Build.VERSION.SDK_INT>=30)setStateDescription(on?"オン":"オフ");
        if(listener!=null)listener.changed(on);
    }
    @Override public boolean performClick(){toggle();return super.performClick();}
    @Override public void setEnabled(boolean enabled){super.setEnabled(enabled);setAlpha(enabled?1f:.38f);}
    @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
    @Override protected void onDraw(Canvas c){
        float w=dp(52),h=dp(32),left=(getWidth()-w)/2f,top=(getHeight()-h)/2f,t=progress;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Tones.mix(p.surfaceContainerHighest,p.primary,t));
        c.drawRoundRect(left,top,left+w,top+h,h/2,h/2,paint);
        if(t<1){
            float s=dp(1);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
            paint.setColor(Ui.alpha(p.outline,1-t));
            c.drawRoundRect(left+s,top+s,left+w-s,top+h-s,h/2-s,h/2-s,paint);
        }
        float size=isPressed()?28:16+8*t, cx=left+dp(16+20*t), cy=top+h/2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Tones.mix(p.outline,p.onPrimary,t));
        c.drawCircle(cx,cy,dp(size)/2,paint);
        if(t>0){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(Ui.alpha(p.onPrimaryContainer,t));
            tick.reset();tick.moveTo(cx-dp(5),cy);tick.lineTo(cx-dp(1.5f),cy+dp(3.5f));tick.lineTo(cx+dp(5),cy-dp(3.5f));
            c.drawPath(tick,paint);
        }
    }
    @Override public CharSequence getAccessibilityClassName(){return Switch.class.getName();}
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);info.setCheckable(true);info.setChecked(checked);
    }
    @Override protected void onDetachedFromWindow(){if(motion!=null)motion.cancel();super.onDetachedFromWindow();}
}

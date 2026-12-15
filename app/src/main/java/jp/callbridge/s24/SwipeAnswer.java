package jp.callbridge.s24;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A drag action for touch, with a standard button action for TalkBack and keyboards. */
final class SwipeAnswer extends FrameLayout {
    private final View knob;
    private final TextView prompt;
    private final int inset;
    private int pointer = -1;
    private float start;
    SwipeAnswer(Context c,boolean video,boolean small,OnClickListener answer) {
        super(c);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setFocusable(true);setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(video?"ビデオ通話に応答":"音声通話に応答");
        setOnClickListener(answer);
        int d=Ui.dp(c,small?56:62);
        inset=Ui.dp(c,6);
        setMinimumHeight(d+inset*2);
        GradientDrawable track=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x5035c0a2,0x3459acb5,0x27ffffff});
        track.setCornerRadius(d);track.setStroke(Ui.dp(c,1),0x45d6fff9);
        setBackground(track);
        prompt=new TextView(c);
        prompt.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        prompt.setText("スライドで応答  →");
        prompt.setGravity(Gravity.CENTER);
        prompt.setMaxLines(1);
        prompt.setTextColor(0xfff1fffc);
        prompt.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,TypedValue.COMPLEX_UNIT_SP);
        LayoutParams lp=new LayoutParams(LayoutParams.MATCH_PARENT,d,Gravity.CENTER_VERTICAL);
        lp.leftMargin=d+inset*2;lp.rightMargin=Ui.dp(c,14);
        addView(prompt,lp);
        knob=new CallArt.Glyph(c,video?CallArt.VIDEO:CallArt.ANSWER,.5f);
        knob.setBackground(Ui.bg(c,0xff16b875,(int)Math.ceil(d/c.getResources().getDisplayMetrics().density)));
        knob.setElevation(Ui.dp(c,3));
        LayoutParams k=new LayoutParams(d,d,Gravity.LEFT|Gravity.CENTER_VERTICAL);
        k.leftMargin=inset;addView(knob,k);
    }
    @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
    private void reset() {
        pointer=-1;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        knob.animate().translationX(0).setInterpolator(new DecelerateInterpolator()).setDuration(180).start();
        prompt.animate().alpha(1).setDuration(180).start();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if(!isEnabled())return false;
        int type=e.getActionMasked();
        if(type==MotionEvent.ACTION_DOWN){
            if(e.getX()>knob.getRight()+inset)return false;
            pointer=e.getPointerId(0);start=e.getX();
            knob.animate().cancel();prompt.animate().cancel();
            knob.setTranslationX(0);prompt.setAlpha(1);
            getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        if(pointer<0)return false;
        int index=e.findPointerIndex(pointer);
        if(type==MotionEvent.ACTION_CANCEL || type==MotionEvent.ACTION_POINTER_DOWN
                || index<0 || e.getPointerCount()!=1 || e.getY(index)<-inset*2 || e.getY(index)>getHeight()+inset*2){
            reset();return true;
        }
        float travel=Math.max(1,getWidth()-knob.getWidth()-2*inset);
        float dx=Math.min(travel,Math.max(0,e.getX(index)-start));
        if(type==MotionEvent.ACTION_MOVE || type==MotionEvent.ACTION_UP){
            knob.setTranslationX(dx);prompt.setAlpha(Math.max(0,1-dx*2.5f/travel));
        }
        if(type==MotionEvent.ACTION_UP){
            reset();
            if(dx>=travel*.80f)performClick();
        }
        return true;
    }
    @Override public boolean performClick(){
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        return super.performClick();
    }
    @Override protected void onDetachedFromWindow() {
        pointer=-1;knob.animate().cancel();prompt.animate().cancel();super.onDetachedFromWindow();
    }
}

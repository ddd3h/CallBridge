package jp.callbridge.s24;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class Ui {
    private Ui(){}
    static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable bg(Context c,int fill,int radius){GradientDrawable g=new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c,radius)); return g;}
    /** A rounded rectangle with its own radius (dp) for each corner. */
    static GradientDrawable shape(Context c,int fill,float tl,float tr,float br,float bl){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);
        float a=dp(c,tl),b=dp(c,tr),d=dp(c,br),e=dp(c,bl);
        g.setCornerRadii(new float[]{a,a,b,b,d,d,e,e});
        return g;
    }
    static RippleDrawable ripple(Context c,int fill,int ink,float radius){return ripple(c,fill,ink,radius,radius,radius,radius);}
    static RippleDrawable ripple(Context c,int fill,int ink,float tl,float tr,float br,float bl){
        return new RippleDrawable(ColorStateList.valueOf(ink),shape(c,fill,tl,tr,br,bl),shape(c,0xffffffff,tl,tr,br,bl));
    }
    /** The colour with its alpha replaced by a (0–1). */
    static int alpha(int color,float a){return (Math.round(Math.max(0,Math.min(1,a))*255)<<24)|(color&0x00ffffff);}
    static LinearLayout col(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c); t.setText(s); t.setTextColor(color);t.setTextSize(size); if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setLineSpacing(dp(c,3),1f);return t;}
    static void gap(LinearLayout l,int height){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),height)));}
    static void pad(View v,int x,int y){v.setPadding(dp(v.getContext(),x),dp(v.getContext(),y),dp(v.getContext(),x),dp(v.getContext(),y));}
    /** A full-pill Material 3 button. Give it a 56dp height: long or enlarged labels shrink to stay on one line. */
    static Button button(Context c,String title,int fill,int ink){
        Button b=new Button(c);b.setText(title);b.setTextSize(16);b.setAllCaps(false);b.setTypeface(MEDIUM);
        b.setTextColor(ink);b.setStateListAnimator(null);b.setBackground(ripple(c,fill,alpha(ink,.16f),28));
        b.setMinHeight(dp(c,56));b.setMinimumHeight(dp(c,56));pad(b,12,10);b.setMaxLines(1);
        b.setAutoSizeTextTypeUniformWithConfiguration(dp(c,11),Math.round(b.getTextSize()),1,TypedValue.COMPLEX_UNIT_PX);
        return b;
    }
    static Button filled(Context c,Palette p,String title){return button(c,title,p.primary,p.onPrimary);}
    static Button tonal(Context c,Palette p,String title){return button(c,title,p.secondaryContainer,p.onSecondaryContainer);}
    /** A pill-shaped status label with a coloured dot in front. */
    static TextView chip(Context c,String s,int fill,int ink,int dot){
        TextView t=text(c,s,14,ink,false);t.setTypeface(MEDIUM);t.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable mark=new GradientDrawable();mark.setShape(GradientDrawable.OVAL);mark.setColor(dot);mark.setSize(dp(c,8),dp(c,8));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(mark,null,null,null);t.setCompoundDrawablePadding(dp(c,8));
        t.setBackground(bg(c,fill,16));pad(t,12,6);
        return t;
    }
    static void chipDot(TextView chip,int dot){((GradientDrawable)chip.getCompoundDrawablesRelative()[0]).setColor(dot);}
    static void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    /** Lets the content scroll behind translucent strips, so the status bar and navigation buttons stay readable. */
    static FrameLayout underSystemBars(ScrollView scroll,int surface){
        Context c=scroll.getContext();FrameLayout root=new FrameLayout(c);
        root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        if(Build.VERSION.SDK_INT<30)return root; // the system keeps the content between the bars
        View top=new View(c), bottom=new View(c);
        top.setBackgroundColor(alpha(surface,.92f));bottom.setBackgroundColor(alpha(surface,.92f));
        root.addView(top,new FrameLayout.LayoutParams(-1,0,Gravity.TOP));
        root.addView(bottom,new FrameLayout.LayoutParams(-1,0,Gravity.BOTTOM));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            top.getLayoutParams().height=insets.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout()).top;
            // Zero with gesture navigation, the height of the bar with three buttons.
            bottom.getLayoutParams().height=insets.getInsets(WindowInsets.Type.tappableElement()).bottom;
            v.requestLayout();
            return insets;
        });
        return root;
    }
    static void safeInsets(View view){
        int l=view.getPaddingLeft(),t=view.getPaddingTop(),r=view.getPaddingRight(),b=view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(l+i.left,t+i.top,r+i.right,b+i.bottom);
            }
            return insets;
        });
        view.requestApplyInsets();
    }
}

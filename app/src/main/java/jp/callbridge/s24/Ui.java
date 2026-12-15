package jp.callbridge.s24;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
final class Ui {
    static final int BG=0xff0d1924, PANEL=0xff182b38, TEXT=0xfff3f8f7, SUB=0xffa9c1c8, MINT=0xff75e4c6, RED=0xfff6a4a6, INK=0xff0e292b;
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable bg(Context c,int fill,int radius){GradientDrawable g=new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c,radius)); return g;}
    static LinearLayout col(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static TextView text(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c); t.setText(s); t.setTextColor(color);t.setTextSize(size); if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setLineSpacing(dp(c,3),1f);return t;}
    static void gap(LinearLayout l,int height){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),height)));}
    static void pad(View v,int x,int y){v.setPadding(dp(v.getContext(),x),dp(v.getContext(),y),dp(v.getContext(),x),dp(v.getContext(),y));}
    static Button button(Context c,String title,boolean primary){Button b=new Button(c);b.setText(title); b.setTextSize(15);b.setAllCaps(false);b.setTextColor(primary?INK:TEXT);b.setBackground(bg(c,primary?MINT:PANEL,18));b.setMinHeight(dp(c,54));pad(b,15,10);return b;}
    static void theme(Window w){w.setStatusBarColor(BG);w.setNavigationBarColor(BG);}
    static void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    static void safeInsets(View view){
        int l=view.getPaddingLeft(),t=view.getPaddingTop(),r=view.getPaddingRight(),b=view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
                v.setPadding(l+i.left,t+i.top,r+i.right,b+i.bottom);
            }
            return insets;
        });
        view.requestApplyInsets();
    }
}

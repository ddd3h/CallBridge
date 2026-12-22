package jp.callbridge.s24;

import android.app.Notification;
import android.app.Person;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;

/** Reads the caller's picture out of a call notification. It stays in memory and is never stored or sent. */
final class CallerPhoto {
    private static final int SIDE=512;
    final PhotoPolicy.Source source;
    private final Icon icon;
    private CallerPhoto(PhotoPolicy.Source source,Icon icon){this.source=source;this.icon=icon;}

    static CallerPhoto of(Notification n){
        Icon person=null;
        Bundle ex=n.extras;
        if(ex!=null && Build.VERSION.SDK_INT>=31){
            try{
                Person caller=ex.getParcelable(Notification.EXTRA_CALL_PERSON);
                if(caller!=null)person=caller.getIcon();
            }catch(RuntimeException ignored){}
        }
        Icon large=n.getLargeIcon();
        PhotoPolicy.Source source=PhotoPolicy.select(type(person),type(large));
        return new CallerPhoto(source,source==PhotoPolicy.Source.PERSON?person:source==PhotoPolicy.Source.LARGE_ICON?large:null);
    }
    private static int type(Icon icon){return icon==null?0:icon.getType();}

    /** The centre square of the picture, at most 512 pixels wide; null when there is none or it cannot be drawn. */
    Bitmap load(Context c){
        if(icon==null)return null;
        try{
            Drawable d=icon.loadDrawable(c);
            if(d==null)return null;
            int[] box=PhotoPolicy.crop(d.getIntrinsicWidth(),d.getIntrinsicHeight());
            if(box==null)return null;
            int side=Math.min(SIDE,box[2]);
            float scale=side/(float)box[2];
            Bitmap out=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(out);
            canvas.scale(scale,scale);
            canvas.translate(-box[0],-box[1]);
            if(d instanceof AdaptiveIconDrawable){
                // Draw the layers without the launcher's icon mask; the avatar cuts its own circle.
                AdaptiveIconDrawable layers=(AdaptiveIconDrawable)d;
                int extra=Math.round(box[2]*AdaptiveIconDrawable.getExtraInsetFraction());
                for(Drawable layer:new Drawable[]{layers.getBackground(),layers.getForeground()}){
                    if(layer==null)continue;
                    layer.setBounds(-extra,-extra,box[2]+extra,box[2]+extra);
                    layer.draw(canvas);
                }
            }else{
                d.setBounds(0,0,d.getIntrinsicWidth(),d.getIntrinsicHeight());
                d.draw(canvas);
            }
            return out;
        }catch(RuntimeException | OutOfMemoryError unreadable){return null;}
    }

    /** For the diagnostic text: whether there is a picture, not what it shows. */
    static String describe(PhotoPolicy.Source source,boolean loaded){
        switch(source){
            case NONE: return "なし";
            case UNSUPPORTED: return "あり（対応していない形式）";
            default: return loaded?"あり":"あり（読み取れませんでした）";
        }
    }
}

package jp.callbridge.s24;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.widget.FrameLayout;

/** Locally drawn call artwork. The only outside picture is the caller's photo, passed in by the caller. */
final class CallArt {
    private CallArt() {}
    static final int ANSWER=0, DECLINE=1, CLOSE=2, OPEN=3, VIDEO=4, SILENT=5, TICK=6;

    /** A dark wash tinted with the wallpaper colour, lighter at the top. */
    static final class Sky extends FrameLayout {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Palette p;
        private Shader base, glow;
        Sky(Context c,Palette palette) { super(c); p=palette; setWillNotDraw(false); }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            if(w<=0 || h<=0)return;
            base=new LinearGradient(0,0,0,h,new int[]{Tones.mix(p.surface,p.primaryContainer,.9),
                    Tones.mix(p.surface,p.primaryContainer,.35),p.surface},new float[]{0,.45f,1},Shader.TileMode.CLAMP);
            glow=new RadialGradient(w*.5f,h*.2f,Math.max(w,h)*.55f,Ui.alpha(p.primary,.22f),Ui.alpha(p.primary,0),Shader.TileMode.CLAMP);
        }
        private void layer(Canvas canvas,Shader shader){paint.setShader(shader);canvas.drawPaint(paint);}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(base==null)return;
            layer(canvas,base);layer(canvas,glow);
        }
    }

    /** The caller's photo in a circle; without one, their initial, or a person shape when there is no name either. */
    static final class Avatar extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Typeface face=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        private final Palette p;
        private final boolean halo;
        private String initial="";
        private Bitmap photo;
        private Shader photoShader;
        Avatar(Context c,Palette palette,boolean halo){
            super(c);p=palette;this.halo=halo;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void setInitial(String value){if(!initial.equals(value)){initial=value;invalidate();}}
        /** A square picture, or null to show the initial again. */
        void setPhoto(Bitmap value){
            if(photo==value)return;
            photo=value;photoShader=null;
            if(value!=null){
                photoShader=new BitmapShader(value,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
                Matrix fit=new Matrix();
                fit.setScale(160f/value.getWidth(),160f/value.getHeight());fit.postTranslate(-80,-80);
                photoShader.setLocalMatrix(fit);
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas c){
            c.save();
            c.translate(getWidth()*.5f,getHeight()*.5f);
            float k=Math.min(getWidth(),getHeight())/200f;c.scale(k,k);
            if(!halo)c.scale(1.25f,1.25f);
            paint.setShader(null);paint.setStyle(Paint.Style.FILL);
            if(halo){paint.setColor(Ui.alpha(p.primary,.16f));c.drawCircle(0,0,98,paint);}
            paint.setColor(p.primaryContainer);c.drawCircle(0,0,80,paint);
            paint.setColor(p.onPrimaryContainer);
            if(photoShader!=null){
                paint.setShader(photoShader);paint.setFilterBitmap(true);
                c.drawCircle(0,0,80,paint);
                paint.setShader(null);
            }else if(initial.isEmpty()){
                c.drawCircle(0,-20,23,paint);
                c.drawRoundRect(-45,14,45,50,36,32,paint);
            }else{
                paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(face);paint.setTextSize(72);
                float length=paint.measureText(initial);
                if(length>112)paint.setTextSize(72*112/length);
                c.drawText(initial,0,-(paint.ascent()+paint.descent())*.5f,paint);
            }
            c.restore();
        }
    }

    /** The first letter or digit of a shown name, upper-cased; empty when there is none. */
    static String initial(String identity){
        if(identity==null || identity.isEmpty() || !Character.isLetterOrDigit(identity.codePointAt(0)))return "";
        return new String(Character.toChars(Character.toUpperCase(identity.codePointAt(0))));
    }

    /** Small vector glyphs use a 32-unit coordinate space. */
    static final class Glyph extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        private int kind;
        private final float fraction;
        Glyph(Context c,int kind,float fraction){
            super(c);this.kind=kind;this.fraction=fraction;
            paint.setStrokeWidth(2.35f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(Color.WHITE);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void setKind(int value){kind=value;invalidate();}
        void setColor(int color){paint.setColor(color);invalidate();}
        @Override protected void onDraw(Canvas c){
            c.save();
            c.translate(getWidth()*.5f,getHeight()*.5f);
            float s=Math.min(getWidth(),getHeight())*fraction/32;c.scale(s,s);c.translate(-16,-16);
            paint.setStyle(Paint.Style.STROKE);path.reset();
            switch(kind){
                case ANSWER:
                    paint.setStyle(Paint.Style.FILL);
                    path.moveTo(3.4f,5.1f);
                    path.cubicTo(4.7f,3.7f,6.1f,2.9f,7.7f,2.8f);
                    path.cubicTo(8.5f,2.7f,9.3f,3.2f,9.8f,4.1f);
                    path.lineTo(12.6f,9.5f);path.quadTo(13.3f,10.9f,12.2f,12.1f);
                    path.lineTo(10.1f,14.1f);path.quadTo(13.1f,19.5f,18.2f,22f);
                    path.lineTo(20.4f,19.8f);path.quadTo(21.5f,18.7f,22.9f,19.5f);
                    path.lineTo(28,22.3f);path.quadTo(29.6f,23.2f,29.1f,25);
                    path.cubicTo(28.2f,28.4f,25.6f,30.1f,22.3f,29.2f);
                    path.cubicTo(13.4f,26.9f,5.3f,18.5f,2.9f,10.2f);
                    path.quadTo(2,7.1f,3.4f,5.1f);path.close();break;
                case DECLINE:
                    paint.setStyle(Paint.Style.FILL);
                    path.moveTo(1.6f,17.9f);path.cubicTo(4.6f,6.9f,27.4f,6.9f,30.4f,17.9f);
                    path.quadTo(31,20.2f,28.9f,21);path.lineTo(24.8f,22.3f);
                    path.quadTo(22.3f,23.1f,21.8f,20.7f);path.lineTo(21.1f,17.2f);
                    path.quadTo(16,15,10.9f,17.2f);path.lineTo(10.2f,20.7f);
                    path.quadTo(9.7f,23.1f,7.2f,22.3f);path.lineTo(3.1f,21);
                    path.quadTo(1,20.2f,1.6f,17.9f);path.close();break;
                case CLOSE:
                    path.moveTo(8,8);path.lineTo(24,24);path.moveTo(24,8);path.lineTo(8,24);break;
                case OPEN:
                    path.moveTo(7,25);path.lineTo(25,7);path.moveTo(9,7);path.lineTo(25,7);path.lineTo(25,23);break;
                case VIDEO:
                    paint.setStyle(Paint.Style.FILL);c.drawRoundRect(2,7,21,25,4,4,paint);
                    path.moveTo(23,13);path.lineTo(30,8);path.lineTo(30,24);path.lineTo(23,19);path.close();break;
                case SILENT:
                    path.moveTo(5,4);path.lineTo(28,27);
                    path.moveTo(13,5);path.quadTo(23,2,24,14);path.lineTo(24,17);
                    path.moveTo(8.7f,10);path.quadTo(8,11,8,16);path.quadTo(8,20,5,22);path.lineTo(20,22);
                    path.moveTo(13,26);path.quadTo(16,30,19,26);break;
                case TICK:
                    path.moveTo(5,17);path.lineTo(13,24);path.lineTo(27,8);break;
            }
            c.drawPath(path,paint);c.restore();
        }
    }
}

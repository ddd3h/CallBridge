package jp.callbridge.s24;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.widget.FrameLayout;

/** Locally drawn call artwork. No caller photos or other app assets are accessed. */
final class CallArt {
    private CallArt() {}
    static final int ANSWER=0, DECLINE=1, CLOSE=2, OPEN=3, VIDEO=4, SILENT=5, TICK=6;

    static final class Sky extends FrameLayout {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private Shader base, cyan, cobalt, dusk;
        Sky(Context c) { super(c); setWillNotDraw(false); }
        private Shader glow(float cx, float cy, float radius, int color) {
            return new RadialGradient(cx,cy,radius,color,color & 0x00ffffff,Shader.TileMode.CLAMP);
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            if(w<=0 || h<=0)return;
            base=new LinearGradient(0,0,w*.5f,h,new int[]{0xff142844,0xff15374f,0xff102033,0xff081320},
                    new float[]{0,.36f,.73f,1},Shader.TileMode.CLAMP);
            float scale=Math.max(w,h*.62f);
            cyan=glow(-.09f*w,h*.33f,.85f*scale,0xb329acac);
            cobalt=glow(1.15f*w,.51f*h,.88f*scale,0x9d4162c5);
            dusk=glow(w*.81f,-.08f*h,.66f*scale,0x555356b2);
        }
        private void layer(Canvas canvas,Shader shader){paint.setShader(shader);canvas.drawPaint(paint);}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            layer(canvas,base);layer(canvas,cyan);layer(canvas,cobalt);layer(canvas,dusk);
        }
    }

    static final class Avatar extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Shader halo=new RadialGradient(0,0,100,new int[]{0x3fc8fffb,0x30a7e7ff,0x0095e6ff},
                new float[]{0,.63f,1},Shader.TileMode.CLAMP);
        private final Shader core=new LinearGradient(-47,-78,45,74,
                new int[]{0xff9bdedc,0xff5094b4,0xff3d658e},null,Shader.TileMode.CLAMP);
        private final Shader outline=new LinearGradient(-62,-66,52,63,0xbaffffff,0x18ffffff,Shader.TileMode.CLAMP);
        private final Shader person=new LinearGradient(0,-47,0,70,0xffffffff,0x99ffffff,Shader.TileMode.CLAMP);
        private final Typeface face=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        private String initial="";
        Avatar(Context c){ super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void setInitial(String value){if(!initial.equals(value)){initial=value;invalidate();}}
        private void ring(Canvas c,float radius,float width,int color){
            paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);
            paint.setColor(color);c.drawCircle(0,0,radius,paint);
        }
        @Override protected void onDraw(Canvas c){
            c.save();
            c.translate(getWidth()*.5f,getHeight()*.5f);
            float k=Math.min(getWidth(),getHeight())/200f;c.scale(k,k);
            paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);
            paint.setShader(halo);c.drawCircle(0,0,100,paint);
            ring(c,92,.8f,0x33d6ebff);
            ring(c,82,1,0x60caf6ff);
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);paint.setShader(core);
            c.drawCircle(0,0,73,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setShader(outline);paint.setStrokeWidth(1.6f);
            c.drawCircle(0,0,73,paint);
            paint.setStyle(Paint.Style.FILL);
            if(initial.isEmpty()){
                paint.setShader(person);
                c.drawCircle(0,-18,21.5f,paint);
                c.drawRoundRect(-42,13,42,47,34,30,paint);
            }else{
                paint.setShader(null);paint.setColor(0xfff5ffff);paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(face);paint.setTextSize(68);
                float length=paint.measureText(initial);
                if(length>104)paint.setTextSize(68*104/length);
                c.drawText(initial,0,-(paint.ascent()+paint.descent())*.5f,paint);
            }
            c.restore();
        }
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

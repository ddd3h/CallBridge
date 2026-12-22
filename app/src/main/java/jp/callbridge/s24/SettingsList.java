package jp.callbridge.s24;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Android 16 style grouped settings: separate tiles, 24dp outer and 4dp inner corners, 2dp apart. */
final class SettingsList {
    private SettingsList(){}

    static final class Group {
        private final Context c;
        private final Palette p;
        private final LinearLayout box;
        private final List<Tile> tiles=new ArrayList<>();
        Group(LinearLayout page,Palette palette,String heading){
            c=page.getContext();p=palette;
            TextView h=Ui.text(c,heading,14,p.primary,false);
            h.setTypeface(Ui.MEDIUM);h.setAccessibilityHeading(true);
            h.setPadding(Ui.dp(c,16),Ui.dp(c,28),Ui.dp(c,16),Ui.dp(c,10));
            Ui.add(page,h);
            box=Ui.col(c);Ui.add(page,box);
        }
        Tile tile(String title,String detail){
            Tile t=new Tile(c,p,title,detail);
            if(!tiles.isEmpty())Ui.gap(box,2);
            tiles.add(t);Ui.add(box,t);
            for(int i=0;i<tiles.size();i++){
                float top=i==0?24:4, bottom=i==tiles.size()-1?24:4;
                tiles.get(i).setBackground(Ui.ripple(c,p.surfaceContainer,Ui.alpha(p.onSurface,.12f),top,top,bottom,bottom));
            }
            return t;
        }
        /** A row with a trailing switch bound to a preference. Tapping the row flips the switch. */
        Tile toggle(String title,String detail,String key,Runnable after){
            Tile t=tile(title,detail);
            t.toggle(Prefs.is(c,key)).setListener(on->{Prefs.set(c,key,on);after.run();});
            return t;
        }
        /** A row that opens something. ready: null = just opens, true = granted, false = needs setting. */
        Tile link(String title,String detail,Boolean ready,Runnable action){
            Tile t=tile(title,detail);
            t.trailing(ready==null?"開く":ready?"許可済み":"設定する",Boolean.TRUE.equals(ready)?p.onSurfaceVariant:p.primary);
            t.setOnClickListener(v->action.run());
            return t;
        }
    }

    static final class Tile extends LinearLayout {
        final TextView title, detail;
        private final Palette p;
        private TextView end;
        private M3Switch sw;
        Tile(Context c,Palette palette,String name,String body){
            super(c);p=palette;
            setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Ui.dp(c,64));
            setPadding(Ui.dp(c,20),Ui.dp(c,14),Ui.dp(c,16),Ui.dp(c,14));
            LinearLayout texts=Ui.col(c);
            title=Ui.text(c,name,16,p.onSurface,false);
            detail=Ui.text(c,"",14,p.onSurfaceVariant,false);
            detail.setPadding(0,Ui.dp(c,2),0,0);
            Ui.add(texts,title);Ui.add(texts,detail);
            setDetail(body);
            addView(texts,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
        }
        void setDetail(CharSequence s){detail.setText(s);detail.setVisibility(s==null||s.length()==0?GONE:VISIBLE);}
        M3Switch sw(){return sw;}
        M3Switch toggle(boolean on){
            sw=new M3Switch(getContext(),p,on);
            sw.setContentDescription(title.getText());
            LayoutParams lp=new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(Ui.dp(getContext(),12));
            addView(sw,lp);
            setOnClickListener(v->{if(sw.isEnabled())sw.toggle();});
            return sw;
        }
        TextView trailing(String text,int color){
            if(end==null){
                end=Ui.text(getContext(),"",14,color,false);end.setTypeface(Ui.MEDIUM);
                LayoutParams lp=new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);
                lp.setMarginStart(Ui.dp(getContext(),12));
                addView(end,lp);
            }
            end.setText(text+"  ›");end.setTextColor(color);
            return end;
        }
        @Override public void setEnabled(boolean enabled){
            super.setEnabled(enabled);
            title.setAlpha(enabled?1f:.38f);detail.setAlpha(enabled?1f:.38f);
            if(sw!=null)sw.setEnabled(enabled);
        }
    }
}

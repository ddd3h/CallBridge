package jp.callbridge.s24;
public final class DisplayTest {
    public static void main(String[] args){
        int count=0;
        for(int flags=0;flags<128;flags++){
            boolean on=(flags&1)!=0, keyguard=(flags&2)!=0, locked=(flags&4)!=0, overlay=(flags&8)!=0;
            boolean option=(flags&16)!=0, allowed=(flags&32)!=0, high=(flags&64)!=0;
            DisplayPolicy.Target target=DisplayPolicy.select(on,keyguard,locked,overlay);
            boolean full=DisplayPolicy.requestFull(target,option,allowed,high);
            if(on && !keyguard && !locked){
                if(full || target!=(overlay?DisplayPolicy.Target.BAR:DisplayPolicy.Target.NOTIFICATION))
                    throw new AssertionError("unexpected pop-up route "+flags);
            }else if(target!=DisplayPolicy.Target.LOCK || full!=(option&&allowed&&high)){
                throw new AssertionError("unexpected lock route "+flags);
            }
            count++;
        }
        for(int flags=0;flags<8;flags++){
            boolean locked=(flags&1)!=0, enabled=(flags&2)!=0, showOnLock=(flags&4)!=0;
            for(String input:new String[]{null,"","  ","LINE","ライン"," 山田 ひかり ","🌸 りさ"}){
                boolean expectedName = enabled && (!locked || showOnLock)
                        && input!=null && (input.contains("山田") || input.contains("りさ"));
                String want=expectedName ? input.trim() : "";
                String actual=DisplayPolicy.caller(input,locked,enabled,showOnLock);
                if(!want.equals(actual))throw new AssertionError("identity "+flags+" / "+input);
                count++;
            }
        }
        System.out.println("Passed "+count+" display-policy cases");
    }
}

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
        count+=lockAnswer();
        System.out.println("Passed "+count+" display-policy cases");
    }
    private static int cases;
    private static void check(boolean ok,String label){cases++;if(!ok)throw new AssertionError(label);}
    private static int lockAnswer(){
        check(!DisplayPolicy.unlockFirst(true,false,false),"answer and decline work on the lock screen");
        check(DisplayPolicy.unlockFirst(true,true,false),"opening LINE itself needs the unlock");
        check(DisplayPolicy.unlockFirst(true,false,true),"respect an action that LINE marks as protected");
        for(int flags=0;flags<4;flags++)
            check(!DisplayPolicy.unlockFirst(false,(flags&1)!=0,(flags&2)!=0),"nothing to unlock "+flags);
        check(DisplayPolicy.unlockAfter(true,true),"LINE still rings behind our screen, so ask for the unlock");
        check(!DisplayPolicy.unlockAfter(true,false),"another screen took over");
        check(!DisplayPolicy.unlockAfter(false,true),"LINE took the call");
        return cases;
    }
}

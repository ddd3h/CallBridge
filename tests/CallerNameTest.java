package jp.callbridge.s24;
public final class CallerNameTest {
    private static int count;
    private static void check(String want, String person,String title,String body,String sub){
        String got=CallerName.find(person,title,body,sub);
        count++;
        if(!want.equals(got))throw new AssertionError("case "+count+" expected "+want+" but got "+got);
    }
    private static void checkLock(String want,String person,String title,String body,String sub){
        String got=CallerName.findOnLock(person,title,body,sub);
        count++;
        if(!want.equals(got))throw new AssertionError("lock case "+count+" expected "+want+" but got "+got);
    }
    public static void main(String[] args){
        check("",null,null,null,null);
        check("山田", "山田","LINE","佐藤さんからの着信です",null);
        check("山田",null,"山田","音声通話の着信",null);
        check("佐藤 はるか",null,"LINE","佐藤　はるかさんから着信がありました。",null);
        check("翔",null,"翔からの音声通話","着信中",null);
        check("岳",null,"LINE","岳から着信中",null);
        check("林",null,"LINE","林からの着信です",null);
        check("鈴木",null,"ビデオ通話","鈴木",null);
        check("田島 れい",null,"LINE","田島 れい",null);
        check("長谷川",null,"LINE",null,"長谷川さんからビデオ通話の着信です");
        check("カナ",null,"LINE ビデオ通話の着信","カナ",null);
        check("Robin Lee",null,"Incoming voice call","Robin Lee",null);
        check("Robin Lee",null,"LINE","Incoming video call from Robin Lee",null);
        check("Sam",null,"LINE","Sam is calling you...",null);
        check("Lina",null,"LINE","音声通話：Lina",null);
        check("大野",null,"大野さんから電話がかかってきました","",null);
        check("",null,"LINE","ビデオ通話の着信",null);
        check("",null,"LINE","タップして応答してください",null);
        check("",null,"LINE","こんにちは",null);
        check("",null,"LINE","Look at the new photos",null);
        check("",null,"Incoming call","New message",null);
        check("",null,"LINE","新着メッセージ",null);
        check("",null,"LINE","https://example.com",null);
        check("",null,"LINE","鈴木\n秘密",null);
        check("",null,"LINE",null,"People");
        check("鈴木",null,"鈴\u202e木","音声通話",null);
        check("",null,"着信中","音声通話",null);
        check("友人","LINE","友人","音声通話",null);
        check("かな",null,"LINE","かな",null);
        check("しょう",null,"しょうさんからの着信です",null,null);
        checkLock("山田 ひかり",null,"山田 ひかり","音声通話の着信",null);
        checkLock("花子","花子","LINE","ビデオ通話の着信",null);
        checkLock("佐藤 はるか",null,"LINE","佐藤　はるかさんから着信がありました。",null);
        checkLock("Mia 🐕",null,"Mia 🐕","ビデオ通話の着信",null);
        checkLock("Sam",null,"LINE","Incoming video call from Sam",null);
        checkLock("大野",null,"LINE",null,"大野さんから電話がかかってきました");
        checkLock("",null,null,null,null);
        checkLock("",null,"LINE","合鍵玄関下",null);
        checkLock("",null,"123456","音声通話の着信",null);
        checkLock("",null,"LINE","音声通話の着信",null);
        checkLock("",null,"LINE","タップして応答してください",null);
        checkLock("",null,"着信中","ビデオ通話",null);
        System.out.println("Passed "+count+" caller identity cases");
    }
}

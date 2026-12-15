package jp.callbridge.s24;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only use after the notification has already been identified as an incoming call. */
final class CallerName {
    private CallerName() {}
    private static final String JP_TYPE="(?:(?:LINE|ライン) *)?(?:(?:音声|ビデオ|無料|グループ)?通話|電話)";
    private static final String EN_TYPE="(?:line +)?(?:(?:voice|video|group|audio) +)?call";
    private static final Pattern[] FORMATS={
        Pattern.compile("^(.+?)(?: *さん)? *から *(?:の *)?(?:"+JP_TYPE+" *(?:の *)?)?(?:着信(?:中|です|しました|がありま(?:す|した))?|(?:が)?(?:かかってきました|来ました)|がありま(?:す|した))[\u3002.!！…]*$",Pattern.CASE_INSENSITIVE),
        Pattern.compile("^(.+?)(?: *さん)? *から *(?:の *)?"+JP_TYPE+"(?:です)?[。!！…]*$",Pattern.CASE_INSENSITIVE),
        Pattern.compile("^(?:incoming +)?"+EN_TYPE+" +from +(.+?)[.!…]*$",Pattern.CASE_INSENSITIVE),
        Pattern.compile("^(.+?) +is +calling(?: +you)?(?: +on +line)?[.!…]*$",Pattern.CASE_INSENSITIVE),
        Pattern.compile("^(?:"+JP_TYPE+"(?:の着信)?|着信中|incoming +"+EN_TYPE+") *[:：] *(.+)$",Pattern.CASE_INSENSITIVE)
    };
    private static final Pattern CALL_HEADER=Pattern.compile(
        "^(?:(?:"+JP_TYPE+" *)?(?:の?着信(?:中|です|しました)?)?|(?:incoming +)?"+EN_TYPE+"|incoming)[。!！.…]*$",Pattern.CASE_INSENSITIVE);
    private static final Pattern GENERIC=Pattern.compile(
        "着信|不在通話|通話中|通話終了|応答|発信中|通知|メッセージ|タップ|キャンセル|電話が|電話です|非通知|不明な|新着|"
        +"https?://|www\\.|\\b(?:notification|message|calling|incoming|unknown caller|missed call|answer|decline|tap to|call ended)\\b",Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME_ONLY=Pattern.compile(
        "^(?:[㐀-䶿一-鿿々ヶ]{1,6}(?: ?[㐀-䶿一-鿿々ヶ]{1,6})?|[ァ-ヺー・]{2,18}|"
        +"[ぁ-ゖー]{2,6}|[㐀-䶿一-鿿々ヶ]{1,5} ?[ぁ-ゖァ-ヺー]{1,6}|"
        +"[A-Z][a-zA-Z'’\\-]{0,19}(?: [A-Z][a-zA-Z'’\\-]{0,19}){0,2})$");
    private static String clean(CharSequence value) {
        if(value==null || value.length()>240)return "";
        String s=value.toString();
        if(s.indexOf('\n')>=0 || s.indexOf('\r')>=0)return "";
        return s.replaceAll("[\\p{Cc}\\u200B\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]","")
                .replaceAll("[\\p{Zs} ]+"," ").trim();
    }
    private static String usable(String s) {
        if(s.isEmpty() || s.length()>80 || s.equalsIgnoreCase("LINE") || s.equals("ライン") ||
                CALL_HEADER.matcher(s).matches() || GENERIC.matcher(s).find() ||
                s.matches(".*(?:からの?|さんから|がありました|です|ます|ください|だよ|して|だね|送信|既読|未読|ありがとう|こんにちは|こんばんは|おはよう|おやすみ).*"))return "";
        return s;
    }
    static String find(CharSequence person,CharSequence title,CharSequence body,CharSequence subText){
        return find(person,title,body,subText,false);
    }
    static String findOnLock(CharSequence person,CharSequence title,CharSequence body,CharSequence subText){
        return find(person,title,body,subText,true);
    }
    private static String find(CharSequence person,CharSequence title,CharSequence body,CharSequence subText,boolean locked){
        String p=usable(clean(person));
        if(!p.isEmpty())return p;
        String t=clean(title), b=clean(body), sub=clean(subText);
        for(String field:new String[]{t,b,sub}){
            if(field.isEmpty())continue;
            for(Pattern format:FORMATS){
                Matcher match=format.matcher(field);
                if(match.matches()){
                    String name=usable(match.group(1).trim());
                    if(!name.isEmpty())return name;
                }
            }
        }
        String caption=usable(t);
        // A call title can contain the sender, but a bare message body is ambiguous.
        // Never infer a lock-screen identity from arbitrary text or a short numeric code.
        if(locked)return caption.matches("[0-9０-９ -]{4,12}") ? "" : caption;
        if(!caption.isEmpty())return caption;
        // A bare body is ambiguous. Require a call header and a short, name-like string.
        if(!t.isEmpty() && (CALL_HEADER.matcher(t).matches() || t.equalsIgnoreCase("LINE"))){
            if(NAME_ONLY.matcher(b).matches())return usable(b);
        }
        return "";
    }
}

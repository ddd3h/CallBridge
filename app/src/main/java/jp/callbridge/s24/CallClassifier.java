package jp.callbridge.s24;

import java.util.Locale;

/** Pure classifier, intentionally conservative: messages alone never count. */
final class CallClassifier {
    private CallClassifier() {}
    static String norm(CharSequence value) {
        return value == null ? "" : value.toString().toLowerCase(Locale.ROOT).replaceAll("[\\s　]+", "").trim();
    }
    static boolean equalsAny(String value, String... options) {
        for (String option : options) if (value.equals(option)) return true;
        return false;
    }
    static boolean containsAny(String value, String... options) {
        for (String option : options) if (value.contains(option)) return true;
        return false;
    }
    static boolean answer(CharSequence title) {
        return equalsAny(norm(title), "応答", "応答する", "音声で応答", "ビデオで応答", "通話に応答", "電話に出る", "出る", "通話を開始", "受話",
                "answer", "accept", "answercall", "acceptcall");
    }
    static boolean decline(CharSequence title) {
        return equalsAny(norm(title), "拒否", "拒否する", "着信拒否", "応答しない", "通話を拒否", "着信を拒否", "不応答",
                "decline", "reject", "declinecall", "rejectcall");
    }
    static boolean isRinging(int type,boolean categoryCall,boolean fullScreen, boolean groupSummary,
                            boolean answer,boolean decline,CharSequence title,CharSequence body){
        if(groupSummary)return false;
        if(type==android.app.Notification.CallStyle.CALL_TYPE_INCOMING)return true;
        if(type==android.app.Notification.CallStyle.CALL_TYPE_ONGOING ||
           type==android.app.Notification.CallStyle.CALL_TYPE_SCREENING)return false;
        return incoming(categoryCall,fullScreen,false,answer,decline,title,body);
    }
    static boolean incoming(boolean categoryCall, boolean fullScreen, boolean groupSummary,
                            boolean answerAction, boolean declineAction, CharSequence title, CharSequence text) {
        if (groupSummary || (!categoryCall && !fullScreen)) return false;
        if (answerAction && declineAction) return true;
        String body = norm(title) + "|" + norm(text);
        if (containsAny(body, "不在着信", "不在通話", "通話中", "通話終了", "発信中", "通話キャンセル",
                "missedcall", "ongoingcall", "callended", "calling...", "outgoingcall", "incall")) return false;
        boolean explicit = containsAny(body, "着信中", "着信しました", "通話の着信", "音声通話の着信", "ビデオ通話の着信",
                "からの着信", "incomingcall", "incomingvoicecall", "incomingvideocall", "isincoming");
        boolean callish = containsAny(body, "音声通話", "無料通話", "ビデオ通話", "着信", "voicecall", "videocall");
        return explicit || (fullScreen && (categoryCall || callish || answerAction));
    }
}

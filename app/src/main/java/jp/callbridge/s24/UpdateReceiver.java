package jp.callbridge.s24;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

/** Receives installer results and the app's own replacement, and shows the update notifications. */
public final class UpdateReceiver extends BroadcastReceiver {
    static final String RESULT="jp.callbridge.s24.UPDATE_RESULT", EXTRA_TAG="tag";

    @Override public void onReceive(Context c,Intent i){
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){
            Updater.cleanup(c);
            Prefs.set(c,Prefs.UPDATE_WAITING,false);
            UpdateJob.schedule(c);
            String version=AppVersion.name(c);
            Updater.record(c,"v"+version+" に更新しました");
            done(c,version);
            return;
        }
        if(!RESULT.equals(i.getAction()))return;
        if(i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1)!=Prefs.getLong(c,Prefs.UPDATE_SESSION))return; // replaced by a newer check
        String tag=i.getStringExtra(EXTRA_TAG);
        int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent confirm=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class)
                    :i.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm==null){Updater.record(c,"更新できませんでした");return;}
            Updater.record(c,tag+" の更新を確認してください");
            askConfirm(c,tag,confirm);
        }else if(status==PackageInstaller.STATUS_FAILURE_ABORTED){
            Updater.record(c,tag+" の更新をキャンセルしました");
            Updater.cleanup(c);
        }else if(status!=PackageInstaller.STATUS_SUCCESS){
            String detail=i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Updater.record(c,"更新できませんでした"+(detail==null?"":"（"+detail+"）"));
            Updater.cleanup(c);
        }
    }

    static void channel(Context c){
        NotificationChannel ch=new NotificationChannel(Updater.CHANNEL,"アプリの更新",NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Call Bridgeの更新のお知らせ");
        ch.setSound(null,null);ch.enableVibration(false);ch.setShowBadge(false);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    private static void post(Context c,int id,String title,String text,PendingIntent tap){
        channel(c);
        Notification n=new Notification.Builder(c,Updater.CHANNEL)
                .setSmallIcon(R.drawable.ic_update).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(tap).setAutoCancel(true).build();
        try{c.getSystemService(NotificationManager.class).notify(id,n);}catch(SecurityException notAllowed){}
    }
    static void askConfirm(Context c,String tag,Intent confirm){
        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap=PendingIntent.getActivity(c,1,confirm,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        post(c,Updater.NOTICE_ACTION,"Call Bridge "+tag+" の準備ができました","タップして更新してください。",tap);
    }
    static void askPermission(Context c,String tag){
        Intent settings=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+c.getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap=PendingIntent.getActivity(c,2,settings,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        post(c,Updater.NOTICE_ACTION,"Call Bridge "+tag+" に更新できます","更新するには、アプリのインストールを許可してください。",tap);
    }
    static void done(Context c,String version){
        c.getSystemService(NotificationManager.class).cancel(Updater.NOTICE_ACTION);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap=PendingIntent.getActivity(c,3,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        post(c,Updater.NOTICE_DONE,"Call Bridge v"+version+" に更新しました","タップすると設定を確認できます。",tap);
    }
}

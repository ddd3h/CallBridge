package jp.callbridge.s24;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Finds, downloads, verifies and installs a newer GitHub release on one background thread. */
final class Updater {
    static final String CHANNEL="update_v1";
    /** One slot for every update notification: Android bundles several, and tapping a bundle can open the wrong one. */
    static final int NOTICE=3030;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean running=new AtomicBoolean();
    private Updater(){}

    interface Done { void finished(boolean retry); }

    /** What the running check is doing. Kept in memory so a killed process never leaves a stale "in progress" text. */
    private static volatile String progress="";
    static String status(Context c){String now=progress;return now.isEmpty()?Prefs.getString(c,Prefs.UPDATE_STATUS):now;}
    /** Stores the outcome of a check. */
    static void record(Context c,String message){Prefs.setString(c,Prefs.UPDATE_STATUS,message);progress="";}

    /** Starts a check in the background. Returns false when one is already running. */
    static boolean check(Context context,boolean automatic,Done done){
        if(!running.compareAndSet(false,true))return false;
        Context app=context.getApplicationContext();
        worker.execute(()->{
            boolean retry=false;
            try{retry=run(app,automatic);}
            catch(Exception e){cleanup(app);record(app,"確認できませんでした");}
            finally{running.set(false);if(done!=null)done.finished(retry);}
        });
        return true;
    }

    /** Returns true when the caller should try again soon because a call was in progress. */
    private static boolean run(Context c,boolean automatic) throws Exception {
        if(automatic && !Prefs.is(c,Prefs.AUTO_UPDATE))return false;
        Prefs.setLong(c,Prefs.LAST_CHECK,System.currentTimeMillis());
        progress="確認中…";
        JSONObject release=new JSONObject(text(open(UpdateConfig.LATEST_URL,"application/vnd.github+json")));
        String tag=release.optString("tag_name","");
        UpdatePolicy.Feed feed=UpdatePolicy.compare(tag,AppVersion.name(c));
        if(feed!=UpdatePolicy.Feed.NEWER){
            cleanup(c);
            record(c,feed==UpdatePolicy.Feed.CURRENT?"最新です":"リリース情報を読み取れませんでした");
            return false;
        }
        UpdatePolicy.Asset asset=UpdatePolicy.selectAsset(tag,assets(release.optJSONArray("assets")));
        if(asset==null){record(c,tag+" のAPKが見つかりません");return false;}
        String expected=UpdatePolicy.parseDigest(asset.digest);
        if(expected==null){record(c,tag+" は確認情報がないため更新しません");return false;}
        if(UpdatePolicy.tooLarge(asset.size)){record(c,tag+" のファイルが大きすぎます");return false;}
        if(BridgeService.current!=null){record(c,"着信中のため延期しました");return true;}
        progress=tag+" をダウンロード中";
        File apk=new File(folder(c),"update.apk");
        String actual=download(asset.url,apk);
        PackageInfo info=c.getPackageManager().getPackageArchiveInfo(apk.getPath(),0);
        String problem=UpdatePolicy.verify(info==null?null:info.packageName,info==null?-1:info.getLongVersionCode(),
                AppVersion.code(c),actual,expected);
        if(problem!=null){cleanup(c);record(c,problem);return false;}
        if(!c.getPackageManager().canRequestPackageInstalls()){
            Prefs.set(c,Prefs.UPDATE_WAITING,true);
            record(c,tag+" のインストールには許可が必要です");
            UpdateReceiver.askPermission(c,tag);
            return false;
        }
        Prefs.set(c,Prefs.UPDATE_WAITING,false);
        boolean inCall=BridgeService.current!=null;
        if(!UpdatePolicy.mayInstall(automatic,Prefs.is(c,Prefs.AUTO_UPDATE),inCall)){
            record(c,inCall?"着信中のため延期しました":"自動更新はオフです");
            return inCall;
        }
        progress=tag+" をインストール中"; // UpdateReceiver reports the outcome
        if(!install(c,apk,tag)){record(c,"着信中のため延期しました");return true;}
        return false;
    }

    private static HttpURLConnection open(String url,String accept) throws IOException {
        HttpURLConnection http=(HttpURLConnection)new URL(url).openConnection();
        http.setConnectTimeout(15000);http.setReadTimeout(30000);
        http.setInstanceFollowRedirects(true);
        http.setRequestProperty("Accept",accept);
        http.setRequestProperty("User-Agent","CallBridge-Updater");
        int code=http.getResponseCode();
        if(code!=HttpURLConnection.HTTP_OK){http.disconnect();throw new IOException("HTTP "+code);}
        return http;
    }
    private static String text(HttpURLConnection http) throws IOException {
        try(InputStream in=http.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))>0;){
                out.write(buf,0,n);
                if(out.size()>(1<<20))throw new IOException("Release feed too large");
            }
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }finally{http.disconnect();}
    }
    private static List<UpdatePolicy.Asset> assets(JSONArray list){
        List<UpdatePolicy.Asset> out=new ArrayList<>();
        if(list==null)return out;
        for(int i=0;i<list.length();i++){
            JSONObject o=list.optJSONObject(i);
            if(o==null)continue;
            out.add(new UpdatePolicy.Asset(o.optString("name",""),o.optString("browser_download_url",""),
                    o.optLong("size",-1),o.isNull("digest")?null:o.optString("digest",null)));
        }
        return out;
    }
    /** Streams the APK to the file and returns its SHA-256 in lower-case hex. */
    private static String download(String url,File target) throws Exception {
        HttpURLConnection http=open(url,"application/octet-stream");
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        long total=0;
        try(InputStream in=http.getInputStream();OutputStream out=new FileOutputStream(target)){
            byte[] buf=new byte[65536];
            for(int n;(n=in.read(buf))>0;){
                total+=n;
                if(UpdatePolicy.tooLarge(total))throw new IOException("APK too large");
                sha.update(buf,0,n);out.write(buf,0,n);
            }
        }finally{http.disconnect();}
        StringBuilder hex=new StringBuilder();
        for(byte b:sha.digest())hex.append(String.format(Locale.ROOT,"%02x",b));
        return hex.toString();
    }
    /** Returns false, without installing, when a call started while the session was written. */
    private static boolean install(Context c,File apk,String tag) throws IOException {
        PackageInstaller installer=c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        params.setSize(apk.length());
        if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        // Drop sessions that still wait for a confirmation, so only the newest one can be installed.
        Prefs.setLong(c,Prefs.UPDATE_SESSION,-1); // their cancelled results are ignored
        for(PackageInstaller.SessionInfo old:installer.getMySessions()){
            try{installer.abandonSession(old.getSessionId());}catch(RuntimeException alreadyGone){}
        }
        int id=installer.createSession(params);
        Prefs.setLong(c,Prefs.UPDATE_SESSION,id);
        try(PackageInstaller.Session session=installer.openSession(id)){
            try(InputStream in=new FileInputStream(apk);OutputStream out=session.openWrite("base.apk",0,apk.length())){
                byte[] buf=new byte[65536];
                for(int n;(n=in.read(buf))>0;)out.write(buf,0,n);
                session.fsync(out);
            }
            if(BridgeService.current!=null){session.abandon();return false;}
            Intent result=new Intent(c,UpdateReceiver.class).setAction(UpdateReceiver.RESULT).putExtra(UpdateReceiver.EXTRA_TAG,tag);
            PendingIntent pending=PendingIntent.getBroadcast(c,id,result,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
            session.commit(pending.getIntentSender());
            return true;
        }catch(IOException|RuntimeException e){
            try{installer.abandonSession(id);}catch(RuntimeException ignored){}
            throw e;
        }
    }
    static File folder(Context c){File f=new File(c.getCacheDir(),"update");f.mkdirs();return f;}
    static void cleanup(Context c){
        File[] files=folder(c).listFiles();
        if(files!=null)for(File f:files)f.delete();
    }
}

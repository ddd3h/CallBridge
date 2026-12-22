package jp.callbridge.s24;

import java.util.List;
import java.util.Locale;

/** Pure update decisions, free of Android types so they run on a plain JVM. */
final class UpdatePolicy {
    static final String PACKAGE="jp.callbridge.s24";
    static final long MAX_BYTES=50L*1024*1024;
    private UpdatePolicy(){}

    static final class Asset {
        final String name, url, digest;
        final long size;
        Asset(String name,String url,long size,String digest){this.name=name;this.url=url;this.size=size;this.digest=digest;}
    }

    /** "v1.2.3" or "1.2.3" to {1,2,3}; anything else, including pre-release suffixes, gives null. */
    static int[] parseVersion(String text){
        if(text==null)return null;
        String v=text.startsWith("v")?text.substring(1):text;
        String[] parts=v.split("\\.",-1);
        if(parts.length!=3)return null;
        int[] out=new int[3];
        for(int i=0;i<3;i++){
            String part=parts[i];
            if(part.isEmpty() || part.length()>6 || (part.length()>1 && part.charAt(0)=='0'))return null;
            for(int j=0;j<part.length();j++){char ch=part.charAt(j);if(ch<'0'||ch>'9')return null;}
            out[i]=Integer.parseInt(part);
        }
        return out;
    }
    static boolean isNewer(String latest,String installed){
        int[] a=parseVersion(latest), b=parseVersion(installed);
        if(a==null || b==null)return false;
        for(int i=0;i<3;i++)if(a[i]!=b[i])return a[i]>b[i];
        return false;
    }
    enum Feed { UNREADABLE, CURRENT, NEWER }
    /** What the latest release tag means for the installed version. */
    static Feed compare(String tag,String installed){
        if(parseVersion(tag)==null)return Feed.UNREADABLE;
        return isNewer(tag,installed)?Feed.NEWER:Feed.CURRENT;
    }
    static String assetName(String tag){
        int[] v=parseVersion(tag);
        return v==null?null:"CallBridge-S24-v"+v[0]+"."+v[1]+"."+v[2]+".apk";
    }
    static Asset selectAsset(String tag,List<Asset> assets){
        String want=assetName(tag);
        if(want==null || assets==null)return null;
        for(Asset a:assets)if(a!=null && want.equals(a.name))return a;
        return null;
    }
    /** "sha256:<64 hex>" to lower-case hex, else null. */
    static String parseDigest(String digest){
        if(digest==null || !digest.startsWith("sha256:"))return null;
        String hex=digest.substring(7).toLowerCase(Locale.ROOT);
        if(hex.length()!=64)return null;
        for(int i=0;i<hex.length();i++){
            char ch=hex.charAt(i);
            if(!((ch>='0'&&ch<='9')||(ch>='a'&&ch<='f')))return null;
        }
        return hex;
    }
    static boolean tooLarge(long size){return size>MAX_BYTES;}
    /** Checks a downloaded APK against its release. Returns what is wrong, or null when it may be installed. */
    static String verify(String packageName,long versionCode,long installedCode,String actualSha256,String expectedSha256){
        if(expectedSha256==null || actualSha256==null)return "ファイルの確認情報がありません";
        if(!expectedSha256.equals(actualSha256))return "ダウンロードしたファイルが一致しません";
        if(!PACKAGE.equals(packageName))return "Call Bridgeのファイルではありません";
        if(versionCode<=installedCode)return "新しいバージョンではありません";
        return null;
    }
    static boolean mayInstall(boolean automatic,boolean autoEnabled,boolean inCall){
        return !inCall && (!automatic || autoEnabled);
    }
    static boolean canInstall(boolean automatic,boolean autoEnabled,boolean inCall,String packageName,long versionCode,
                              long installedCode,String actualSha256,String expectedSha256){
        return mayInstall(automatic,autoEnabled,inCall)
                && verify(packageName,versionCode,installedCode,actualSha256,expectedSha256)==null;
    }
}

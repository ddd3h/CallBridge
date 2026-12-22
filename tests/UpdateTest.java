package jp.callbridge.s24;

import java.util.Arrays;
import java.util.Collections;

public final class UpdateTest {
    private static int count;
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);count++;}
    public static void main(String[] args){
        // Version strings
        check(Arrays.equals(UpdatePolicy.parseVersion("v0.3.0"),new int[]{0,3,0}),"v prefix");
        check(Arrays.equals(UpdatePolicy.parseVersion("1.12.40"),new int[]{1,12,40}),"plain");
        for(String bad:new String[]{null,"","v","0.3","0.3.0.1","v0.3.x","0.3.0-beta","v-1.0.0","01.2.3","0.3. 0",
                " 0.3.0","V0.3.0","0..3","1234567.0.0","vv0.3.0"})
            check(UpdatePolicy.parseVersion(bad)==null,"reject version "+bad);
        // Comparison is numeric, never textual
        String[][] newer={{"v0.3.1","0.3.0"},{"v0.4.0","0.3.9"},{"v1.0.0","0.99.99"},{"v0.10.0","0.9.0"},{"0.3.10","0.3.9"}};
        for(String[] pair:newer){
            check(UpdatePolicy.isNewer(pair[0],pair[1]),pair[0]+" > "+pair[1]);
            check(!UpdatePolicy.isNewer(pair[1],pair[0]),pair[1]+" < "+pair[0]);
        }
        check(!UpdatePolicy.isNewer("v0.3.0","0.3.0"),"same version");
        check(!UpdatePolicy.isNewer("v0.4.0-rc1","0.3.0"),"pre-release tag");
        check(!UpdatePolicy.isNewer("v0.4.0",null),"unknown installed version");
        check(!UpdatePolicy.isNewer(null,"0.3.0"),"missing tag");
        // A feed that cannot be read must never look like "up to date"
        for(String bad:new String[]{null,"","v0.4","v0.4.0-rc1","release-0.4.0","V0.4.0"})
            check(UpdatePolicy.compare(bad,"0.3.0")==UpdatePolicy.Feed.UNREADABLE,"unreadable feed "+bad);
        check(UpdatePolicy.compare("v0.3.1","0.3.0")==UpdatePolicy.Feed.NEWER,"newer feed");
        check(UpdatePolicy.compare("v0.3.0","0.3.0")==UpdatePolicy.Feed.CURRENT,"current feed");
        check(UpdatePolicy.compare("v0.2.9","0.3.0")==UpdatePolicy.Feed.CURRENT,"older feed");
        // Asset selection
        check("CallBridge-S24-v0.3.1.apk".equals(UpdatePolicy.assetName("v0.3.1")),"asset name");
        check(UpdatePolicy.assetName("latest")==null,"asset name for a bad tag");
        String hex="0123456789abcdef".repeat(4);
        UpdatePolicy.Asset right=new UpdatePolicy.Asset("CallBridge-S24-v0.3.1.apk","https://example.invalid/a.apk",100,"sha256:"+hex);
        UpdatePolicy.Asset older=new UpdatePolicy.Asset("CallBridge-S24-v0.3.0.apk","https://example.invalid/b.apk",100,null);
        UpdatePolicy.Asset idsig=new UpdatePolicy.Asset("CallBridge-S24-v0.3.1.apk.idsig","https://example.invalid/c",10,null);
        check(UpdatePolicy.selectAsset("v0.3.1",Arrays.asList(older,idsig,right))==right,"pick the matching asset");
        check(UpdatePolicy.selectAsset("v0.3.1",Arrays.asList(older,idsig))==null,"no matching asset");
        check(UpdatePolicy.selectAsset("v0.3.1",Collections.emptyList())==null,"empty asset list");
        check(UpdatePolicy.selectAsset("v0.3.1",null)==null,"null asset list");
        check(UpdatePolicy.selectAsset("v0.3.1",Arrays.asList(null,right))==right,"null entry");
        check(UpdatePolicy.selectAsset("nightly",Arrays.asList(right))==null,"bad tag");
        // Digest
        check(hex.equals(UpdatePolicy.parseDigest("sha256:"+hex)),"digest");
        check(hex.equals(UpdatePolicy.parseDigest("sha256:"+hex.toUpperCase())),"upper-case digest");
        for(String bad:new String[]{null,"",hex,"sha1:"+hex,"sha256:"+hex.substring(1),"sha256:"+hex+"0","sha256:"+hex.replace('a','g')})
            check(UpdatePolicy.parseDigest(bad)==null,"reject digest "+bad);
        // Size
        check(!UpdatePolicy.tooLarge(UpdatePolicy.MAX_BYTES),"the limit itself is allowed");
        check(UpdatePolicy.tooLarge(UpdatePolicy.MAX_BYTES+1),"over the limit");
        // Verification reports each problem; only a fully valid file passes
        String pkg=UpdatePolicy.PACKAGE;
        check(UpdatePolicy.verify(pkg,7,6,hex,hex)==null,"valid file");
        check(UpdatePolicy.verify(pkg,7,6,hex,null)!=null,"no expected digest");
        check(UpdatePolicy.verify(pkg,7,6,null,hex)!=null,"no actual digest");
        check(UpdatePolicy.verify(pkg,7,6,hex.replace('0','1'),hex)!=null,"digest mismatch");
        check(UpdatePolicy.verify("jp.naver.line.android",7,6,hex,hex)!=null,"another package");
        check(UpdatePolicy.verify(null,7,6,hex,hex)!=null,"unreadable APK");
        check(UpdatePolicy.verify(pkg,6,6,hex,hex)!=null,"same versionCode");
        check(UpdatePolicy.verify(pkg,5,6,hex,hex)!=null,"downgrade");
        // Install timing: never during a call; automatic installs only while auto update is on
        for(int flags=0;flags<8;flags++){
            boolean automatic=(flags&1)!=0, enabled=(flags&2)!=0, inCall=(flags&4)!=0;
            check(UpdatePolicy.mayInstall(automatic,enabled,inCall)==(!inCall && (!automatic || enabled)),"timing "+flags);
        }
        check(UpdatePolicy.canInstall(true,true,false,pkg,7,6,hex,hex),"all conditions met");
        check(!UpdatePolicy.canInstall(true,true,true,pkg,7,6,hex,hex),"in a call");
        check(!UpdatePolicy.canInstall(true,false,false,pkg,7,6,hex,hex),"automatic with auto update off");
        check(UpdatePolicy.canInstall(false,false,false,pkg,7,6,hex,hex),"manual with auto update off");
        check(!UpdatePolicy.canInstall(false,true,false,pkg,7,6,hex,null),"manual without a digest");
        System.out.println("Passed "+count+" update-policy cases");
    }
}

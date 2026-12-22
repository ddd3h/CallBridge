package jp.callbridge.s24;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/** Material 3 colour roles: the wallpaper's dynamic colour on Android 12+, a fixed teal palette before. */
final class Palette {
    /** Answer and decline keep the phone app's green and red on every wallpaper. */
    static final int ANSWER=0xff1e8e3e, DECLINE=0xffd93025;

    final boolean dark;
    final int primary, onPrimary, primaryContainer, onPrimaryContainer,
            secondaryContainer, onSecondaryContainer, tertiary,
            surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
            onSurface, onSurfaceVariant, outline, outlineVariant, error;

    private Palette(boolean dark,int[] r){
        this.dark=dark;
        primary=r[0];onPrimary=r[1];primaryContainer=r[2];onPrimaryContainer=r[3];
        secondaryContainer=r[4];onSecondaryContainer=r[5];tertiary=r[6];
        surface=r[7];surfaceContainerLow=r[8];surfaceContainer=r[9];surfaceContainerHigh=r[10];surfaceContainerHighest=r[11];
        onSurface=r[12];onSurfaceVariant=r[13];outline=r[14];outlineVariant=r[15];error=r[16];
    }

    static boolean night(Context c){
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
    }
    /** Follows the device's light or dark setting. */
    static Palette of(Context c){return resolve(c,night(c));}
    /** Always dark, for the full-screen call. */
    static Palette dark(Context c){return resolve(c,true);}

    private static Palette resolve(Context c,boolean dark){
        if(Build.VERSION.SDK_INT>=34)return new Palette(dark,colors(c,dark?DARK_ROLES:LIGHT_ROLES));
        if(Build.VERSION.SDK_INT>=31)return fromTones(dark,colors(c,A1),colors(c,A2),colors(c,A3),colors(c,N1),colors(c,N2));
        return fromTones(dark,TEAL,TEAL_SECONDARY,TEAL_TERTIARY,TEAL_NEUTRAL,TEAL_NEUTRAL_VARIANT);
    }
    private static int[] colors(Context c,int[] ids){
        int[] out=new int[ids.length];
        for(int i=0;i<ids.length;i++)out[i]=c.getColor(ids[i]);
        return out;
    }
    /** Standard Material 3 tone assignments for the five tonal palettes. */
    private static Palette fromTones(boolean dark,int[] a1,int[] a2,int[] a3,int[] n1,int[] n2){
        return new Palette(dark,dark?new int[]{
                Tones.at(a1,80),Tones.at(a1,20),Tones.at(a1,30),Tones.at(a1,90),
                Tones.at(a2,30),Tones.at(a2,90),Tones.at(a3,80),
                Tones.at(n1,6),Tones.at(n1,10),Tones.at(n1,12),Tones.at(n1,17),Tones.at(n1,22),
                Tones.at(n1,90),Tones.at(n2,80),Tones.at(n2,60),Tones.at(n2,30),0xfff2b8b5
        }:new int[]{
                Tones.at(a1,40),Tones.at(a1,100),Tones.at(a1,90),Tones.at(a1,10),
                Tones.at(a2,90),Tones.at(a2,10),Tones.at(a3,40),
                Tones.at(n1,98),Tones.at(n1,96),Tones.at(n1,94),Tones.at(n1,92),Tones.at(n1,90),
                Tones.at(n1,10),Tones.at(n2,30),Tones.at(n2,50),Tones.at(n2,80),0xffb3261e
        });
    }

    private static final int[] LIGHT_ROLES={
            android.R.color.system_primary_light,android.R.color.system_on_primary_light,
            android.R.color.system_primary_container_light,android.R.color.system_on_primary_container_light,
            android.R.color.system_secondary_container_light,android.R.color.system_on_secondary_container_light,
            android.R.color.system_tertiary_light,
            android.R.color.system_surface_light,android.R.color.system_surface_container_low_light,
            android.R.color.system_surface_container_light,android.R.color.system_surface_container_high_light,
            android.R.color.system_surface_container_highest_light,
            android.R.color.system_on_surface_light,android.R.color.system_on_surface_variant_light,
            android.R.color.system_outline_light,android.R.color.system_outline_variant_light,
            android.R.color.system_error_light};
    private static final int[] DARK_ROLES={
            android.R.color.system_primary_dark,android.R.color.system_on_primary_dark,
            android.R.color.system_primary_container_dark,android.R.color.system_on_primary_container_dark,
            android.R.color.system_secondary_container_dark,android.R.color.system_on_secondary_container_dark,
            android.R.color.system_tertiary_dark,
            android.R.color.system_surface_dark,android.R.color.system_surface_container_low_dark,
            android.R.color.system_surface_container_dark,android.R.color.system_surface_container_high_dark,
            android.R.color.system_surface_container_highest_dark,
            android.R.color.system_on_surface_dark,android.R.color.system_on_surface_variant_dark,
            android.R.color.system_outline_dark,android.R.color.system_outline_variant_dark,
            android.R.color.system_error_dark};
    private static final int[] A1={android.R.color.system_accent1_0,android.R.color.system_accent1_10,android.R.color.system_accent1_50,
            android.R.color.system_accent1_100,android.R.color.system_accent1_200,android.R.color.system_accent1_300,android.R.color.system_accent1_400,
            android.R.color.system_accent1_500,android.R.color.system_accent1_600,android.R.color.system_accent1_700,android.R.color.system_accent1_800,
            android.R.color.system_accent1_900,android.R.color.system_accent1_1000};
    private static final int[] A2={android.R.color.system_accent2_0,android.R.color.system_accent2_10,android.R.color.system_accent2_50,
            android.R.color.system_accent2_100,android.R.color.system_accent2_200,android.R.color.system_accent2_300,android.R.color.system_accent2_400,
            android.R.color.system_accent2_500,android.R.color.system_accent2_600,android.R.color.system_accent2_700,android.R.color.system_accent2_800,
            android.R.color.system_accent2_900,android.R.color.system_accent2_1000};
    private static final int[] A3={android.R.color.system_accent3_0,android.R.color.system_accent3_10,android.R.color.system_accent3_50,
            android.R.color.system_accent3_100,android.R.color.system_accent3_200,android.R.color.system_accent3_300,android.R.color.system_accent3_400,
            android.R.color.system_accent3_500,android.R.color.system_accent3_600,android.R.color.system_accent3_700,android.R.color.system_accent3_800,
            android.R.color.system_accent3_900,android.R.color.system_accent3_1000};
    private static final int[] N1={android.R.color.system_neutral1_0,android.R.color.system_neutral1_10,android.R.color.system_neutral1_50,
            android.R.color.system_neutral1_100,android.R.color.system_neutral1_200,android.R.color.system_neutral1_300,android.R.color.system_neutral1_400,
            android.R.color.system_neutral1_500,android.R.color.system_neutral1_600,android.R.color.system_neutral1_700,android.R.color.system_neutral1_800,
            android.R.color.system_neutral1_900,android.R.color.system_neutral1_1000};
    private static final int[] N2={android.R.color.system_neutral2_0,android.R.color.system_neutral2_10,android.R.color.system_neutral2_50,
            android.R.color.system_neutral2_100,android.R.color.system_neutral2_200,android.R.color.system_neutral2_300,android.R.color.system_neutral2_400,
            android.R.color.system_neutral2_500,android.R.color.system_neutral2_600,android.R.color.system_neutral2_700,android.R.color.system_neutral2_800,
            android.R.color.system_neutral2_900,android.R.color.system_neutral2_1000};

    // Android 10–11: a teal palette near the app's former mint accent (#75E4C6). Tones 100 … 0.
    private static final int[] TEAL={0xffffffff,0xfff2fffb,0xffb1ffef,0xff9ff2e1,0xff83d5c5,0xff67b9aa,0xff3d9e8f,
            0xff008677,0xff006b5e,0xff005046,0xff003730,0xff00201b,0xff000000};
    private static final int[] TEAL_SECONDARY={0xffffffff,0xfff2fffb,0xffdaf6ef,0xffcce8e1,0xffb1ccc6,0xff96b1ab,0xff7c9690,
            0xff637c77,0xff4a635e,0xff334b47,0xff1c3531,0xff06201c,0xff000000};
    private static final int[] TEAL_TERTIARY={0xffffffff,0xfffcfcff,0xffe8f2ff,0xffcee5ff,0xffb2cbe4,0xff97afc8,0xff7c95ac,
            0xff637b92,0xff4a6278,0xff324b5f,0xff1b3448,0xff031e31,0xff000000};
    private static final int[] TEAL_NEUTRAL={0xffffffff,0xfffafdfb,0xffeff1ef,0xffe0e3e1,0xffc4c7c5,0xffa9acaa,0xff8e918f,
            0xff747876,0xff5b5f5d,0xff444746,0xff2d3130,0xff191c1b,0xff000000};
    private static final int[] TEAL_NEUTRAL_VARIANT={0xffffffff,0xfff4fffb,0xffe9f3ef,0xffdae5e1,0xffbec9c5,0xffa3adaa,0xff899390,
            0xff6f7977,0xff57605e,0xff3f4946,0xff293230,0xff141d1b,0xff000000};
}

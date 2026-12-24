package jp.callbridge.s24;

/** A call has exactly one presentation at arrival. */
final class DisplayPolicy {
    private DisplayPolicy(){}
    enum Target { LOCK, BAR, NOTIFICATION }
    static Target select(boolean interactive,boolean keyguard,boolean deviceLocked,boolean barReady){
        if(!interactive || keyguard || deviceLocked)return Target.LOCK;
        return barReady ? Target.BAR : Target.NOTIFICATION;
    }
    static boolean requestFull(Target target, boolean enabled, boolean allowed, boolean high){
        return target==Target.LOCK && enabled && allowed && high;
    }
    /** Like a phone call, LINE can be answered or declined without the unlock, but not opened. */
    static boolean unlockFirst(boolean deviceLocked,boolean opening,boolean authRequired){
        return deviceLocked && (opening || authRequired);
    }
    /** How long LINE gets to react to an action sent from the lock screen. */
    static final long LOCK_WAIT=2500L;
    /** After that wait, ask for the unlock only when LINE still rings and shows nothing itself. */
    static boolean unlockAfter(boolean ringing,boolean front){return ringing && front;}
    /** The master name switch also applies to the lock screen and its preview. */
    static String caller(String name, boolean locked, boolean enabled, boolean showOnLock){
        if(!enabled || (locked && !showOnLock) || name==null)return "";
        String value=name.trim();
        return "LINE".equalsIgnoreCase(value) || "ライン".equals(value) ? "" : value;
    }
}

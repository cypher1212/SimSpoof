package com.cypher.simspoof;

import android.content.Context;
import android.os.Binder;
import android.os.Process;
import android.os.SystemClock;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedHelpers;

final class Spoof {
    static final int SUBID = 1, STATE = 2, BOOL = 3, OPNAME = 4, MCCMNC = 5,
            NUM = 6, INFO = 7, LIST = 8;

    private static final ThreadLocal<Boolean> HIT = new ThreadLocal<>();
    private static Snap cache;
    private static long stamp;
    private static Context CTX;

    static final class Snap {
        boolean enabled;
        Carrier carrier;
        String number;
        int slot;
        Set<String> targets = new HashSet<>();
        boolean active() { return enabled && carrier != null && !targets.isEmpty(); }
    }

    private static Context ctx() {
        if (CTX != null) return CTX;
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = XposedHelpers.callStaticMethod(at, "currentActivityThread");
            CTX = (Context) XposedHelpers.callMethod(thread, "getSystemContext");
        } catch (Throwable ignored) {}
        return CTX;
    }

    private static Snap snap() {
        long now = SystemClock.elapsedRealtime();
        if (cache != null && now - stamp < 2000) return cache;
        stamp = now;
        Snap s = new Snap();
        XSharedPreferences p = new XSharedPreferences("com.cypher.simspoof", Config.PREFS);
        s.enabled = p.getBoolean(Config.K_ENABLED, false);
        s.carrier = Carrier.byKey(p.getString(Config.K_CARRIER, ""));
        s.number = p.getString(Config.K_NUMBER, "");
        s.slot = p.getInt(Config.K_SLOT, 0);
        for (String t : p.getString(Config.K_TARGETS, "").split("\n")) {
            if (!t.trim().isEmpty()) s.targets.add(t.trim());
        }
        cache = s;
        return s;
    }

    private static boolean match(Snap s, int uid) {
        if (!s.active() || uid <= 0 || uid == Process.SYSTEM_UID) return false;
        Context c = ctx();
        if (c == null) return false;
        try {
            if (uid == c.getApplicationInfo().uid) return false;
            String[] pkgs = c.getPackageManager().getPackagesForUid(uid);
            if (pkgs == null) return false;
            for (String p : pkgs) if (s.targets.contains(p)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private static int subId(int slot) {
        try {
            int[] ids = (int[]) XposedHelpers.callStaticMethod(
                    SubscriptionManager.class, "getSubId", slot);
            if (ids != null && ids.length > 0) return ids[0];
        } catch (Throwable ignored) {}
        try {
            return (Integer) XposedHelpers.callStaticMethod(
                    SubscriptionManager.class, "getDefaultDataSubscriptionId");
        } catch (Throwable t) {
            return 1;
        }
    }

    private static void patch(SubscriptionInfo i, Snap s) {
        try { XposedHelpers.callMethod(i, "setCarrierName", s.carrier.label); } catch (Throwable ignored) {}
        try { XposedHelpers.callMethod(i, "setDisplayName", s.carrier.label); } catch (Throwable ignored) {}
        try { XposedHelpers.callMethod(i, "setNumber", s.number); } catch (Throwable ignored) {}
        try { XposedHelpers.setIntField(i, "mSimSlotIndex", s.slot); } catch (Throwable ignored) {}
    }

    static Integer kindOf(Method m) {
        String n = m.getName();
        Class<?> r = m.getReturnType();
        boolean i = r == int.class, str = r == String.class, b = r == boolean.class;
        if (i && (n.equals("getActiveDataSubscriptionId")
                || n.equals("getDefaultDataSubscriptionId"))) return SUBID;
        if (i && n.startsWith("getDataState")) return STATE;
        if (b && (n.startsWith("isDataEnabled") || n.equals("getDataEnabled"))) return BOOL;
        if (str && n.contains("OperatorName")) return OPNAME;
        if (str && (n.contains("NetworkOperator") || n.contains("SimOperator"))) return MCCMNC;
        if (str && (n.startsWith("getLine1Number") || n.contains("getPhoneNumber"))) return NUM;
        if (r == SubscriptionInfo.class) return INFO;
        if (List.class.isAssignableFrom(r) && n.contains("SubscriptionInfo")) return LIST;
        return null;
    }

    static final class Cb extends XC_MethodHook {
        private final int kind;
        Cb(int kind) { this.kind = kind; }

        @Override protected void beforeHookedMethod(MethodHookParam p) {
            Snap s = snap();
            if (!match(s, Binder.getCallingUid())) return;
            HIT.set(Boolean.TRUE);
            switch (kind) {
                case SUBID:  p.setResult(subId(s.slot)); break;
                case STATE:  p.setResult(2); break;
                case BOOL:   p.setResult(true); break;
                case OPNAME: p.setResult(s.carrier.label); break;
                case MCCMNC: p.setResult(s.carrier.mccMnc); break;
                case NUM:    p.setResult(s.number); break;
            }
        }

        @Override protected void afterHookedMethod(MethodHookParam p) {
            if (HIT.get() == null) return;
            HIT.remove();
            Snap s = snap();
            Object r = p.getResult();
            if (kind == INFO && r instanceof SubscriptionInfo) {
                patch((SubscriptionInfo) r, s);
            } else if (kind == LIST && r instanceof List) {
                for (Object o : (List<?>) r) if (o instanceof SubscriptionInfo) patch((SubscriptionInfo) o, s);
            }
        }
    }
}

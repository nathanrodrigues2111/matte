package com.lazyneil.matte;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.service.quicksettings.TileService;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

// ColorOS 17 SystemUI reads debug.systemui.gaussblur_level once at startup (ScrimUtil.DEBUG_LEVEL).
// 3, 4 and 5 skip card blur (low-end branches). Matte uses 3 (Dark) by default. -1 = use the device default (glass).
final class Matte {
    static final String PROP = "debug.systemui.gaussblur_level";
    static final String SHIZUKU = "moe.shizuku.privileged.api";
    static final int ON = 3, OFF = -1; // ON = default look (Dark)
    // Experimental, seen on a OnePlus 15, ColorOS 17.0.0.102: 5, 4 and 3 all keep pop-ups solid and change
    // the notification dropdown background. -1 to 2 are stock glass; 6 breaks the shade, so it is not offered.
    static final int[] LEVELS = {5, 4, 3};
    static final String[] LOOKS = {"Light", "Grey", "Dark"};

    static int level(Context c) {
        int l = prefs(c).getInt("barLevel", ON);
        for (int x : LEVELS) if (x == l) return l;
        return ON;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("matte", 0); }

    static String getprop(String name) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"getprop", name});
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null ? "" : s.trim();
            }
        } catch (Exception e) { return ""; }
    }

    static boolean isOn() {
        String v = getprop(PROP);
        for (int x : LEVELS) if (v.equals(String.valueOf(x))) return true;
        return false;
    }

    static boolean installed(Context c) {
        try { c.getPackageManager().getPackageInfo(SHIZUKU, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static boolean running() { return Shizuku.pingBinder(); }

    // ---------- Root (su) ----------
    // Third method: run the same two commands through su. Needs a rooted phone and a root manager (Magisk, KernelSU, APatch).
    static final String ROOT = "root";
    static final int ROOT_UNKNOWN = 0, ROOT_GRANTED = 1, ROOT_DENIED = 2, ROOT_MISSING = 3;
    private static volatile int rootState = ROOT_UNKNOWN;
    private static volatile boolean rootChecking;

    static boolean rootMethod(Context c) { return ROOT.equals(prefs(c).getString("method", "")); }

    static int rootState() { return rootState; }

    static boolean rootChecking() { return rootChecking; }

    // Blocking: call off the main thread. The root manager may show a grant prompt and wait for the answer.
    static synchronized int rootCheck() {
        rootChecking = true;
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                out = r.readLine();
            }
            if (!p.waitFor(30, TimeUnit.SECONDS)) { p.destroy(); return rootState = ROOT_DENIED; }
            return rootState = out != null && out.contains("uid=0") && p.exitValue() == 0 ? ROOT_GRANTED : ROOT_DENIED;
        } catch (java.io.IOException e) {
            return rootState = ROOT_MISSING; // no su binary
        } catch (InterruptedException e) {
            return rootState = ROOT_DENIED;
        } finally {
            rootChecking = false;
        }
    }

    static int rootSh(String cmd) throws Exception {
        Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        p.getOutputStream().close();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            while (r.readLine() != null) { /* drain */ }
        }
        return p.waitFor();
    }

    // ---------- Method-aware access ----------

    // Can Matte change the setting right now with the chosen method? Never blocks (root uses the last check).
    static boolean ready(Context c) {
        return rootMethod(c) ? rootState == ROOT_GRANTED : ready();
    }

    static boolean waitReady(Context c, long ms) {
        if (!rootMethod(c)) return waitReady(ms);
        return rootState == ROOT_GRANTED || rootCheck() == ROOT_GRANTED;
    }

    static boolean ready() {
        try { return running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    // The binder reaches a freshly started process asynchronously; wait for it off the main thread.
    static boolean waitReady(long ms) {
        for (long end = System.currentTimeMillis() + ms; !ready(); ) {
            if (System.currentTimeMillis() > end) return false;
            try { Thread.sleep(200); } catch (InterruptedException e) { return false; }
        }
        return true;
    }

    // ponytail: Shizuku.newProcess is private in api 13.x, called via reflection. Move to a UserService if a future api drops it.
    static int sh(String cmd) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
        return p.waitFor();
    }

    static long bootTime() { return System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime(); }

    // Blocking: call off the main thread. Returns true if the property now holds the wanted value.
    static synchronized boolean apply(Context c, boolean on) {
        try {
            String cmd = "setprop " + PROP + " " + (on ? level(c) : OFF) + " && am crash com.android.systemui";
            if (rootMethod(c)) rootSh(cmd); else sh(cmd);
        } catch (Exception e) { return false; }
        boolean ok = isOn() == on;
        if (ok) prefs(c).edit().putBoolean("on", on).putLong("since", on ? System.currentTimeMillis() : 0)
                .putLong("seen", System.currentTimeMillis()).apply();
        TileService.requestListeningState(c, new ComponentName(c, Tile.class));
        return ok;
    }

    // "on" = the user wants solid cards. A property that is off while "on" was set before this boot means a restart reset it.
    static boolean resetByRestart(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("on", false) && p.getLong("seen", 0) < bootTime() && !isOn();
    }

    // Called on every screen refresh. Remembers that it was on (also when set from a computer), and forgets a manual off.
    static void observe(Context c) {
        SharedPreferences p = prefs(c);
        if (isOn()) p.edit().putBoolean("on", true).putBoolean("ever", true).putLong("seen", System.currentTimeMillis()).apply();
        else if (!resetByRestart(c)) p.edit().putBoolean("on", false).putLong("since", 0).apply();
    }

    // Applied time, only if it happened during this boot.
    static long since(Context c) {
        long t = prefs(c).getLong("since", 0);
        return t > bootTime() ? t : 0;
    }

    // After a reboot the property is gone. Re-apply once the method is usable, only if it is actually missing.
    // Blocking for root (may run su), so call off the main thread.
    static synchronized void autoApply(Context c) {
        if (!prefs(c).getBoolean("auto", false) || !resetByRestart(c)) return;
        if (rootMethod(c) ? waitReady(c, 0) : ready()) apply(c, true);
    }
}

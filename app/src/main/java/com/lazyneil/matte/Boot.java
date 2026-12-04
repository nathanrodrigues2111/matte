package com.lazyneil.matte;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// Starting the process is the point: App registers the Shizuku listener. If Shizuku is already up, apply now.
// With root there is nothing to wait for but the root manager, which can start a few seconds after boot.
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        PendingResult r = goAsync();
        new Thread(() -> {
            Context app = c.getApplicationContext();
            if (Matte.rootMethod(app)) {
                for (int n = 0; n < 3 && Matte.rootCheck() == Matte.ROOT_DENIED; n++) {
                    try { Thread.sleep(5000); } catch (InterruptedException e) { break; }
                }
                Matte.autoApply(app);
            } else if (Matte.waitReady(8000)) Matte.autoApply(app);
            r.finish();
        }).start();
    }
}

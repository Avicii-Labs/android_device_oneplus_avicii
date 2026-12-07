/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.device.display;

import android.os.SystemClock;
import android.util.Log;

final class PanelModeSettle {
    private static final String TAG = "PanelModeSettle";
    static final long SETTLE_MS = 150L;

    private static final Object LOCK = new Object();
    private static long sLastModeChangeElapsedMs;

    private PanelModeSettle() {}

    static void mark() {
        synchronized (LOCK) {
            sLastModeChangeElapsedMs = SystemClock.elapsedRealtime();
        }
    }

    static void awaitIfNeeded(String reason) {
        long remain;
        synchronized (LOCK) {
            if (sLastModeChangeElapsedMs == 0L) {
                return;
            }
            long elapsed = SystemClock.elapsedRealtime() - sLastModeChangeElapsedMs;
            remain = SETTLE_MS - elapsed;
        }
        if (remain <= 0L) {
            return;
        }
        try {
            Log.i(TAG, "settle " + remain + "ms remaining (" + reason + ")");
            Thread.sleep(remain);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "settle interrupted (" + reason + ")");
        }
    }
}

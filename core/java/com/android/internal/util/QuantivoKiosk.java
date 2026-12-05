package com.android.internal.util;

import android.os.Build;
import android.os.SystemProperties;

/**
 * Quantivo kiosk mode switch.
 *
 * Kiosk is on when the build ships it (ro.quantivo.kiosk=1). On debuggable builds a
 * developer can turn it off with {@code persist.quantivo.kiosk=0} (then reboot). On
 * non-debuggable (user) builds the override is ignored and kiosk cannot be turned off.
 * Note: userdebug builds are only debuggable when built with WITH_ADB_INSECURE=true
 * (vendor/lineage sets ro.debuggable=0 otherwise).
 *
 * @hide
 */
public final class QuantivoKiosk {
    private QuantivoKiosk() {}

    public static boolean isEnabled() {
        if (Build.IS_DEBUGGABLE) {
            return SystemProperties.getBoolean("persist.quantivo.kiosk", true);
        }
        if (!SystemProperties.getBoolean("ro.quantivo.kiosk", false)) {
            return false;
        }
        return true;
    }
}

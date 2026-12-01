/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.view;

import android.annotation.Nullable;
import android.app.ActivityThread;
import android.app.Application;
import android.content.pm.ApplicationInfo;
import android.os.Process;
import android.os.SystemProperties;
import android.os.UserHandle;

/**
 * Reports a fake resolution for the built-in display to (non-system) apps.
 *
 * <p>Only the app-facing getters on {@link Display} and the maximum window metrics are affected;
 * window bounds, {@link android.content.res.Configuration} and real surfaces are untouched, so
 * layout and rendering keep using the true panel size.
 *
 * <p>Controlled by system properties (readable by every app domain, no sepolicy change needed):
 * <ul>
 *   <li>{@code persist.wm.debug.spoof_display}: {@code WxH} to spoof (orientation-agnostic),
 *       {@code 0}/{@code off} to disable. Unset means {@link #DEFAULT_RESOLUTION}.</li>
 *   <li>{@code persist.wm.debug.spoof_display_system}: {@code 1} to also spoof system apps.</li>
 * </ul>
 *
 * @hide
 */
public final class DisplaySpoof {
    public static final String PROP_RESOLUTION = "persist.wm.debug.spoof_display";
    public static final String PROP_INCLUDE_SYSTEM = "persist.wm.debug.spoof_display_system";
    public static final String DEFAULT_RESOLUTION = "3840x2160";

    private static final int KIND_UNKNOWN = -1;
    private static final int KIND_NONE = 0;   // never spoof (core uid)
    private static final int KIND_USER = 1;   // regular installed app
    private static final int KIND_SYSTEM = 2; // system / updated-system app

    private static volatile int sProcessKind = KIND_UNKNOWN;

    private static final Object sLock = new Object();
    private static String sLastValue;
    private static int[] sLastTarget;

    private DisplaySpoof() {}

    /**
     * Returns the spoofed resolution as {@code {shortSide, longSide}}, or {@code null} if this
     * process should see the real display. The returned array is cached and keeps its identity
     * for as long as the configuration doesn't change; callers must not modify it.
     */
    @Nullable
    public static int[] getTarget() {
        final int kind = getProcessKind();
        if (kind == KIND_NONE || kind == KIND_UNKNOWN) return null;
        if (kind == KIND_SYSTEM && !SystemProperties.getBoolean(PROP_INCLUDE_SYSTEM, false)) {
            return null;
        }
        final String value = SystemProperties.get(PROP_RESOLUTION, DEFAULT_RESOLUTION);
        synchronized (sLock) {
            if (!value.equals(sLastValue)) {
                sLastValue = value;
                sLastTarget = parse(value);
            }
            return sLastTarget;
        }
    }

    @Nullable
    private static int[] parse(String value) {
        final String v = value.trim().toLowerCase();
        if (v.isEmpty()) return parse(DEFAULT_RESOLUTION);
        final int x = v.indexOf('x');
        if (x <= 0) return null; // "0", "off", "false", garbage -> disabled
        try {
            final int a = Integer.parseInt(v.substring(0, x).trim());
            final int b = Integer.parseInt(v.substring(x + 1).trim());
            if (a <= 0 || b <= 0) return null;
            return new int[] { Math.min(a, b), Math.max(a, b) };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int getProcessKind() {
        int kind = sProcessKind;
        if (kind != KIND_UNKNOWN) return kind;

        if (UserHandle.getAppId(Process.myUid()) < Process.FIRST_APPLICATION_UID) {
            kind = KIND_NONE;
        } else {
            final Application app = ActivityThread.currentApplication();
            if (app == null) {
                // Too early in process start to tell; don't cache, try again next call.
                return KIND_UNKNOWN;
            }
            final ApplicationInfo ai = app.getApplicationInfo();
            if (ai == null) return KIND_UNKNOWN;
            kind = (ai.isSystemApp() || ai.isUpdatedSystemApp()) ? KIND_SYSTEM : KIND_USER;
        }
        sProcessKind = kind;
        return kind;
    }
}

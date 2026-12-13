package com.android.server.wm;

import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

/** Per-activity configuration on the checkers primary display. No workers or observers. */
public final class EchoAppLayout {
    private static final Properties packages = load();
    private static Properties load() {
        Properties result = new Properties();
        try (FileInputStream in = new FileInputStream("/system/etc/echo-app-layout.properties")) {
            result.load(in);
        } catch (IOException | IllegalArgumentException error) {
            android.util.Log.w("EchoAppLayout", "Using stock configuration", error);
            result.clear();
            result.setProperty("default", "stock");
        }
        return result;
    }

    public static int mode(ActivityInfo info) {
        if (info == null || info.applicationInfo == null) return 0;
        if ((info.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0)
            return 0;
        String name = info.packageName;
        if (name == null || name.equals("dev.spaceblack.launcher")) return 0;
        String setting = packages.getProperty(name, packages.getProperty("default", "stock"));
        setting = android.os.SystemProperties.get("persist.sys.echo.layout." + name, setting);
        if ("tablet".equals(setting)) return 2;
        if ("landscape".equals(setting)) {
            if ("com.spotify.music".equals(name) &&
                    "com.spotify.nowplaying.musicinstallation.NowPlayingActivity".equals(info.name)) return 3;
            return 1;
        }
        return 0;
    }

    public static void playerResources(Configuration override, Configuration parent) {
        if (parent.orientation != Configuration.ORIENTATION_LANDSCAPE || parent.densityDpi <= 0) return;
        // Preserve physical bounds and system insets. Express the same space at the player density.
        float ratio = parent.densityDpi / 160f;
        override.densityDpi = 160;
        override.screenWidthDp = Math.round(parent.screenWidthDp * ratio);
        override.screenHeightDp = Math.round(parent.screenHeightDp * ratio);
        override.smallestScreenWidthDp = Math.round(parent.smallestScreenWidthDp * ratio);
    }

    public static void resources(Configuration override, Configuration parent) {
        if (parent.orientation == Configuration.ORIENTATION_LANDSCAPE && parent.screenWidthDp >= 600) {
            // Use tablet resource alternatives while keeping real available width, height and density.
            override.smallestScreenWidthDp = Math.max(600, Math.max(parent.smallestScreenWidthDp, override.smallestScreenWidthDp));
        }
    }
}

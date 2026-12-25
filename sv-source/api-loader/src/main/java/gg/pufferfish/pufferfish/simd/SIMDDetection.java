package gg.pufferfish.pufferfish.simd;

import java.util.logging.Logger;

@Deprecated
public class SIMDDetection {
    public static boolean isEnabled = false;
    public static boolean versionLimited = false;
    public static boolean testRun = false;

    @Deprecated
    public static boolean canEnable(Logger logger) {
        try {
            return SIMDChecker.canEnable(logger);
        } catch (Exception | NoClassDefFoundError var2) {
            return false;
        }
    }

    @Deprecated
    public static int getJavaVersion() {
        String version = System.getProperty("java.version");
        if (version.startsWith("1.")) {
            version = version.substring(2, 3);
        } else {
            int dot = version.indexOf(".");
            if (dot != -1) {
                version = version.substring(0, dot);
            }
        }

        version = version.split("-")[0];
        return Integer.parseInt(version);
    }
}

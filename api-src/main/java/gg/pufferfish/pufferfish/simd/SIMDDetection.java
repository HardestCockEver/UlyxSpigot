package gg.pufferfish.pufferfish.simd;

import java.util.logging.Logger;

@Deprecated
public class SIMDDetection {
    public static volatile boolean isEnabled;
    public static boolean versionLimited;
    public static boolean testRun;

    @Deprecated
    public static boolean canEnable(Logger logger) {
        return SIMDChecker.canEnable(logger);
    }

    @Deprecated
    public static int getJavaVersion() {
        return Runtime.version().feature();
    }
}

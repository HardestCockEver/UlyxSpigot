package org.bukkit;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMap.Builder;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum DyeColor {
    WHITE(0, 15, Color.fromRGB(16383998), Color.fromRGB(15790320)),
    ORANGE(1, 14, Color.fromRGB(16351261), Color.fromRGB(15435844)),
    MAGENTA(2, 13, Color.fromRGB(13061821), Color.fromRGB(12801229)),
    LIGHT_BLUE(3, 12, Color.fromRGB(3847130), Color.fromRGB(6719955)),
    YELLOW(4, 11, Color.fromRGB(16701501), Color.fromRGB(14602026)),
    LIME(5, 10, Color.fromRGB(8439583), Color.fromRGB(4312372)),
    PINK(6, 9, Color.fromRGB(15961002), Color.fromRGB(14188952)),
    GRAY(7, 8, Color.fromRGB(4673362), Color.fromRGB(4408131)),
    LIGHT_GRAY(8, 7, Color.fromRGB(10329495), Color.fromRGB(11250603)),
    CYAN(9, 6, Color.fromRGB(1481884), Color.fromRGB(2651799)),
    PURPLE(10, 5, Color.fromRGB(8991416), Color.fromRGB(8073150)),
    BLUE(11, 4, Color.fromRGB(3949738), Color.fromRGB(2437522)),
    BROWN(12, 3, Color.fromRGB(8606770), Color.fromRGB(5320730)),
    GREEN(13, 2, Color.fromRGB(6192150), Color.fromRGB(3887386)),
    RED(14, 1, Color.fromRGB(11546150), Color.fromRGB(11743532)),
    BLACK(15, 0, Color.fromRGB(1908001), Color.fromRGB(1973019));

    private final byte woolData;
    private final byte dyeData;
    private final Color color;
    private final Color firework;
    private static final DyeColor[] BY_WOOL_DATA = values();
    private static final DyeColor[] BY_DYE_DATA = values();
    private static final Map<Color, DyeColor> BY_COLOR;
    private static final Map<Color, DyeColor> BY_FIREWORK;

    private DyeColor(final int woolData, final int dyeData, Color color, Color firework) {
        this.woolData = (byte)woolData;
        this.dyeData = (byte)dyeData;
        this.color = color;
        this.firework = firework;
    }

    @Internal
    public byte getWoolData() {
        return this.woolData;
    }

    @Deprecated(since = "1.6.2")
    public byte getDyeData() {
        return this.dyeData;
    }

    @NotNull
    public Color getColor() {
        return this.color;
    }

    @NotNull
    public Color getFireworkColor() {
        return this.firework;
    }

    @Internal
    @Nullable
    public static DyeColor getByWoolData(byte data) {
        int i = 255 & data;
        return i >= BY_WOOL_DATA.length ? null : BY_WOOL_DATA[i];
    }

    @Deprecated(since = "1.6.2")
    @Nullable
    public static DyeColor getByDyeData(byte data) {
        int i = 255 & data;
        return i >= BY_DYE_DATA.length ? null : BY_DYE_DATA[i];
    }

    @Nullable
    public static DyeColor getByColor(@NotNull Color color) {
        return BY_COLOR.get(color);
    }

    @Nullable
    public static DyeColor getByFireworkColor(@NotNull Color color) {
        return BY_FIREWORK.get(color);
    }

    @Internal
    @NotNull
    public static DyeColor legacyValueOf(@Nullable String name) {
        return "SILVER".equals(name) ? LIGHT_GRAY : valueOf(name);
    }

    static {
        Builder<Color, DyeColor> byColor = ImmutableMap.builder();
        Builder<Color, DyeColor> byFirework = ImmutableMap.builder();

        for (DyeColor color : values()) {
            BY_WOOL_DATA[color.woolData & 255] = color;
            BY_DYE_DATA[color.dyeData & 255] = color;
            byColor.put(color.getColor(), color);
            byFirework.put(color.getFireworkColor(), color);
        }

        BY_COLOR = byColor.build();
        BY_FIREWORK = byFirework.build();
    }
}

package org.bukkit.map;

import com.google.common.base.Preconditions;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public final class MapCursor {
    private byte x;
    private byte y;
    private byte direction;
    private boolean visible;
    private Component caption;
    private MapCursor.Type type;

    @Deprecated(since = "1.6.2")
    public MapCursor(byte x, byte y, byte direction, byte type, boolean visible) {
        this(x, y, direction, type, visible, (String)null);
    }

    public MapCursor(byte x, byte y, byte direction, @NotNull MapCursor.Type type, boolean visible) {
        this(x, y, direction, type, visible, (String)null);
    }

    @Deprecated(since = "1.13")
    public MapCursor(byte x, byte y, byte direction, byte type, boolean visible, @Nullable String caption) {
        this.x = x;
        this.y = y;
        this.setDirection(direction);
        this.setRawType(type);
        this.visible = visible;
        this.caption = caption == null ? null : LegacyComponentSerializer.legacySection().deserialize(caption);
    }

    @Deprecated
    public MapCursor(byte x, byte y, byte direction, byte type, boolean visible, @Nullable Component caption) {
        this.x = x;
        this.y = y;
        this.visible = visible;
        this.caption = caption;
        this.setDirection(direction);
        this.setRawType(type);
    }

    public MapCursor(byte x, byte y, byte direction, @NotNull MapCursor.Type type, boolean visible, @Nullable Component caption) {
        this.x = x;
        this.y = y;
        this.visible = visible;
        this.caption = caption;
        this.setDirection(direction);
        this.setType(type);
    }

    public MapCursor(byte x, byte y, byte direction, @NotNull MapCursor.Type type, boolean visible, @Nullable String caption) {
        this.x = x;
        this.y = y;
        this.setDirection(direction);
        this.type = type;
        this.visible = visible;
        this.caption = caption == null ? null : LegacyComponentSerializer.legacySection().deserialize(caption);
    }

    public byte getX() {
        return this.x;
    }

    public byte getY() {
        return this.y;
    }

    public byte getDirection() {
        return this.direction;
    }

    @NotNull
    public MapCursor.Type getType() {
        return this.type;
    }

    @Internal
    public byte getRawType() {
        return this.type.getValue();
    }

    public boolean isVisible() {
        return this.visible;
    }

    public void setX(byte x) {
        this.x = x;
    }

    public void setY(byte y) {
        this.y = y;
    }

    public void setDirection(byte direction) {
        Preconditions.checkArgument(direction >= 0 && direction <= 15, "direction must be between 0 and 15 but is %s", direction);
        this.direction = direction;
    }

    public void setType(@NotNull MapCursor.Type type) {
        this.type = type;
    }

    @Deprecated(since = "1.6.2", forRemoval = true)
    public void setRawType(byte type) {
        MapCursor.Type enumType = MapCursor.Type.byValue(type);
        Preconditions.checkArgument(enumType != null, "Unknown type by id %s", type);
        this.type = enumType;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public @Nullable Component caption() {
        return this.caption;
    }

    public void caption(@Nullable Component caption) {
        this.caption = caption;
    }

    @Deprecated
    @Nullable
    public String getCaption() {
        return this.caption == null ? null : LegacyComponentSerializer.legacySection().serialize(this.caption);
    }

    @Deprecated
    public void setCaption(@Nullable String caption) {
        this.caption = caption == null ? null : LegacyComponentSerializer.legacySection().deserialize(caption);
    }

    public interface Type extends OldEnum<MapCursor.Type>, Keyed {
        MapCursor.Type BANNER_BLACK = getType("banner_black");
        MapCursor.Type BANNER_BLUE = getType("banner_blue");
        MapCursor.Type BANNER_BROWN = getType("banner_brown");
        MapCursor.Type BANNER_CYAN = getType("banner_cyan");
        MapCursor.Type BANNER_GRAY = getType("banner_gray");
        MapCursor.Type BANNER_GREEN = getType("banner_green");
        MapCursor.Type BANNER_LIGHT_BLUE = getType("banner_light_blue");
        MapCursor.Type BANNER_LIGHT_GRAY = getType("banner_light_gray");
        MapCursor.Type BANNER_LIME = getType("banner_lime");
        MapCursor.Type BANNER_MAGENTA = getType("banner_magenta");
        MapCursor.Type BANNER_ORANGE = getType("banner_orange");
        MapCursor.Type BANNER_PINK = getType("banner_pink");
        MapCursor.Type BANNER_PURPLE = getType("banner_purple");
        MapCursor.Type BANNER_RED = getType("banner_red");
        MapCursor.Type BANNER_WHITE = getType("banner_white");
        MapCursor.Type BANNER_YELLOW = getType("banner_yellow");
        MapCursor.Type BLUE_MARKER = getType("blue_marker");
        MapCursor.Type FRAME = getType("frame");
        MapCursor.Type JUNGLE_TEMPLE = getType("jungle_temple");
        MapCursor.Type MANSION = getType("mansion");
        MapCursor.Type MONUMENT = getType("monument");
        MapCursor.Type PLAYER = getType("player");
        MapCursor.Type PLAYER_OFF_LIMITS = getType("player_off_limits");
        MapCursor.Type PLAYER_OFF_MAP = getType("player_off_map");
        MapCursor.Type RED_MARKER = getType("red_marker");
        MapCursor.Type RED_X = getType("red_x");
        MapCursor.Type SWAMP_HUT = getType("swamp_hut");
        MapCursor.Type TARGET_POINT = getType("target_point");
        MapCursor.Type TARGET_X = getType("target_x");
        MapCursor.Type TRIAL_CHAMBERS = getType("trial_chambers");
        MapCursor.Type VILLAGE_DESERT = getType("village_desert");
        MapCursor.Type VILLAGE_PLAINS = getType("village_plains");
        MapCursor.Type VILLAGE_SAVANNA = getType("village_savanna");
        MapCursor.Type VILLAGE_SNOWY = getType("village_snowy");
        MapCursor.Type VILLAGE_TAIGA = getType("village_taiga");

        @NotNull
        private static MapCursor.Type getType(@NotNull @Value String key) {
            return Registry.MAP_DECORATION_TYPE.getOrThrow(Key.key("minecraft", key));
        }

        @Internal
        byte getValue();

        @Internal
        @Nullable
        static MapCursor.Type byValue(byte value) {
            for (MapCursor.Type t : values()) {
                if (t.getValue() == value) {
                    return t;
                }
            }

            return null;
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static MapCursor.Type valueOf(@NotNull String name) {
            NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            MapCursor.Type type = key == null ? null : Registry.MAP_DECORATION_TYPE.get(key);
            Preconditions.checkArgument(type != null, "No Type found with the name %s", name);
            return type;
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static MapCursor.Type[] values() {
            return Registry.MAP_DECORATION_TYPE.stream().toArray(MapCursor.Type[]::new);
        }
    }
}

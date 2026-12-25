package org.bukkit.configuration;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.ComponentDecoder;
import net.kyori.adventure.text.serializer.ComponentEncoder;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ConfigurationSection {
    @NotNull
    Set<String> getKeys(boolean var1);

    @NotNull
    Map<String, Object> getValues(boolean var1);

    boolean contains(@NotNull String var1);

    boolean contains(@NotNull String var1, boolean var2);

    boolean isSet(@NotNull String var1);

    @Nullable
    String getCurrentPath();

    @NotNull
    String getName();

    @Nullable
    Configuration getRoot();

    @Nullable
    ConfigurationSection getParent();

    @Nullable
    Object get(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    Object get(@NotNull String var1, @Nullable Object var2);

    void set(@NotNull String var1, @Nullable Object var2);

    @NotNull
    ConfigurationSection createSection(@NotNull String var1);

    @NotNull
    ConfigurationSection createSection(@NotNull String var1, @NotNull Map<?, ?> var2);

    @Nullable
    String getString(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    String getString(@NotNull String var1, @Nullable String var2);

    boolean isString(@NotNull String var1);

    int getInt(@NotNull String var1);

    int getInt(@NotNull String var1, int var2);

    boolean isInt(@NotNull String var1);

    boolean getBoolean(@NotNull String var1);

    boolean getBoolean(@NotNull String var1, boolean var2);

    boolean isBoolean(@NotNull String var1);

    double getDouble(@NotNull String var1);

    double getDouble(@NotNull String var1, double var2);

    boolean isDouble(@NotNull String var1);

    long getLong(@NotNull String var1);

    long getLong(@NotNull String var1, long var2);

    boolean isLong(@NotNull String var1);

    @Nullable
    List<?> getList(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    List<?> getList(@NotNull String var1, @Nullable List<?> var2);

    boolean isList(@NotNull String var1);

    @NotNull
    List<String> getStringList(@NotNull String var1);

    @NotNull
    List<Integer> getIntegerList(@NotNull String var1);

    @NotNull
    List<Boolean> getBooleanList(@NotNull String var1);

    @NotNull
    List<Double> getDoubleList(@NotNull String var1);

    @NotNull
    List<Float> getFloatList(@NotNull String var1);

    @NotNull
    List<Long> getLongList(@NotNull String var1);

    @NotNull
    List<Byte> getByteList(@NotNull String var1);

    @NotNull
    List<Character> getCharacterList(@NotNull String var1);

    @NotNull
    List<Short> getShortList(@NotNull String var1);

    @NotNull
    List<Map<?, ?>> getMapList(@NotNull String var1);

    @Nullable
    <T> T getObject(@NotNull String var1, @NotNull Class<T> var2);

    @Contract("_, _, !null -> !null")
    @Nullable
    <T> T getObject(@NotNull String var1, @NotNull Class<T> var2, @Nullable T var3);

    @Nullable
    <T extends ConfigurationSerializable> T getSerializable(@NotNull String var1, @NotNull Class<T> var2);

    @Contract("_, _, !null -> !null")
    @Nullable
    <T extends ConfigurationSerializable> T getSerializable(@NotNull String var1, @NotNull Class<T> var2, @Nullable T var3);

    @Nullable
    Vector getVector(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    Vector getVector(@NotNull String var1, @Nullable Vector var2);

    boolean isVector(@NotNull String var1);

    @Nullable
    OfflinePlayer getOfflinePlayer(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    OfflinePlayer getOfflinePlayer(@NotNull String var1, @Nullable OfflinePlayer var2);

    boolean isOfflinePlayer(@NotNull String var1);

    @Nullable
    ItemStack getItemStack(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    ItemStack getItemStack(@NotNull String var1, @Nullable ItemStack var2);

    boolean isItemStack(@NotNull String var1);

    @Nullable
    Color getColor(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    Color getColor(@NotNull String var1, @Nullable Color var2);

    boolean isColor(@NotNull String var1);

    @Nullable
    Location getLocation(@NotNull String var1);

    @Contract("_, !null -> !null")
    @Nullable
    Location getLocation(@NotNull String var1, @Nullable Location var2);

    boolean isLocation(@NotNull String var1);

    @Nullable
    ConfigurationSection getConfigurationSection(@NotNull String var1);

    boolean isConfigurationSection(@NotNull String var1);

    @Nullable
    ConfigurationSection getDefaultSection();

    void addDefault(@NotNull String var1, @Nullable Object var2);

    @NotNull
    List<String> getComments(@NotNull String var1);

    @NotNull
    List<String> getInlineComments(@NotNull String var1);

    void setComments(@NotNull String var1, @Nullable List<String> var2);

    void setInlineComments(@NotNull String var1, @Nullable List<String> var2);

    default @Nullable Component getRichMessage(@NotNull String path) {
        return this.getRichMessage(path, null);
    }

    @Contract("_, !null -> !null")
    default @Nullable Component getRichMessage(@NotNull String path, @Nullable Component fallback) {
        return this.getComponent(path, MiniMessage.miniMessage(), fallback);
    }

    default void setRichMessage(@NotNull String path, @Nullable Component value) {
        this.setComponent(path, MiniMessage.miniMessage(), value);
    }

    @Nullable
    default <C extends Component> C getComponent(@NotNull String path, @NotNull ComponentDecoder<? super String, C> decoder) {
        return this.getComponent(path, decoder, null);
    }

    @Contract("_, _, !null -> !null")
    @Nullable
    default <C extends Component> C getComponent(@NotNull String path, @NotNull ComponentDecoder<? super String, C> decoder, @Nullable C fallback) {
        Objects.requireNonNull(decoder, "decoder");
        String value = this.getString(path);
        return (C)decoder.deserializeOr(value, fallback);
    }

    default <C extends Component> void setComponent(@NotNull String path, @NotNull ComponentEncoder<C, String> encoder, @Nullable C value) {
        Objects.requireNonNull(encoder, "encoder");
        this.set(path, encoder.serializeOrNull(value));
    }
}

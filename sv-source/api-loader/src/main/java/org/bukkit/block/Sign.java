package org.bukkit.block;

import io.papermc.paper.math.Position;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.material.Colorable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Sign extends TileState, Colorable {
    @Deprecated
    @NotNull
    List<Component> lines();

    @Deprecated
    @NotNull
    Component line(int var1) throws IndexOutOfBoundsException;

    @Deprecated
    void line(int var1, @NotNull Component var2) throws IndexOutOfBoundsException;

    @Deprecated(since = "1.20")
    @NotNull
    String[] getLines();

    @Deprecated(since = "1.20")
    @NotNull
    String getLine(int var1) throws IndexOutOfBoundsException;

    @Deprecated(since = "1.20")
    void setLine(int var1, @NotNull String var2) throws IndexOutOfBoundsException;

    @Deprecated(since = "1.20.1")
    boolean isEditable();

    @Deprecated(since = "1.20.1")
    void setEditable(boolean var1);

    boolean isWaxed();

    void setWaxed(boolean var1);

    @Deprecated(since = "1.20")
    boolean isGlowingText();

    @Deprecated(since = "1.20")
    void setGlowingText(boolean var1);

    @Deprecated(since = "1.20")
    @NotNull
    @Override
    DyeColor getColor();

    @Deprecated(since = "1.20")
    @Override
    void setColor(@NotNull DyeColor var1);

    @NotNull
    SignSide getSide(@NotNull Side var1);

    @NotNull
    SignSide getTargetSide(@NotNull Player var1);

    @Nullable
    Player getAllowedEditor();

    @Nullable
    UUID getAllowedEditorUniqueId();

    void setAllowedEditorUniqueId(@Nullable UUID var1);

    @NotNull
    default Side getInteractableSideFor(@NotNull Entity entity) {
        return this.getInteractableSideFor(entity.getLocation());
    }

    @NotNull
    default Side getInteractableSideFor(@NotNull Position position) {
        return this.getInteractableSideFor(position.x(), position.z());
    }

    @NotNull
    Side getInteractableSideFor(double var1, double var3);
}

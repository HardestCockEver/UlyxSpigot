package io.papermc.paper.command.brigadier.argument;

import com.mojang.brigadier.arguments.ArgumentType;
import io.papermc.paper.command.brigadier.argument.predicate.BlockInWorldPredicate;
import io.papermc.paper.command.brigadier.argument.predicate.ItemStackPredicate;
import io.papermc.paper.command.brigadier.argument.range.DoubleRangeProvider;
import io.papermc.paper.command.brigadier.argument.range.IntegerRangeProvider;
import io.papermc.paper.command.brigadier.argument.resolvers.AngleResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.BlockPositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.ColumnBlockPositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.ColumnFinePositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.PlayerProfileListResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.RotationResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.EntitySelectorArgumentResolver;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.jetbrains.annotations.ApiStatus.Experimental;

public final class ArgumentTypes {
    public static ArgumentType<EntitySelectorArgumentResolver> entity() {
        return VanillaArgumentProvider.provider().entity();
    }

    public static ArgumentType<EntitySelectorArgumentResolver> entities() {
        return VanillaArgumentProvider.provider().entities();
    }

    public static ArgumentType<PlayerSelectorArgumentResolver> player() {
        return VanillaArgumentProvider.provider().player();
    }

    public static ArgumentType<PlayerSelectorArgumentResolver> players() {
        return VanillaArgumentProvider.provider().players();
    }

    public static ArgumentType<PlayerProfileListResolver> playerProfiles() {
        return VanillaArgumentProvider.provider().playerProfiles();
    }

    public static ArgumentType<BlockPositionResolver> blockPosition() {
        return VanillaArgumentProvider.provider().blockPosition();
    }

    @Experimental
    public static ArgumentType<ColumnBlockPositionResolver> columnBlockPosition() {
        return VanillaArgumentProvider.provider().columnBlockPosition();
    }

    @Experimental
    public static ArgumentType<BlockInWorldPredicate> blockInWorldPredicate() {
        return VanillaArgumentProvider.provider().blockInWorldPredicate();
    }

    public static ArgumentType<FinePositionResolver> finePosition() {
        return finePosition(false);
    }

    public static ArgumentType<FinePositionResolver> finePosition(boolean centerIntegers) {
        return VanillaArgumentProvider.provider().finePosition(centerIntegers);
    }

    @Experimental
    public static ArgumentType<ColumnFinePositionResolver> columnFinePosition() {
        return columnFinePosition(false);
    }

    @Experimental
    public static ArgumentType<ColumnFinePositionResolver> columnFinePosition(boolean centerIntegers) {
        return VanillaArgumentProvider.provider().columnFinePosition(centerIntegers);
    }

    public static ArgumentType<RotationResolver> rotation() {
        return VanillaArgumentProvider.provider().rotation();
    }

    @Experimental
    public static ArgumentType<AngleResolver> angle() {
        return VanillaArgumentProvider.provider().angle();
    }

    @Experimental
    public static ArgumentType<AxisSet> axes() {
        return VanillaArgumentProvider.provider().axes();
    }

    public static ArgumentType<BlockState> blockState() {
        return VanillaArgumentProvider.provider().blockState();
    }

    public static ArgumentType<ItemStack> itemStack() {
        return VanillaArgumentProvider.provider().itemStack();
    }

    public static ArgumentType<ItemStackPredicate> itemPredicate() {
        return VanillaArgumentProvider.provider().itemStackPredicate();
    }

    public static ArgumentType<NamedTextColor> namedColor() {
        return VanillaArgumentProvider.provider().namedColor();
    }

    public static ArgumentType<TextColor> hexColor() {
        return VanillaArgumentProvider.provider().hexColor();
    }

    public static ArgumentType<Component> component() {
        return VanillaArgumentProvider.provider().component();
    }

    public static ArgumentType<Style> style() {
        return VanillaArgumentProvider.provider().style();
    }

    public static ArgumentType<SignedMessageResolver> signedMessage() {
        return VanillaArgumentProvider.provider().signedMessage();
    }

    public static ArgumentType<DisplaySlot> scoreboardDisplaySlot() {
        return VanillaArgumentProvider.provider().scoreboardDisplaySlot();
    }

    public static ArgumentType<NamespacedKey> namespacedKey() {
        return VanillaArgumentProvider.provider().namespacedKey();
    }

    public static ArgumentType<Key> key() {
        return VanillaArgumentProvider.provider().key();
    }

    public static ArgumentType<IntegerRangeProvider> integerRange() {
        return VanillaArgumentProvider.provider().integerRange();
    }

    public static ArgumentType<DoubleRangeProvider> doubleRange() {
        return VanillaArgumentProvider.provider().doubleRange();
    }

    public static ArgumentType<World> world() {
        return VanillaArgumentProvider.provider().world();
    }

    public static ArgumentType<GameMode> gameMode() {
        return VanillaArgumentProvider.provider().gameMode();
    }

    public static ArgumentType<HeightMap> heightMap() {
        return VanillaArgumentProvider.provider().heightMap();
    }

    public static ArgumentType<UUID> uuid() {
        return VanillaArgumentProvider.provider().uuid();
    }

    public static ArgumentType<Criteria> objectiveCriteria() {
        return VanillaArgumentProvider.provider().objectiveCriteria();
    }

    public static ArgumentType<LookAnchor> entityAnchor() {
        return VanillaArgumentProvider.provider().entityAnchor();
    }

    public static ArgumentType<Integer> time() {
        return time(0);
    }

    public static ArgumentType<Integer> time(int mintime) {
        return VanillaArgumentProvider.provider().time(mintime);
    }

    public static ArgumentType<Mirror> templateMirror() {
        return VanillaArgumentProvider.provider().templateMirror();
    }

    public static ArgumentType<StructureRotation> templateRotation() {
        return VanillaArgumentProvider.provider().templateRotation();
    }

    public static <T> ArgumentType<T> resource(RegistryKey<T> registryKey) {
        return VanillaArgumentProvider.provider().resource(registryKey);
    }

    public static <T> ArgumentType<TypedKey<T>> resourceKey(RegistryKey<T> registryKey) {
        return VanillaArgumentProvider.provider().resourceKey(registryKey);
    }

    private ArgumentTypes() {
    }
}

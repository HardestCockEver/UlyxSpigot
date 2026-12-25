package io.papermc.paper.datacomponent.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.tag.TagKey;
import io.papermc.paper.text.Filtered;
import java.util.Optional;
import java.util.ServiceLoader;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.util.TriState;
import org.bukkit.JukeboxSong;
import org.bukkit.block.BlockType;
import org.bukkit.damage.DamageType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.map.MapCursor;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Internal
interface ItemComponentTypesBridge {
    Optional<ItemComponentTypesBridge> BRIDGE = ServiceLoader.load(ItemComponentTypesBridge.class, ItemComponentTypesBridge.class.getClassLoader()).findFirst();

    static ItemComponentTypesBridge bridge() {
        return BRIDGE.orElseThrow();
    }

    ChargedProjectiles.Builder chargedProjectiles();

    PotDecorations.Builder potDecorations();

    ItemLore.Builder lore();

    ItemEnchantments.Builder enchantments();

    ItemAttributeModifiers.Builder modifiers();

    FoodProperties.Builder food();

    DyedItemColor.Builder dyedItemColor();

    PotionContents.Builder potionContents();

    BundleContents.Builder bundleContents();

    SuspiciousStewEffects.Builder suspiciousStewEffects();

    MapItemColor.Builder mapItemColor();

    MapDecorations.Builder mapDecorations();

    MapDecorations.DecorationEntry decorationEntry(MapCursor.Type var1, double var2, double var4, float var6);

    SeededContainerLoot.Builder seededContainerLoot(Key var1);

    WrittenBookContent.Builder writtenBookContent(Filtered<String> var1, String var2);

    WritableBookContent.Builder writeableBookContent();

    ItemArmorTrim.Builder itemArmorTrim(ArmorTrim var1);

    LodestoneTracker.Builder lodestoneTracker();

    Fireworks.Builder fireworks();

    ResolvableProfile.Builder resolvableProfile();

    ResolvableProfile.SkinPatchBuilder skinPatch();

    ResolvableProfile.SkinPatch emptySkinPatch();

    ResolvableProfile resolvableProfile(PlayerProfile var1);

    BannerPatternLayers.Builder bannerPatternLayers();

    BlockItemDataProperties.Builder blockItemStateProperties();

    ItemContainerContents.Builder itemContainerContents();

    JukeboxPlayable.Builder jukeboxPlayable(JukeboxSong var1);

    Tool.Builder tool();

    Tool.Rule rule(RegistryKeySet<BlockType> var1, @Nullable Float var2, TriState var3);

    ItemAdventurePredicate.Builder itemAdventurePredicate();

    CustomModelData.Builder customModelData();

    MapId mapId(int var1);

    UseRemainder useRemainder(ItemStack var1);

    Consumable.Builder consumable();

    UseCooldown.Builder useCooldown(float var1);

    DamageResistant damageResistant(TagKey<DamageType> var1);

    Enchantable enchantable(int var1);

    Repairable repairable(RegistryKeySet<ItemType> var1);

    Equippable.Builder equippable(EquipmentSlot var1);

    DeathProtection.Builder deathProtection();

    OminousBottleAmplifier ominousBottleAmplifier(int var1);

    BlocksAttacks.Builder blocksAttacks();

    TooltipDisplay.Builder tooltipDisplay();

    Weapon.Builder weapon();

    KineticWeapon.Builder kineticWeapon();

    UseEffects.Builder useEffects();

    PiercingWeapon.Builder piercingWeapon();

    AttackRange.Builder attackRange();

    SwingAnimation.Builder swingAnimation();

    KineticWeapon.Condition kineticWeaponCondition(int var1, float var2, float var3);
}

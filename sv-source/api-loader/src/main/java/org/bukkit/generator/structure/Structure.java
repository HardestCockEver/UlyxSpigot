package org.bukkit.generator.structure;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public abstract class Structure implements Keyed {
    public static final Structure ANCIENT_CITY = getStructure("ancient_city");
    public static final Structure BASTION_REMNANT = getStructure("bastion_remnant");
    public static final Structure BURIED_TREASURE = getStructure("buried_treasure");
    public static final Structure DESERT_PYRAMID = getStructure("desert_pyramid");
    public static final Structure END_CITY = getStructure("end_city");
    public static final Structure FORTRESS = getStructure("fortress");
    public static final Structure IGLOO = getStructure("igloo");
    public static final Structure JUNGLE_PYRAMID = getStructure("jungle_pyramid");
    public static final Structure MANSION = getStructure("mansion");
    public static final Structure MINESHAFT = getStructure("mineshaft");
    public static final Structure MINESHAFT_MESA = getStructure("mineshaft_mesa");
    public static final Structure MONUMENT = getStructure("monument");
    public static final Structure NETHER_FOSSIL = getStructure("nether_fossil");
    public static final Structure OCEAN_RUIN_COLD = getStructure("ocean_ruin_cold");
    public static final Structure OCEAN_RUIN_WARM = getStructure("ocean_ruin_warm");
    public static final Structure PILLAGER_OUTPOST = getStructure("pillager_outpost");
    public static final Structure RUINED_PORTAL = getStructure("ruined_portal");
    public static final Structure RUINED_PORTAL_DESERT = getStructure("ruined_portal_desert");
    public static final Structure RUINED_PORTAL_JUNGLE = getStructure("ruined_portal_jungle");
    public static final Structure RUINED_PORTAL_MOUNTAIN = getStructure("ruined_portal_mountain");
    public static final Structure RUINED_PORTAL_NETHER = getStructure("ruined_portal_nether");
    public static final Structure RUINED_PORTAL_OCEAN = getStructure("ruined_portal_ocean");
    public static final Structure RUINED_PORTAL_SWAMP = getStructure("ruined_portal_swamp");
    public static final Structure SHIPWRECK = getStructure("shipwreck");
    public static final Structure SHIPWRECK_BEACHED = getStructure("shipwreck_beached");
    public static final Structure STRONGHOLD = getStructure("stronghold");
    public static final Structure SWAMP_HUT = getStructure("swamp_hut");
    public static final Structure TRAIL_RUINS = getStructure("trail_ruins");
    public static final Structure TRIAL_CHAMBERS = getStructure("trial_chambers");
    public static final Structure VILLAGE_DESERT = getStructure("village_desert");
    public static final Structure VILLAGE_PLAINS = getStructure("village_plains");
    public static final Structure VILLAGE_SAVANNA = getStructure("village_savanna");
    public static final Structure VILLAGE_SNOWY = getStructure("village_snowy");
    public static final Structure VILLAGE_TAIGA = getStructure("village_taiga");

    @NotNull
    private static Structure getStructure(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getOrThrow(Key.key("minecraft", key));
    }

    @NotNull
    public abstract StructureType getStructureType();

    @Deprecated(since = "1.20.4", forRemoval = true)
    @NotNull
    @Override
    public abstract NamespacedKey getKey();

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Override
    public @NotNull Key key() {
        return Keyed.super.key();
    }
}

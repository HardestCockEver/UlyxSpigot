package org.bukkit;

import com.google.common.base.Enums;
import com.google.common.collect.Iterables;
import com.google.common.collect.Maps;
import java.util.List;
import java.util.Map;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum Effect {
    CLICK2(1000, Effect.Type.SOUND),
    CLICK1(1001, Effect.Type.SOUND),
    BOW_FIRE(1002, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    DOOR_TOGGLE(1006, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    IRON_DOOR_TOGGLE(1005, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    TRAPDOOR_TOGGLE(1007, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    IRON_TRAPDOOR_TOGGLE(1037, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    FENCE_GATE_TOGGLE(1008, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    DOOR_CLOSE(1012, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    IRON_DOOR_CLOSE(1011, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    TRAPDOOR_CLOSE(1013, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    IRON_TRAPDOOR_CLOSE(1036, Effect.Type.SOUND),
    @Deprecated(since = "1.19.3", forRemoval = true)
    FENCE_GATE_CLOSE(1014, Effect.Type.SOUND),
    EXTINGUISH(1009, Effect.Type.SOUND),
    RECORD_PLAY(1010, Effect.Type.SOUND, Material.class),
    GHAST_SHRIEK(1015, Effect.Type.SOUND),
    GHAST_SHOOT(1016, Effect.Type.SOUND),
    BLAZE_SHOOT(1018, Effect.Type.SOUND),
    ZOMBIE_CHEW_WOODEN_DOOR(1019, Effect.Type.SOUND),
    ZOMBIE_CHEW_IRON_DOOR(1020, Effect.Type.SOUND),
    ZOMBIE_DESTROY_DOOR(1021, Effect.Type.SOUND),
    SMOKE(2000, Effect.Type.VISUAL, BlockFace.class),
    STEP_SOUND(2001, Effect.Type.SOUND, BlockData.class, Material.class),
    POTION_BREAK(2002, Effect.Type.VISUAL, Color.class),
    INSTANT_POTION_BREAK(2007, Effect.Type.VISUAL, Color.class),
    ENDER_SIGNAL(2003, Effect.Type.VISUAL),
    MOBSPAWNER_FLAMES(2004, Effect.Type.VISUAL),
    BREWING_STAND_BREW(1035, Effect.Type.SOUND),
    CHORUS_FLOWER_GROW(1033, Effect.Type.SOUND),
    CHORUS_FLOWER_DEATH(1034, Effect.Type.SOUND),
    PORTAL_TRAVEL(1032, Effect.Type.SOUND),
    @Deprecated(forRemoval = true, since = "1.21")
    ENDEREYE_LAUNCH(1003, Effect.Type.SOUND),
    FIREWORK_SHOOT(1004, Effect.Type.SOUND),
    @Deprecated(forRemoval = true, since = "1.20.5")
    VILLAGER_PLANT_GROW(2005, Effect.Type.VISUAL, Integer.class),
    DRAGON_BREATH(2006, Effect.Type.VISUAL),
    ANVIL_BREAK(1029, Effect.Type.SOUND),
    ANVIL_USE(1030, Effect.Type.SOUND),
    ANVIL_LAND(1031, Effect.Type.SOUND),
    ENDERDRAGON_SHOOT(1017, Effect.Type.SOUND),
    WITHER_BREAK_BLOCK(1022, Effect.Type.SOUND),
    WITHER_SHOOT(1024, Effect.Type.SOUND),
    ZOMBIE_INFECT(1026, Effect.Type.SOUND),
    ZOMBIE_CONVERTED_VILLAGER(1027, Effect.Type.SOUND),
    BAT_TAKEOFF(1025, Effect.Type.SOUND),
    END_GATEWAY_SPAWN(3000, Effect.Type.VISUAL),
    ENDERDRAGON_GROWL(3001, Effect.Type.SOUND),
    PHANTOM_BITE(1039, Effect.Type.SOUND),
    ZOMBIE_CONVERTED_TO_DROWNED(1040, Effect.Type.SOUND),
    HUSK_CONVERTED_TO_ZOMBIE(1041, Effect.Type.SOUND),
    GRINDSTONE_USE(1042, Effect.Type.SOUND),
    BOOK_PAGE_TURN(1043, Effect.Type.SOUND),
    SMITHING_TABLE_USE(1044, Effect.Type.SOUND),
    POINTED_DRIPSTONE_LAND(1045, Effect.Type.SOUND),
    POINTED_DRIPSTONE_DRIP_LAVA_INTO_CAULDRON(1046, Effect.Type.SOUND),
    POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON(1047, Effect.Type.SOUND),
    SKELETON_CONVERTED_TO_STRAY(1048, Effect.Type.SOUND),
    COMPOSTER_FILL_ATTEMPT(1500, Effect.Type.VISUAL, Boolean.class),
    LAVA_INTERACT(1501, Effect.Type.VISUAL),
    REDSTONE_TORCH_BURNOUT(1502, Effect.Type.VISUAL),
    END_PORTAL_FRAME_FILL(1503, Effect.Type.VISUAL),
    DRIPPING_DRIPSTONE(1504, Effect.Type.VISUAL),
    BONE_MEAL_USE(1505, Effect.Type.VISUAL, Integer.class),
    ENDER_DRAGON_DESTROY_BLOCK(2008, Effect.Type.VISUAL),
    SPONGE_DRY(2009, Effect.Type.VISUAL),
    ELECTRIC_SPARK(3002, Effect.Type.VISUAL, Axis.class),
    COPPER_WAX_ON(3003, Effect.Type.VISUAL),
    COPPER_WAX_OFF(3004, Effect.Type.VISUAL),
    OXIDISED_COPPER_SCRAPE(3005, Effect.Type.VISUAL),
    WITHER_SPAWNED(1023, Effect.Type.SOUND),
    ENDER_DRAGON_DEATH(1028, Effect.Type.SOUND),
    END_PORTAL_CREATED_IN_OVERWORLD(1038, Effect.Type.SOUND),
    SOUND_STOP_JUKEBOX_SONG(1011, Effect.Type.SOUND),
    CRAFTER_CRAFT(1049, Effect.Type.SOUND),
    CRAFTER_FAIL(1050, Effect.Type.SOUND),
    SHOOT_WHITE_SMOKE(2010, Effect.Type.VISUAL, BlockFace.class),
    BEE_GROWTH(2011, Effect.Type.VISUAL, Integer.class),
    TURTLE_EGG_PLACEMENT(2012, Effect.Type.VISUAL, Integer.class),
    SMASH_ATTACK(2013, Effect.Type.VISUAL, Integer.class),
    PARTICLES_SCULK_CHARGE(3006, Effect.Type.VISUAL, Integer.class),
    PARTICLES_SCULK_SHRIEK(3007, Effect.Type.SOUND),
    PARTICLES_AND_SOUND_BRUSH_BLOCK_COMPLETE(3008, Effect.Type.VISUAL, BlockData.class),
    PARTICLES_EGG_CRACK(3009, Effect.Type.VISUAL),
    @Deprecated(forRemoval = true, since = "1.20.5")
    GUST_DUST(3010, Effect.Type.VISUAL),
    TRIAL_SPAWNER_SPAWN(3011, Effect.Type.VISUAL, Boolean.class),
    TRIAL_SPAWNER_SPAWN_MOB_AT(3012, Effect.Type.VISUAL, Boolean.class),
    TRIAL_SPAWNER_DETECT_PLAYER(3013, Effect.Type.VISUAL, Integer.class),
    TRIAL_SPAWNER_EJECT_ITEM(3014, Effect.Type.VISUAL),
    VAULT_ACTIVATE(3015, Effect.Type.VISUAL, Boolean.class),
    VAULT_DEACTIVATE(3016, Effect.Type.VISUAL, Boolean.class),
    VAULT_EJECT_ITEM(3017, Effect.Type.VISUAL),
    SPAWN_COBWEB(3018, Effect.Type.VISUAL),
    TRIAL_SPAWNER_DETECT_PLAYER_OMINOUS(3019, Effect.Type.VISUAL, Integer.class),
    TRIAL_SPAWNER_BECOME_OMINOUS(3020, Effect.Type.VISUAL, Boolean.class),
    TRIAL_SPAWNER_SPAWN_ITEM(3021, Effect.Type.VISUAL, Boolean.class),
    SOUND_WITH_CHARGE_SHOT(1051, Effect.Type.SOUND);

    private final int id;
    private final Effect.Type type;
    private final List<Class<?>> data;
    private static final Map<Integer, Effect> BY_ID = Maps.newHashMap();

    private Effect(int id, Effect.Type type) {
        this(id, type, (Class<?>[])null);
    }

    private Effect(int id, Effect.Type type, Class<?>... data) {
        this.id = id;
        this.type = type;
        this.data = data != null ? List.of(data) : null;
    }

    @Internal
    public int getId() {
        return this.id;
    }

    @Deprecated
    @NotNull
    public Effect.Type getType() {
        return this.type;
    }

    @Nullable
    public Class<?> getData() {
        return this.data == null ? null : this.data.get(0);
    }

    @Internal
    public boolean isApplicable(Object obj) {
        return this.data != null && Iterables.any(this.data, aClass -> aClass.isAssignableFrom(obj.getClass()));
    }

    @Internal
    @Nullable
    public static Effect getById(int id) {
        return BY_ID.get(id);
    }

    static {
        for (Effect effect : values()) {
            if (!Enums.getField(effect).isAnnotationPresent(Deprecated.class)) {
                BY_ID.put(effect.id, effect);
            }
        }
    }

    @Deprecated
    public static enum Type {
        SOUND,
        VISUAL;
    }
}

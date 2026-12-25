package org.bukkit.entity;

import com.destroystokyo.paper.entity.villager.Reputation;
import com.google.common.base.Preconditions;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.translation.Translatable;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface Villager extends AbstractVillager {
    @NotNull
    Villager.Profession getProfession();

    void setProfession(@NotNull Villager.Profession var1);

    @NotNull
    Villager.Type getVillagerType();

    void setVillagerType(@NotNull Villager.Type var1);

    int getVillagerLevel();

    void setVillagerLevel(int var1);

    int getVillagerExperience();

    void setVillagerExperience(int var1);

    boolean increaseLevel(int var1);

    boolean addTrades(int var1);

    int getRestocksToday();

    void setRestocksToday(int var1);

    boolean sleep(@NotNull Location var1);

    void wakeup();

    void shakeHead();

    @Nullable
    ZombieVillager zombify();

    @NotNull
    Reputation getReputation(@NotNull UUID var1);

    @NotNull
    Map<UUID, Reputation> getReputations();

    void setReputation(@NotNull UUID var1, @NotNull Reputation var2);

    void setReputations(@NotNull Map<UUID, Reputation> var1);

    void clearReputations();

    void updateDemand();

    void restock();

    public interface Profession extends OldEnum<Villager.Profession>, Keyed, Translatable {
        Villager.Profession ARMORER = getProfession("armorer");
        Villager.Profession BUTCHER = getProfession("butcher");
        Villager.Profession CARTOGRAPHER = getProfession("cartographer");
        Villager.Profession CLERIC = getProfession("cleric");
        Villager.Profession FARMER = getProfession("farmer");
        Villager.Profession FISHERMAN = getProfession("fisherman");
        Villager.Profession FLETCHER = getProfession("fletcher");
        Villager.Profession LEATHERWORKER = getProfession("leatherworker");
        Villager.Profession LIBRARIAN = getProfession("librarian");
        Villager.Profession MASON = getProfession("mason");
        Villager.Profession NITWIT = getProfession("nitwit");
        Villager.Profession NONE = getProfession("none");
        Villager.Profession SHEPHERD = getProfession("shepherd");
        Villager.Profession TOOLSMITH = getProfession("toolsmith");
        Villager.Profession WEAPONSMITH = getProfession("weaponsmith");

        @NotNull
        private static Villager.Profession getProfession(@NotNull @Value String key) {
            return Registry.VILLAGER_PROFESSION.getOrThrow(Key.key("minecraft", key));
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Villager.Profession valueOf(@NotNull String name) {
            NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            Villager.Profession profession = key == null ? null : Registry.VILLAGER_PROFESSION.get(key);
            Preconditions.checkArgument(profession != null, "No villager profession found with the name %s", name);
            return profession;
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Villager.Profession[] values() {
            return Registry.VILLAGER_PROFESSION.stream().toArray(Villager.Profession[]::new);
        }

        @NotNull
        default String translationKey() {
            return "entity.minecraft.villager." + this.getKey().getKey();
        }
    }

    public interface Type extends OldEnum<Villager.Type>, Keyed {
        Villager.Type DESERT = getType("desert");
        Villager.Type JUNGLE = getType("jungle");
        Villager.Type PLAINS = getType("plains");
        Villager.Type SAVANNA = getType("savanna");
        Villager.Type SNOW = getType("snow");
        Villager.Type SWAMP = getType("swamp");
        Villager.Type TAIGA = getType("taiga");

        @NotNull
        private static Villager.Type getType(@NotNull @Value String key) {
            return Registry.VILLAGER_TYPE.getOrThrow(Key.key("minecraft", key));
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Villager.Type valueOf(@NotNull String name) {
            NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            Villager.Type type = key == null ? null : Registry.VILLAGER_TYPE.get(key);
            Preconditions.checkArgument(type != null, "No villager type found with the name %s", name);
            return type;
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Villager.Type[] values() {
            return Registry.VILLAGER_TYPE.stream().toArray(Villager.Type[]::new);
        }
    }
}

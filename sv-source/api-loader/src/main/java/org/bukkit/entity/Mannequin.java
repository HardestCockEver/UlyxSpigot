package org.bukkit.entity;

import com.destroystokyo.paper.SkinParts;
import io.papermc.paper.InternalAPIBridge;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.MainHand;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Mannequin extends LivingEntity {
    static Set<Pose> validPoses() {
        return InternalAPIBridge.get().validMannequinPoses();
    }

    static ResolvableProfile defaultProfile() {
        return InternalAPIBridge.get().defaultMannequinProfile();
    }

    static Component defaultDescription() {
        return InternalAPIBridge.get().defaultMannequinDescription();
    }

    ResolvableProfile getProfile();

    void setProfile(ResolvableProfile var1);

    SkinParts.Mutable getSkinParts();

    void setSkinParts(SkinParts var1);

    boolean isImmovable();

    void setImmovable(boolean var1);

    @Nullable Component getDescription();

    void setDescription(@Nullable Component var1);

    MainHand getMainHand();

    void setMainHand(MainHand var1);

    @Override
    EntityEquipment getEquipment();
}

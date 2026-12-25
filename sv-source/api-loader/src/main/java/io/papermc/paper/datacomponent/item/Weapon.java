package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface Weapon {
    static Weapon.Builder weapon() {
        return ItemComponentTypesBridge.bridge().weapon();
    }

    int itemDamagePerAttack();

    float disableBlockingForSeconds();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<Weapon> {
        Weapon.Builder itemDamagePerAttack(int var1);

        Weapon.Builder disableBlockingForSeconds(float var1);
    }
}

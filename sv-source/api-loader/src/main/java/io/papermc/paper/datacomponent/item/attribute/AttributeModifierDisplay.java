package io.papermc.paper.datacomponent.item.attribute;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface AttributeModifierDisplay {
    @Contract(value = "-> new", pure = true)
    static AttributeModifierDisplay.Default reset() {
        return AttributeModifierDisplayBridge.bridge().reset();
    }

    @Contract(value = "-> new", pure = true)
    static AttributeModifierDisplay.Hidden hidden() {
        return AttributeModifierDisplayBridge.bridge().hidden();
    }

    @Contract(value = "_ -> new", pure = true)
    static AttributeModifierDisplay.OverrideText override(ComponentLike text) {
        return AttributeModifierDisplayBridge.bridge().override(text);
    }

    @Experimental
    @NonExtendable
    public interface Default extends AttributeModifierDisplay {
    }

    @Experimental
    @NonExtendable
    public interface Hidden extends AttributeModifierDisplay {
    }

    @Experimental
    @NonExtendable
    public interface OverrideText extends AttributeModifierDisplay {
        Component text();
    }
}

package io.papermc.paper.advancement;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.translation.Translatable;
import net.kyori.adventure.util.Index;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface AdvancementDisplay {
    AdvancementDisplay.Frame frame();

    Component title();

    Component description();

    ItemStack icon();

    boolean doesShowToast();

    boolean doesAnnounceToChat();

    boolean isHidden();

    @Nullable NamespacedKey backgroundPath();

    Component displayName();

    public static enum Frame implements Translatable {
        CHALLENGE("challenge", NamedTextColor.DARK_PURPLE),
        GOAL("goal", NamedTextColor.GREEN),
        TASK("task", NamedTextColor.GREEN);

        public static final Index<String, AdvancementDisplay.Frame> NAMES = Index.create(AdvancementDisplay.Frame.class, frame -> frame.name);
        private final String name;
        private final TextColor color;

        private Frame(final String name, final TextColor color) {
            this.name = name;
            this.color = color;
        }

        public TextColor color() {
            return this.color;
        }

        public String translationKey() {
            return "advancements.toast." + this.name;
        }
    }
}

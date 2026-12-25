package com.destroystokyo.paper.event.server;

import com.google.common.base.Preconditions;
import io.papermc.paper.util.TransformingRandomAccessList;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.examination.Examinable;
import net.kyori.examination.ExaminableProperty;
import net.kyori.examination.string.StringExaminer;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class AsyncTabCompleteEvent extends Event implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final CommandSender sender;
    private final String buffer;
    private final boolean isCommand;
    private final @Nullable Location location;
    private final List<AsyncTabCompleteEvent.Completion> completions = new ArrayList<>();
    private final List<String> stringCompletions = new TransformingRandomAccessList<>(
        this.completions, AsyncTabCompleteEvent.Completion::suggestion, AsyncTabCompleteEvent.Completion::completion
    );
    private boolean handled;
    private boolean cancelled;

    @Internal
    public AsyncTabCompleteEvent(CommandSender sender, String buffer, boolean isCommand, @Nullable Location loc) {
        super(true);
        this.sender = sender;
        this.buffer = buffer;
        this.isCommand = isCommand;
        this.location = loc;
    }

    @Deprecated
    @Internal
    public AsyncTabCompleteEvent(CommandSender sender, List<String> completions, String buffer, boolean isCommand, @Nullable Location loc) {
        super(true);
        this.sender = sender;
        this.completions.addAll(fromStrings(completions));
        this.buffer = buffer;
        this.isCommand = isCommand;
        this.location = loc;
    }

    public CommandSender getSender() {
        return this.sender;
    }

    public List<String> getCompletions() {
        return this.stringCompletions;
    }

    public void setCompletions(List<String> completions) {
        Preconditions.checkArgument(completions != null, "Completions list cannot be null");
        if (completions != this.stringCompletions) {
            this.completions.clear();
            this.completions.addAll(fromStrings(completions));
        }
    }

    public List<AsyncTabCompleteEvent.Completion> completions() {
        return this.completions;
    }

    public void completions(List<AsyncTabCompleteEvent.Completion> newCompletions) {
        Preconditions.checkArgument(newCompletions != null, "new completions cannot be null");
        this.completions.clear();
        this.completions.addAll(newCompletions);
    }

    public String getBuffer() {
        return this.buffer;
    }

    public boolean isCommand() {
        return this.isCommand;
    }

    public @Nullable Location getLocation() {
        return this.location != null ? this.location.clone() : null;
    }

    public boolean isHandled() {
        return !this.completions.isEmpty() || this.handled;
    }

    public void setHandled(boolean handled) {
        this.handled = handled;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    private static List<AsyncTabCompleteEvent.Completion> fromStrings(List<String> suggestions) {
        List<AsyncTabCompleteEvent.Completion> list = new ArrayList<>(suggestions.size());

        for (String suggestion : suggestions) {
            list.add(new AsyncTabCompleteEvent.CompletionImpl(suggestion, null));
        }

        return list;
    }

    public interface Completion extends Examinable {
        String suggestion();

        @Nullable Component tooltip();

        @Deprecated(forRemoval = true, since = "1.21.11")
        default Stream<? extends ExaminableProperty> examinableProperties() {
            return Stream.of(ExaminableProperty.of("suggestion", this.suggestion()), ExaminableProperty.of("tooltip", this.tooltip()));
        }

        static AsyncTabCompleteEvent.Completion completion(String suggestion) {
            return new AsyncTabCompleteEvent.CompletionImpl(suggestion, null);
        }

        static AsyncTabCompleteEvent.Completion completion(String suggestion, @Nullable Component tooltip) {
            return new AsyncTabCompleteEvent.CompletionImpl(suggestion, tooltip);
        }
    }

    @Internal
    static final class CompletionImpl implements AsyncTabCompleteEvent.Completion {
        private final String suggestion;
        private final @Nullable Component tooltip;

        CompletionImpl(String suggestion, @Nullable Component tooltip) {
            this.suggestion = suggestion;
            this.tooltip = tooltip;
        }

        @Override
        public String suggestion() {
            return this.suggestion;
        }

        @Override
        public @Nullable Component tooltip() {
            return this.tooltip;
        }

        @Override
        public boolean equals(@Nullable Object o) {
            if (this == o) {
                return true;
            } else if (o != null && this.getClass() == o.getClass()) {
                AsyncTabCompleteEvent.CompletionImpl that = (AsyncTabCompleteEvent.CompletionImpl)o;
                return this.suggestion.equals(that.suggestion) && Objects.equals(this.tooltip, that.tooltip);
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.suggestion, this.tooltip);
        }

        @Override
        public String toString() {
            return (String)StringExaminer.simpleEscaping().examine(this);
        }
    }
}

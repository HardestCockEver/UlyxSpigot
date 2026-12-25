package co.aikar.timings;

import co.aikar.util.LoadingMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class TimingIdentifier {
    static final Map<String, TimingIdentifier.TimingGroup> GROUP_MAP = LoadingMap.of(new ConcurrentHashMap<>(64, 0.5F), TimingIdentifier.TimingGroup::new);
    private static final TimingIdentifier.TimingGroup DEFAULT_GROUP = getGroup("Minecraft");
    final String group;
    final String name;
    final TimingHandler groupHandler;
    private final int hashCode;

    TimingIdentifier(@Nullable String group, @NotNull String name, @Nullable Timing groupHandler) {
        this.group = group != null ? group : DEFAULT_GROUP.name;
        this.name = name;
        this.groupHandler = groupHandler != null ? groupHandler.getTimingHandler() : null;
        this.hashCode = 31 * this.group.hashCode() + this.name.hashCode();
    }

    @NotNull
    static TimingIdentifier.TimingGroup getGroup(@Nullable String groupName) {
        return groupName == null ? DEFAULT_GROUP : GROUP_MAP.get(groupName);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null) {
            return false;
        } else {
            TimingIdentifier that = (TimingIdentifier)o;
            return Objects.equals(this.group, that.group) && Objects.equals(this.name, that.name);
        }
    }

    @Override
    public int hashCode() {
        return this.hashCode;
    }

    @Override
    public String toString() {
        return "TimingIdentifier{id=" + this.group + ":" + this.name + "}";
    }

    static class TimingGroup {
        private static AtomicInteger idPool = new AtomicInteger(1);
        final int id = idPool.getAndIncrement();
        final String name;
        final List<TimingHandler> handlers = Collections.synchronizedList(new ArrayList<>(64));

        private TimingGroup(String name) {
            this.name = name;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            } else if (o != null && this.getClass() == o.getClass()) {
                TimingIdentifier.TimingGroup that = (TimingIdentifier.TimingGroup)o;
                return this.id == that.id;
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return this.id;
        }
    }
}

package co.aikar.timings;

import co.aikar.util.JSONUtil;
import com.google.common.base.Function;
import java.util.List;
import org.jetbrains.annotations.NotNull;

class TimingHistoryEntry {
    final TimingData data;
    private final TimingData[] children;

    TimingHistoryEntry(@NotNull TimingHandler handler) {
        this.data = handler.record.clone();
        this.children = handler.cloneChildren();
    }

    @NotNull
    List<Object> export() {
        List<Object> result = this.data.export();
        if (this.children.length > 0) {
            result.add(JSONUtil.toArrayMapper(this.children, new Function<TimingData, Object>() {
                @NotNull
                public Object apply(TimingData child) {
                    return child.export();
                }
            }));
        }

        return result;
    }
}

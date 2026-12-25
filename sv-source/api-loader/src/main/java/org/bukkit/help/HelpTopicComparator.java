package org.bukkit.help;

import java.util.Comparator;
import org.jetbrains.annotations.NotNull;

public final class HelpTopicComparator implements Comparator<HelpTopic> {
    private static final HelpTopicComparator.TopicNameComparator tnc = new HelpTopicComparator.TopicNameComparator();
    private static final HelpTopicComparator htc = new HelpTopicComparator();

    @NotNull
    public static HelpTopicComparator.TopicNameComparator topicNameComparatorInstance() {
        return tnc;
    }

    @NotNull
    public static HelpTopicComparator helpTopicComparatorInstance() {
        return htc;
    }

    private HelpTopicComparator() {
    }

    public int compare(@NotNull HelpTopic lhs, @NotNull HelpTopic rhs) {
        return tnc.compare(lhs.getName(), rhs.getName());
    }

    public static final class TopicNameComparator implements Comparator<String> {
        private TopicNameComparator() {
        }

        public int compare(@NotNull String lhs, @NotNull String rhs) {
            boolean lhsStartSlash = lhs.startsWith("/");
            boolean rhsStartSlash = rhs.startsWith("/");
            if (lhsStartSlash && !rhsStartSlash) {
                return 1;
            } else {
                return !lhsStartSlash && rhsStartSlash ? -1 : lhs.compareToIgnoreCase(rhs);
            }
        }
    }
}

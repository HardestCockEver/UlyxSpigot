package org.bukkit.plugin;

import java.util.Collection;
import org.jetbrains.annotations.NotNull;

public class UnknownDependencyException extends RuntimeException {
    private static final long serialVersionUID = 5721389371901775895L;

    public UnknownDependencyException(Throwable throwable) {
        super(throwable);
    }

    public UnknownDependencyException(String message) {
        super(message);
    }

    public UnknownDependencyException(Throwable throwable, String message) {
        super(message, throwable);
    }

    public UnknownDependencyException() {
    }

    public UnknownDependencyException(@NotNull Collection<String> missingDependencies, @NotNull String pluginName) {
        this(
            "Unknown/missing dependency plugins: ["
                + String.join(", ", missingDependencies)
                + "]. Please download and install these plugins to run '"
                + pluginName
                + "'."
        );
    }
}

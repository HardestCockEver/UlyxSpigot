package com.destroystokyo.paper.utils;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import org.bukkit.plugin.PluginDescriptionFile;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PaperPluginLogger extends Logger {
    @Deprecated(forRemoval = true)
    public static Logger getLogger(PluginDescriptionFile description) {
        return getLogger((PluginMeta)description);
    }

    public static Logger getLogger(PluginMeta meta) {
        Logger logger = new PaperPluginLogger(meta);
        if (!LogManager.getLogManager().addLogger(logger)) {
            logger = LogManager.getLogManager().getLogger(meta.getLoggerPrefix() != null ? meta.getLoggerPrefix() : meta.getName());
        }

        return logger;
    }

    private PaperPluginLogger(PluginMeta meta) {
        super(meta.getLoggerPrefix() != null ? meta.getLoggerPrefix() : meta.getName(), null);
    }

    @Override
    public void setParent(Logger parent) {
        if (this.getParent() != null) {
            this.warning("Ignoring attempt to change parent of plugin logger");
        } else {
            this.log(Level.FINE, "Setting plugin logger parent to {0}", parent);
            super.setParent(parent);
        }
    }
}

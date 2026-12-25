package com.destroystokyo.paper.console;

import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.console.BrigadierCommandHighlighter;
import io.papermc.paper.console.BrigadierCompletionMatcher;
import io.papermc.paper.console.BrigadierConsoleParser;
import java.nio.file.Paths;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecrell.terminalconsole.SimpleTerminalConsole;
import org.bukkit.craftbukkit.command.ConsoleCommandCompleter;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.LineReader.Option;

public final class PaperConsole extends SimpleTerminalConsole {
    private final DedicatedServer server;

    public PaperConsole(DedicatedServer server) {
        this.server = server;
    }

    protected LineReader buildReader(LineReaderBuilder builder) {
        builder.appName("UlyxSpigot")
            .variable("history-file", Paths.get(".console_history"))
            .completer(new ConsoleCommandCompleter(this.server))
            .option(Option.COMPLETE_IN_WORD, true);
        if (GlobalConfiguration.get().console.enableBrigadierHighlighting) {
            builder.highlighter(new BrigadierCommandHighlighter(this.server));
        }

        if (GlobalConfiguration.get().console.enableBrigadierCompletions) {
            System.setProperty("org.jline.reader.support.parsedline", "true");
            builder.parser(new BrigadierConsoleParser(this.server));
            builder.completionMatcher(new BrigadierCompletionMatcher());
        }

        return super.buildReader(builder);
    }

    protected boolean isRunning() {
        return !this.server.isStopped() && this.server.isRunning();
    }

    protected void runCommand(String command) {
        this.server.handleConsoleInput(command, this.server.createCommandSourceStack());
    }

    protected void shutdown() {
        this.server.halt(false);
    }
}

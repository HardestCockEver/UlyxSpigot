package org.bukkit.command;

import org.jetbrains.annotations.NotNull;

public class MultipleCommandAlias extends Command {
    private Command[] commands;

    public MultipleCommandAlias(@NotNull String name, @NotNull Command[] commands) {
        super(name);
        this.commands = commands;
    }

    @NotNull
    public Command[] getCommands() {
        return this.commands;
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
        boolean result = false;

        for (Command command : this.commands) {
            result |= command.execute(sender, commandLabel, args);
        }

        return result;
    }
}

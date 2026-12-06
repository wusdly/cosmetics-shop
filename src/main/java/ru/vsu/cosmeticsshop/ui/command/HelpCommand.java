package ru.vsu.cosmeticsshop.ui.command;

import java.io.PrintWriter;
import java.util.List;

final class HelpCommand implements Command {
    private final List<Command> otherCommands;
    private final PrintWriter output;

    HelpCommand(List<Command> otherCommands, PrintWriter output) {
        this.otherCommands = List.copyOf(otherCommands);
        this.output = output;
    }

    @Override
    public String key() {
        return "help";
    }

    @Override
    public String usage() {
        return key();
    }

    @Override
    public int argumentCount() {
        return 0;
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        output.println("Доступные команды:");
        for (Command command : otherCommands) {
            output.println("  " + command.usage());
        }
        output.println("  " + usage());
        return CommandResult.CONTINUE;
    }
}

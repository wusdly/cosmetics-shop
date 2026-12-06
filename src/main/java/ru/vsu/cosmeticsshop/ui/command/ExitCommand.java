package ru.vsu.cosmeticsshop.ui.command;

import java.io.PrintWriter;
import java.util.List;

final class ExitCommand implements Command {
    private final PrintWriter output;

    ExitCommand(PrintWriter output) {
        this.output = output;
    }

    @Override
    public String key() {
        return "exit";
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
        output.println("До свидания!");
        return CommandResult.EXIT;
    }
}

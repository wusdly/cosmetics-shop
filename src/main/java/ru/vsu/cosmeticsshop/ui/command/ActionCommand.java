package ru.vsu.cosmeticsshop.ui.command;

import java.util.List;
import java.util.function.Consumer;

record ActionCommand(String key, List<String> parameters, Consumer<List<String>> action) implements Command {
    ActionCommand(String key, Runnable action) {
        this(key, List.of(), ignored -> action.run());
    }

    @Override
    public String usage() {
        return parameters.isEmpty() ? key : key + " " + String.join(" ", parameters);
    }

    @Override
    public int argumentCount() {
        return parameters.size();
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        action.accept(arguments);
        return CommandResult.CONTINUE;
    }
}

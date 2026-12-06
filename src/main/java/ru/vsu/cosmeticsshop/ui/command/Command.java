package ru.vsu.cosmeticsshop.ui.command;

import java.util.List;

public interface Command {
    String key();

    String usage();

    int argumentCount();

    CommandResult execute(List<String> arguments);
}

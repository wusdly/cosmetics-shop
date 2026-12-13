package ru.vsu.cosmeticsshop.ui;

import ru.vsu.cosmeticsshop.exception.AppException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.ui.command.Command;
import ru.vsu.cosmeticsshop.ui.command.CommandResult;

import java.io.PrintWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public final class ConsoleUI {
    private final Scanner input;
    private final PrintWriter output;
    private final CommandLineParser parser = new CommandLineParser();
    private final Map<String, Command> commands = new HashMap<>();

    public ConsoleUI(Scanner input, PrintWriter output, List<Command> commands) {
        this.input = input;
        this.output = output;
        for (Command command : commands) {
            if (this.commands.putIfAbsent(command.key(), command) != null) {
                throw new IllegalArgumentException("Повторяющийся ключ команды: " + command.key());
            }
        }
    }

    public void start() {
        output.println("Магазин косметики. Введите help для списка команд.");
        CommandResult result = CommandResult.CONTINUE;
        printPrompt();
        while (result == CommandResult.CONTINUE && input.hasNextLine()) {
            result = executeLine(input.nextLine());
            if (result == CommandResult.CONTINUE) {
                printPrompt();
            }
        }
    }

    private void printPrompt() {
        output.print("> ");
        output.flush();
    }

    private CommandResult executeLine(String line) {
        try {
            List<String> tokens = parser.parse(line);
            if (tokens.isEmpty()) {
                return CommandResult.CONTINUE;
            }
            return dispatch(tokens.getFirst(), tokens.subList(1, tokens.size()));
        } catch (AppException exception) {
            output.println("Ошибка: " + exception.getMessage());
            return CommandResult.CONTINUE;
        }
    }

    private CommandResult dispatch(String key, List<String> arguments) {
        Command command = commands.get(key);
        if (command == null) {
            throw new ValidationException("Неизвестная команда. Введите help.");
        }
        if (arguments.size() != command.argumentCount()) {
            throw new ValidationException("Формат команды: " + command.usage());
        }
        return command.execute(arguments);
    }
}

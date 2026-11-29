package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.io.Console;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** Reads from the system console, or from standard input when no interactive console exists. */
public class StdConsoleInput implements ConsoleInput {

    private final Scanner scanner = new Scanner(System.in);

    @Override
    public String readLine(String prompt) {
        Console console = interactiveConsole();
        if (console != null) {
            return requireInput(console.readLine("%s", prompt));
        }
        return readFromScanner(prompt);
    }

    @Override
    public char[] readSecret(String prompt) {
        Console console = interactiveConsole();
        if (console != null) {
            return requireInput(console.readPassword("%s", prompt));
        }
        return readFromScanner(prompt).toCharArray();
    }

    private String readFromScanner(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        try {
            return scanner.nextLine();
        } catch (NoSuchElementException e) {
            throw new BootstrapException("Console input was closed before a value was entered");
        }
    }

    private static Console interactiveConsole() {
        Console console = System.console();
        return console != null && console.isTerminal() ? console : null;
    }

    private static <T> T requireInput(T value) {
        if (value == null) {
            throw new BootstrapException("Console input was closed before a value was entered");
        }
        return value;
    }
}

package org.codekraken.doc4ai.bootstrap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Scripted console: answers prompts in order and records them. */
class ScriptedConsoleInput implements ConsoleInput {

    final List<String> linePrompts = new ArrayList<>();
    final List<String> secretPrompts = new ArrayList<>();
    private final Deque<String> lines = new ArrayDeque<>();
    private final Deque<String> secrets = new ArrayDeque<>();

    ScriptedConsoleInput withLines(String... values) {
        lines.addAll(List.of(values));
        return this;
    }

    ScriptedConsoleInput withSecrets(String... values) {
        secrets.addAll(List.of(values));
        return this;
    }

    @Override
    public String readLine(String prompt) {
        linePrompts.add(prompt);
        return lines.removeFirst();
    }

    @Override
    public char[] readSecret(String prompt) {
        secretPrompts.add(prompt);
        return secrets.removeFirst().toCharArray();
    }
}

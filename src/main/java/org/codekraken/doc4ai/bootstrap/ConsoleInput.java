package org.codekraken.doc4ai.bootstrap;

public interface ConsoleInput {

    /** Shows the prompt and returns the typed line; waits until input is available. */
    String readLine(String prompt);

    /** Shows the prompt and returns the typed secret without echoing it. */
    char[] readSecret(String prompt);
}

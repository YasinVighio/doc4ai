package org.codekraken.doc4ai.monitor.exception;

public class HeapDumpFailedException extends RuntimeException {

    public HeapDumpFailedException(Throwable cause) {
        super("The heap dump could not be created", cause);
    }
}

package org.codekraken.doc4ai.mcp.util;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.codekraken.doc4ai.mcp.exception.McpToolException;

/** Typed access to the arguments of a tool call; wrong or missing values become clear tool errors. */
public final class ToolArguments {

    private final Map<String, Object> values;

    public ToolArguments(Map<String, Object> values) {
        this.values = values == null ? Map.of() : values;
    }

    public boolean has(String name) {
        return values.get(name) != null;
    }

    public String string(String name) {
        Object value = values.get(name);
        if (!(value instanceof String text)) {
            throw new McpToolException("Argument '" + name + "' must be a string");
        }
        return text;
    }

    public String optionalString(String name) {
        return values.get(name) == null ? null : string(name);
    }

    public long number(String name) {
        if (values.get(name) instanceof Number number) {
            return number.longValue();
        }
        throw new McpToolException("Argument '" + name + "' must be a number");
    }

    public Long optionalNumber(String name) {
        return values.get(name) == null ? null : number(name);
    }

    public Set<String> strings(String name) {
        Object value = values.get(name);
        if (value == null) {
            return Set.of();
        }
        if (!(value instanceof Collection<?> items)) {
            throw new McpToolException("Argument '" + name + "' must be a list of strings");
        }
        Set<String> result = new LinkedHashSet<>();
        for (Object item : items) {
            if (!(item instanceof String text)) {
                throw new McpToolException("Argument '" + name + "' must be a list of strings");
            }
            result.add(text);
        }
        return result;
    }

    public <E extends Enum<E>> E enumValue(String name, Class<E> type) {
        String text = string(name);
        try {
            return Enum.valueOf(type, text.strip().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new McpToolException("Argument '" + name + "' has an unknown value");
        }
    }

    public <E extends Enum<E>> E optionalEnum(String name, Class<E> type) {
        return values.get(name) == null ? null : enumValue(name, type);
    }
}

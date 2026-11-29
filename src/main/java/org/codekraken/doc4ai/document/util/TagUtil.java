package org.codekraken.doc4ai.document.util;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class TagUtil {

    private static final String SEPARATOR = "\n";

    private TagUtil() {
    }

    /** Trims, lower-cases, de-duplicates and drops blank tags. */
    public static Set<String> normalise(Collection<String> tags) {
        if (tags == null) {
            return new LinkedHashSet<>();
        }
        return tags.stream()
                .filter(tag -> tag != null)
                .map(tag -> tag.strip().toLowerCase(Locale.ROOT).replace(SEPARATOR, " "))
                .filter(tag -> !tag.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public static String join(Collection<String> tags) {
        return String.join(SEPARATOR, tags);
    }

    public static Set<String> split(String joined) {
        if (joined == null || joined.isEmpty()) {
            return new LinkedHashSet<>();
        }
        return new LinkedHashSet<>(Arrays.asList(joined.split(SEPARATOR)));
    }
}

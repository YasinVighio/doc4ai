package org.codekraken.doc4ai.web.page;

import java.util.List;

public record GroupView(long id, String name, List<String> memberNames, List<String> permissions) {
}

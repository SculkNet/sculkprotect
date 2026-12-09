package net.sculknet.sculkprotect.api;

import java.util.List;

public record SearchResult(List<ActionRecord> actions, SearchParams params, int page, int totalPages) {
    public SearchResult {
        actions = List.copyOf(actions);
    }
}

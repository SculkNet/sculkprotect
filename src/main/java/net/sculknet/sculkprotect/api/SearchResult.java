package net.sculknet.sculkprotect.api;

import java.util.List;
import net.sculknet.sculkprotect.action.ActionRecord;

public record SearchResult(List<ActionRecord> actions, SearchParams params, int page, int totalPages) {
    public SearchResult {
        actions = List.copyOf(actions);
    }
}

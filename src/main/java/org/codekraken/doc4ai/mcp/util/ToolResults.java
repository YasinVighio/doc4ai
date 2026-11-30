package org.codekraken.doc4ai.mcp.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ReviewDto;
import org.codekraken.doc4ai.document.dto.SuggestionDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;

/** Turns service DTOs into plain maps for the tool results. */
public final class ToolResults {

    private ToolResults() {
    }

    public static Map<String, Object> items(List<Map<String, Object>> items) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        return result;
    }

    public static Map<String, Object> document(DocumentDto document) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", document.id());
        map.put("title", document.title());
        map.put("documentTypeId", document.documentTypeId());
        map.put("documentTypeName", document.documentTypeName());
        map.put("content", document.content());
        map.put("tags", new ArrayList<>(document.tags().stream().sorted().toList()));
        map.put("status", document.status().name());
        map.put("currentVersion", document.currentVersion());
        map.put("destinationType", document.destination().type().name());
        map.put("destinationId", document.destination().id());
        map.put("authorUsername", document.authorUsername());
        return map;
    }

    public static Map<String, Object> fullDocument(DocumentDto document, List<ReviewDto> reviews,
            List<SuggestionDto> suggestions, List<ChangeRequestDto> changeRequests) {
        Map<String, Object> map = document(document);
        map.put("reviews", reviews.stream().map(review -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("reviewer", review.reviewer());
            item.put("decision", review.decision().name());
            item.put("createdAt", review.createdAt().toString());
            return item;
        }).toList());
        map.put("suggestions", suggestions.stream().map(suggestion -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", suggestion.id());
            item.put("proposedContent", suggestion.proposedContent());
            item.put("comment", suggestion.comment());
            item.put("status", suggestion.status().name());
            item.put("author", suggestion.author());
            return item;
        }).toList());
        map.put("changeRequests", changeRequests.stream().map(request -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", request.id());
            item.put("message", request.message());
            item.put("status", request.status().name());
            item.put("recipientType", request.recipientType().name());
            item.put("assigneeUserId", request.assigneeUserId());
            return item;
        }).toList());
        return map;
    }

    public static Map<String, Object> workspace(WorkspaceDto workspace) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", workspace.id());
        map.put("name", workspace.name());
        map.put("description", workspace.description());
        map.put("publishingMode", workspace.publishingMode().name());
        return map;
    }

    public static Map<String, Object> documentType(DocumentTypeDto type) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", type.id());
        map.put("name", type.name());
        map.put("description", type.description());
        return map;
    }

    public static Map<String, Object> docGroup(DocGroupDto group) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", group.id());
        map.put("workspaceId", group.workspaceId());
        map.put("name", group.name());
        map.put("description", group.description());
        map.put("publishingMode", group.publishingMode() == null ? null : group.publishingMode().name());
        map.put("effectivePublishingMode", group.effectivePublishingMode().name());
        return map;
    }
}

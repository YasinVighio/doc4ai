package org.codekraken.doc4ai.mcp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.document.DocumentSearchService;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.SuggestionService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.mcp.exception.McpToolException;
import org.codekraken.doc4ai.mcp.util.ToolArguments;
import org.codekraken.doc4ai.mcp.util.ToolResults;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * The MCP tools. Each tool is a thin adapter over the same services the web layer uses, so permission and
 * workflow rules are identical. There is deliberately no tool that deletes a workspace or doc group.
 */
@Service
public class McpToolService {

    /** A tool: its description, argument names with JSON types, and its handler. */
    private record Tool(String description, Map<String, String> arguments, List<String> required,
            BiFunction<String, ToolArguments, Map<String, Object>> handler) {
    }

    private final Map<String, Tool> tools = new LinkedHashMap<>();
    private final DocumentService documents;
    private final DocumentSearchService search;
    private final SuggestionService suggestions;
    private final ChangeRequestService changeRequests;
    private final WorkspaceService workspaces;
    private final DocGroupService docGroups;

    public McpToolService(DocumentService documents, DocumentSearchService search, SuggestionService suggestions,
            ChangeRequestService changeRequests, WorkspaceService workspaces, DocGroupService docGroups) {
        this.documents = documents;
        this.search = search;
        this.suggestions = suggestions;
        this.changeRequests = changeRequests;
        this.workspaces = workspaces;
        this.docGroups = docGroups;
        registerDocumentTools();
        registerWorkspaceTools();
        registerDocGroupTools();
    }

    public Set<String> toolNames() {
        return Set.copyOf(tools.keySet());
    }

    /** Name, description and input schema of every tool, for {@code tools/list}. */
    public List<Map<String, Object>> describe() {
        return tools.entrySet().stream().map(entry -> {
            Map<String, Object> properties = new LinkedHashMap<>();
            entry.getValue().arguments().forEach((name, type) -> properties.put(name, Map.of("type", type)));
            Map<String, Object> schema = new LinkedHashMap<>();
            schema.put("type", "object");
            schema.put("properties", properties);
            schema.put("required", entry.getValue().required());
            Map<String, Object> description = new LinkedHashMap<>();
            description.put("name", entry.getKey());
            description.put("description", entry.getValue().description());
            description.put("inputSchema", schema);
            return description;
        }).toList();
    }

    /** Runs the tool as the given user; every failure surfaces as a {@link McpToolException}. */
    public Map<String, Object> call(String actor, String tool, Map<String, Object> arguments) {
        Tool found = tools.get(tool);
        if (found == null) {
            throw new McpToolException("Unknown tool");
        }
        try {
            return found.handler().apply(actor, new ToolArguments(arguments));
        } catch (McpToolException e) {
            throw e;
        } catch (AccessDeniedException e) {
            throw new McpToolException("Access denied");
        } catch (DocumentNotFoundException e) {
            throw new McpToolException("Document not found");
        } catch (IllegalArgumentException e) {
            throw new McpToolException(e.getMessage());
        } catch (RuntimeException e) {
            if (e.getClass().getSimpleName().endsWith("NotFoundException")) {
                throw new McpToolException("Resource not found");
            }
            throw new McpToolException("The tool call failed");
        }
    }

    private void registerDocumentTools() {
        Map<String, String> content = Map.of("title", "string", "documentTypeId", "number", "content", "string",
                "tags", "array");
        register("create_doc", "Creates a document in a workspace, doc group, private group or private root",
                merge(content, Map.of("destinationType", "string", "destinationId", "number")),
                List.of("title", "documentTypeId", "destinationType"), (actor, args) -> ToolResults.document(
                        documents.createDocument(actor, new CreateDocumentRequest(args.string("title"),
                                args.number("documentTypeId"), args.optionalString("content"), args.strings("tags"),
                                new DestinationRef(args.enumValue("destinationType", DestinationType.class),
                                        args.optionalNumber("destinationId"))))));
        register("fetch_doc", "Returns a document with its reviews, suggestions and change requests",
                Map.of("id", "number"), List.of("id"), (actor, args) -> fetchDocument(actor, args.number("id")));
        register("update_doc", "Updates a document through the normal update workflow",
                merge(content, Map.of("id", "number")), List.of("id", "title", "documentTypeId"),
                (actor, args) -> ToolResults.document(documents.updateDocument(actor, args.number("id"),
                        new UpdateDocumentRequest(args.string("title"), args.number("documentTypeId"),
                                args.optionalString("content"), args.strings("tags")))));
        register("list_doc", "Lists documents of a destination, or all documents the caller can access",
                Map.of("destinationType", "string", "destinationId", "number"), List.of(),
                (actor, args) -> ToolResults.items(listDocuments(actor, args)));
        register("search_doc", "Finds accessible documents that carry all the given tags",
                Map.of("tags", "array", "mode", "string"), List.of("tags"), this::searchDocuments);
    }

    private void registerWorkspaceTools() {
        Map<String, String> fields = Map.of("name", "string", "description", "string", "publishingMode", "string");
        register("create_workspace", "Creates a workspace", fields, List.of("name", "publishingMode"),
                (actor, args) -> ToolResults.workspace(workspaces.createWorkspace(actor, workspaceRequest(args))));
        register("fetch_workspace", "Returns a workspace", Map.of("id", "number"), List.of("id"),
                (actor, args) -> ToolResults.workspace(workspaces.getWorkspace(actor, args.number("id"))));
        register("update_workspace", "Updates a workspace", merge(fields, Map.of("id", "number")),
                List.of("id", "name", "publishingMode"), (actor, args) -> ToolResults.workspace(
                        workspaces.updateWorkspace(actor, args.number("id"), workspaceRequest(args))));
        register("list_workspace", "Lists the workspaces the caller can view", Map.of(), List.of(),
                (actor, args) -> ToolResults.items(workspaces.listWorkspaces(actor).stream()
                        .map(ToolResults::workspace).toList()));
    }

    private void registerDocGroupTools() {
        Map<String, String> fields = Map.of("name", "string", "description", "string", "publishingMode", "string");
        register("create_doc_group", "Creates a doc group in a workspace",
                merge(fields, Map.of("workspaceId", "number")), List.of("workspaceId", "name"),
                (actor, args) -> ToolResults.docGroup(docGroups.createDocGroup(actor, args.number("workspaceId"),
                        docGroupRequest(args))));
        register("fetch_doc_group", "Returns a doc group", Map.of("id", "number"), List.of("id"),
                (actor, args) -> ToolResults.docGroup(docGroups.getDocGroup(actor, args.number("id"))));
        register("update_doc_group", "Updates a doc group", merge(fields, Map.of("id", "number")),
                List.of("id", "name"), (actor, args) -> ToolResults.docGroup(
                        docGroups.updateDocGroup(actor, args.number("id"), docGroupRequest(args))));
        register("list_doc_group", "Lists the doc groups of a workspace that the caller can view",
                Map.of("workspaceId", "number"), List.of("workspaceId"),
                (actor, args) -> ToolResults.items(docGroups.listDocGroups(actor, args.number("workspaceId"))
                        .stream().map(ToolResults::docGroup).toList()));
    }

    private Map<String, Object> fetchDocument(String actor, long id) {
        DocumentDto document = documents.getDocument(actor, id);
        return ToolResults.fullDocument(document, documents.listReviews(actor, id),
                suggestions.listSuggestions(actor, id), changeRequests.list(actor, id));
    }

    private List<Map<String, Object>> listDocuments(String actor, ToolArguments args) {
        DestinationType type = args.optionalEnum("destinationType", DestinationType.class);
        List<DocumentDto> found = type == null ? documents.listAccessibleDocuments(actor)
                : documents.listDocuments(actor, new DestinationRef(type, args.optionalNumber("destinationId")));
        return found.stream().map(ToolResults::document).toList();
    }

    private Map<String, Object> searchDocuments(String actor, ToolArguments args) {
        String mode = args.optionalString("mode");
        if (mode != null && !"tags".equalsIgnoreCase(mode)) {
            throw new McpToolException("Search mode '" + mode + "' is not supported; semantic search is not "
                    + "supported, search by tags instead");
        }
        return ToolResults.items(search.searchByTags(actor, args.strings("tags")).stream()
                .map(ToolResults::document).toList());
    }

    private static WorkspaceRequest workspaceRequest(ToolArguments args) {
        return new WorkspaceRequest(args.string("name"), args.optionalString("description"),
                args.enumValue("publishingMode", PublishingMode.class));
    }

    private static DocGroupRequest docGroupRequest(ToolArguments args) {
        return new DocGroupRequest(args.string("name"), args.optionalString("description"),
                args.optionalEnum("publishingMode", PublishingMode.class));
    }

    private void register(String name, String description, Map<String, String> arguments, List<String> required,
            BiFunction<String, ToolArguments, Map<String, Object>> handler) {
        tools.put(name, new Tool(description, arguments, required, handler));
    }

    private static Map<String, String> merge(Map<String, String> first, Map<String, String> second) {
        Map<String, String> merged = new LinkedHashMap<>(first);
        merged.putAll(second);
        return merged;
    }
}

package org.codekraken.doc4ai.mcp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * The MCP tools. Each tool is a thin adapter over the same services the web layer uses, so permission and
 * workflow rules are identical. Workspaces and doc groups are read-only here, and nothing can be deleted.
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
    private final DocumentTypeService docTypes;

    public McpToolService(DocumentService documents, DocumentSearchService search, SuggestionService suggestions,
            ChangeRequestService changeRequests, WorkspaceService workspaces, DocGroupService docGroups,
            DocumentTypeService docTypes) {
        this.docTypes = docTypes;
        this.documents = documents;
        this.search = search;
        this.suggestions = suggestions;
        this.changeRequests = changeRequests;
        this.workspaces = workspaces;
        this.docGroups = docGroups;
        registerDocumentTools();
        registerWorkspaceTools();
        registerDocGroupTools();
        registerDocTypeTools();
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
        Map<String, String> destination = Map.of("destinationType", "string", "destinationId", "number");
        register("create_doc", "Creates a document in a workspace, doc group, private group or private root",
                merge(content, destination), List.of("title", "documentTypeId", "destinationType"),
                (actor, args) -> ToolResults.document(documents.createDocument(actor, new CreateDocumentRequest(
                        args.string("title"), args.number("documentTypeId"), args.optionalString("content"),
                        args.strings("tags"), destinationOf(args)))));
        register("fetch_doc", "Returns one document with its reviews, suggestions and change requests when "
                + "'id' is given; otherwise lists accessible documents whose title contains 'title', or all of them",
                Map.of("id", "number", "title", "string"), List.of(), this::fetchDocuments);
        register("update_doc", "Changes the given fields of a document (title, documentTypeId, content, tags) and "
                + "moves it when destinationType/destinationId are given, e.g. to share a private document",
                merge(merge(content, destination), Map.of("id", "number")), List.of("id"), this::updateDocument);
        register("search_doc", "Finds accessible documents whose title, content or tags contain the query text",
                Map.of("query", "string"), List.of("query"),
                (actor, args) -> ToolResults.items(search.search(actor, args.string("query")).stream()
                        .map(ToolResults::document).toList()));
    }

    private void registerWorkspaceTools() {
        register("fetch_workspace", "Lists the workspaces the caller can view whose name contains 'name', or all "
                + "of them when no name is given", Map.of("name", "string"), List.of(),
                (actor, args) -> ToolResults.items(workspaces.findWorkspaces(actor, args.optionalString("name"))
                        .stream().map(ToolResults::workspace).toList()));
    }

    private void registerDocGroupTools() {
        register("fetch_doc_group", "Lists the doc groups the caller can view whose name contains 'name', or all "
                + "of them when no name is given", Map.of("name", "string"), List.of(),
                (actor, args) -> ToolResults.items(docGroups.findDocGroups(actor, args.optionalString("name"))
                        .stream().map(ToolResults::docGroup).toList()));
    }

    private void registerDocTypeTools() {
        register("fetch_doc_type", "Lists the document types the caller can view whose name contains 'name', or "
                + "all of them when no name is given", Map.of("name", "string"), List.of(),
                (actor, args) -> ToolResults.items(docTypes.findDocumentTypes(actor, args.optionalString("name"))
                        .stream().map(ToolResults::documentType).toList()));
    }

    private Map<String, Object> fetchDocuments(String actor, ToolArguments args) {
        if (args.has("id")) {
            long id = args.number("id");
            DocumentDto document = documents.getDocument(actor, id);
            return ToolResults.fullDocument(document, documents.listReviews(actor, id),
                    suggestions.listSuggestions(actor, id), changeRequests.list(actor, id));
        }
        String title = args.optionalString("title");
        String wanted = title == null ? "" : title.strip().toLowerCase(Locale.ROOT);
        return ToolResults.items(documents.listAccessibleDocuments(actor).stream()
                .filter(document -> document.title().toLowerCase(Locale.ROOT).contains(wanted))
                .map(ToolResults::document)
                .toList());
    }

    private Map<String, Object> updateDocument(String actor, ToolArguments args) {
        long id = args.number("id");
        DocumentDto current = documents.getDocument(actor, id);
        boolean changesContent = args.has("title") || args.has("documentTypeId") || args.has("content")
                || args.has("tags");
        DocumentDto result = current;
        if (changesContent) {
            result = documents.updateDocument(actor, id, new UpdateDocumentRequest(
                    args.has("title") ? args.string("title") : current.title(),
                    args.has("documentTypeId") ? args.number("documentTypeId") : current.documentTypeId(),
                    args.has("content") ? args.string("content") : current.content(),
                    args.has("tags") ? args.strings("tags") : current.tags()));
        }
        if (args.has("destinationType")) {
            result = documents.moveDocument(actor, id, destinationOf(args));
        }
        return ToolResults.document(result);
    }

    private static DestinationRef destinationOf(ToolArguments args) {
        return new DestinationRef(args.enumValue("destinationType", DestinationType.class),
                args.optionalNumber("destinationId"));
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

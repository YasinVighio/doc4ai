package org.codekraken.doc4ai.db;

/** Tables the Liquibase changelogs must create on every supported vendor. */
final class ExpectedSchema {

    static final String[] TABLES = {
            "app_user", "user_group", "user_group_member", "group_permission", "audit_log",
            "workspace", "doc_group", "document_type", "private_group", "document", "document_tag",
            "document_version", "document_review", "suggestion", "change_request",
            "mcp_token", "app_setting", "notification", "workspace_member"};

    private ExpectedSchema() {
    }
}

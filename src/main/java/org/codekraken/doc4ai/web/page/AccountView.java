package org.codekraken.doc4ai.web.page;

/** The flags only hide links in the navigation bar; the services enforce access. */
public record AccountView(String username, boolean superUser, long unreadCount, boolean canCreateWorkspace,
        boolean canViewDocumentTypes) {
}

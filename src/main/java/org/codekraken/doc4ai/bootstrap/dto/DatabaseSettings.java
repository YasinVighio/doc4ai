package org.codekraken.doc4ai.bootstrap.dto;

public record DatabaseSettings(String url, String user, String password) {

    /** Never prints the password. */
    @Override
    public String toString() {
        return "DatabaseSettings[url=" + url + ", user=" + user + ", password=****]";
    }
}

package org.codekraken.doc4ai.document.dto;

public record ExportFile(String filename, String contentType, byte[] bytes) {
}

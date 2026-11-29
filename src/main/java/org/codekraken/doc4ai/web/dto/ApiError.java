package org.codekraken.doc4ai.web.dto;

public record ApiError(int status, String error, String message) {
}

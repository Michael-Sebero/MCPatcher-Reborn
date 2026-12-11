package com.michaelsebero.mcpatcher.cem.core.jem;

/** A resource-pack content error that makes the current file or entry unusable. */
public class ContentException extends Exception {

    private static final long serialVersionUID = 1L;

    public ContentException(String message) {
        super(message);
    }

    public ContentException(String message, Throwable cause) {
        super(message, cause);
    }
}

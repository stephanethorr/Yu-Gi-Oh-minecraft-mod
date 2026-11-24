package com.ygocraft.core.protocol;

/** Message réseau malformé ou hostile. */
public final class ProtocolException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ProtocolException(String message) { super(message); }
}

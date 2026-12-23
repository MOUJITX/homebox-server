package com.moujitx.homebox.server.mcp;

public interface McpDeleteHandler {

    String module();

    String requiredDeleteScope();

    McpDeletePreview preview(Long id);

    Object captureSnapshot(Long id);

    void executeDelete(Long id);
}

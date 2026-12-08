package com.campus.lostfound;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

/**
 * Entry point for the Campus Lost and Found Web Application.
 * Starts the built-in Java HTTP server and opens the browser locally.
 */
public class Main {
    public static void main(String[] args) {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                port = Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
                // Keep default port 8080
            }
        }

        try {
            WebServer server = new WebServer(port);
            server.start();

            // Automatically open browser on local desktop runs
            if (envPort == null && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().browse(URI.create("http://localhost:" + port));
                } catch (Exception ignored) {
                    // Ignore if running headless
                }
            }
        } catch (IOException e) {
            System.err.println("Could not start server on port " + port + ": " + e.getMessage());
        }
    }
}

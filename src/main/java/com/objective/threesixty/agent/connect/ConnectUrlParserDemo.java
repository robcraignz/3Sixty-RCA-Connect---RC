package com.objective.threesixty.agent.connect;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Simple test/demo class to show Connect URL parsing functionality
 */
public class ConnectUrlParserDemo {
    private static final Logger logger = LoggerFactory.getLogger(ConnectUrlParserDemo.class);
    public static void main(String[] args) {
        // Test the URL parsing functionality
        String exampleUrl = "https://secure.objectiveconnect.com/share/318d-97b1-2c87-4a32-9c45-6283-d874-67a9?workgroupUuid=64a5-18e2-5b4c-48a2-ab26-3cac-55ee-f7aa";
        
    logger.info("🔗 Connect URL Parser Demo");
    logger.info("========================");
    logger.info("");

    logger.info("Example URL:");
    logger.info(exampleUrl);
    logger.info("");
        
        Map<String, String> parsed = ConnectReader.parseConnectShareUrl(exampleUrl);
        
        logger.info("Extracted UUIDs:");
        logger.info("- Workspace UUID: {}", parsed.getOrDefault("workspaceUuid", "Not found"));
        logger.info("- Workgroup UUID: {}", parsed.getOrDefault("workgroupUuid", "Not found"));
        logger.info("");

        logger.info("✨ These UUIDs can now be used in the Connect form configuration!");
        logger.info("📝 Or you can just enter the workspace name and let the system resolve it automatically.");
    }
}
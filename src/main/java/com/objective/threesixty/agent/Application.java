package com.objective.threesixty.agent;

/*-
 * %%
 * 3Sixty Remote Agent Connect
 * -
 * Copyright (C) 2024 Objective Corporation Limited.
 * -
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 * %-
 */

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"com.objective.threesixty", "com.objective.threesixty.remoteagent.sdk"})
public class Application {
    private static final Logger logger = LoggerFactory.getLogger(Application.class);

    /**
     * Main Spring Boot application entry point for the 3Sixty Connect Remote Connector.
     * Responsible for bootstrapping the Spring context and starting the agent services.
     *
     * <p>This class intentionally contains minimal logic; all real work is performed
     * by Spring-managed components (ConnectReader, ConnectWriter, etc.).
     */

    public static void main(String[] args) {
        logger.info("🚀 Starting 3Sixty Connect Remote Connector...");
        logger.info("📋 Version: 1.0-SNAPSHOT");
        logger.info("🔧 Spring Boot Application starting...");

        try {
            SpringApplication.run(Application.class, args);
            logger.info("✅ 3Sixty Connect Remote Connector started successfully!");
            logger.info("🌐 Service is ready to accept connections");
            logger.info("📊 Monitor logs for detailed operation information");
        } catch (Exception e) {
            logger.error("❌ Failed to start 3Sixty Connect Remote Connector - {}", e.getMessage(), e);
            System.exit(1);
        }
    }
}
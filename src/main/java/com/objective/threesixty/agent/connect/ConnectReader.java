package com.objective.threesixty.agent.connect;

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

import com.objective.threesixty.Document;
import com.objective.threesixty.MetadataType;
import com.objective.threesixty.remoteagent.sdk.BinaryDetails;
import com.objective.threesixty.remoteagent.sdk.agent.RepositoryReader;
import com.objective.threesixty.remoteagent.sdk.utils.CustomParameters;
import com.objective.threesixty.remoteagent.sdk.utils.RepositoryUtils;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import kong.unirest.UnirestException;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

@Component
/**
 * ConnectReader - reads workspaces, assets and binary content from Objective Connect
 * and exposes them to the 3Sixty Remote Agent SDK via the {@link RepositoryReader}
 * interface.
 *
 * <p>Responsibilities:
 * - Authenticate with Connect (supports Basic Auth and session token extraction)
 * - Enumerate workspaces and assets
 * - Provide metadata and binary content for the SDK
 *
 * The implementation contains heuristics for different Connect API response
 * shapes and attempts multiple endpoints where API stability differs between
 * Connect installations.
 */
public class ConnectReader implements RepositoryReader {
    
    private static final Logger logger = LoggerFactory.getLogger(ConnectReader.class);
    private static final String DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern(DATE_FORMAT);
    
    private String sessionToken;
    private String email;
    private String password;
    
    // Cache to store document filenames for retrieval later
    private final Map<String, String> documentFilenameCache = new HashMap<>();
    
    // Cache to store full asset metadata for each document
    private Map<String, JSONObject> assetMetadataCache;
    
    @Override
    public void init(CustomParameters parameters) {
        logger.info("🔧 Initializing Connect Remote Connector...");
        logger.info("📋 Validating configuration parameters...");
        
        // Validate required parameters
        validateParameters(parameters);
        
    logger.info("✅ Configuration validation completed successfully");
    logger.info("🔐 Testing Connect authentication...");
        
        // Test authentication
        testAuthentication(parameters);
        
    logger.info("✅ Connect Remote Connector initialization completed successfully");
        logger.info("Initializing ConnectReader with parameters");
    }
    
    private void validateParameters(CustomParameters parameters) {
        if (parameters == null) {
            logger.error("❌ ERROR: Configuration parameters cannot be null");
            throw new IllegalArgumentException("Parameters cannot be null");
        }
        
        // Validate required fields
        String[] requiredFields = {"connectUrl", "connectEmail", "connectPassword"};
        for (String field : requiredFields) {
            if (!parameters.containsKey(field) || parameters.get(field).getString().trim().isEmpty()) {
                logger.error("❌ ERROR: Required parameter '{}' is missing or empty", field);
                throw new IllegalArgumentException("Required parameter '" + field + "' is missing or empty");
            }
        }
        
        String connectUrl = parameters.get("connectUrl").getString().trim();
        if (!connectUrl.startsWith("http://") && !connectUrl.startsWith("https://")) {
            logger.error("❌ ERROR: Connect URL must start with http:// or https://");
            throw new IllegalArgumentException("Connect URL must start with http:// or https://");
        }
        
        logger.info("✅ All required parameters are present and valid");
        logger.info("🌐 Connect URL validated: {}", connectUrl);
        logger.debug("Parameter validation completed successfully");
    }
    
    private void testAuthentication(CustomParameters parameters) {
        try {
            String connectUrl = parameters.get("connectUrl").getString();
            if (!connectUrl.endsWith("/")) {
                connectUrl += "/";
            }
            
            String email = parameters.get("connectEmail").getString();
            String password = parameters.get("connectPassword").getString();
            
            logger.info("🔗 Connecting to Connect server: {}", connectUrl);
            logger.info("👤 Authenticating as: {}", email);
            
            // The Connect API uses the publicapi/1/ endpoint with Basic Authentication
            String apiUrl = connectUrl + "publicapi/1/me";
            logger.info("🌐 Testing authentication with: {}", apiUrl);
            
            // Use Basic Authentication as per the API documentation
            HttpResponse<kong.unirest.JsonNode> response = Unirest.get(apiUrl)
                    .basicAuth(email, password)
                    .header("Accept", "application/json")
                    .asJson();
                    
            logger.debug("📡 Response Status: {}", response.getStatus());
            logger.debug("📋 Response Headers: {}", response.getHeaders());
            
            // Check if response body is null
            if (response.getBody() == null) {
                logger.error("❌ Authentication failed: Empty response body - status={} statusText={} headers={}", response.getStatus(), response.getStatusText(), response.getHeaders());
                throw new RuntimeException("Connect authentication failed: Empty response from server");
            }
                    
            if (response.getStatus() == 200) {
                // Extract session token from Authorization header for future requests
                if (response.getHeaders().containsKey("Authorization")) {
                    sessionToken = response.getHeaders().getFirst("Authorization");
                    logger.info("✅ Authentication successful! Session token obtained from Authorization header");
                } else {
                    logger.info("✅ Authentication successful! No Authorization header found, will use Basic Auth for all requests");
                    // Store credentials for basic auth if no session token
                    this.email = email;
                    this.password = password;
                }
                
                // Log user information from /me endpoint
                JSONObject userInfo = new JSONObject(response.getBody().toString());
                if (userInfo.has("firstName") && userInfo.has("lastName")) {
                    logger.info("👤 Authenticated user: {} {}", userInfo.getString("firstName"), userInfo.getString("lastName"));
                }
                
            } else if (response.getStatus() == 401) {
                logger.error("❌ Authentication failed: Invalid credentials. Please check your email and password");
                if (response.getBody() != null) {
                    logger.error("   Response: {}", response.getBody().toString());
                }
                throw new RuntimeException("Connect authentication failed: Invalid credentials");
            } else if (response.getStatus() == 403) {
                logger.error("❌ Authentication failed: Insufficient permissions. Please check your Connect account permissions");
                throw new RuntimeException("Connect authentication failed: Insufficient permissions");
            } else {
                logger.error("❌ Authentication failed: HTTP {}", response.getStatus());
                if (response.getBody() != null) {
                    logger.error("   Response: {}", response.getBody().toString());
                }
                throw new RuntimeException("Connect authentication failed: HTTP " + response.getStatus());
            }
        } catch (UnirestException e) {
            logger.error("❌ Authentication failed: Network error - {}", e.getMessage(), e);
            throw new RuntimeException("Connect authentication failed due to network error", e);
        } catch (Exception e) {
            logger.error("❌ Authentication failed: {}", e.getMessage(), e);
            throw new RuntimeException("Connect authentication failed", e);
        }
    }

    @Override
    public Stream<Document> getDocuments(CustomParameters parameters) throws Exception {
        logger.info("Getting documents from Connect - starting document retrieval");
        
        String connectUrl = parameters.get("connectUrl").getString();
        if (!connectUrl.endsWith("/")) {
            connectUrl += "/";
        }
        
        String workspaceUuid = parameters.containsKey("workspaceUuid") ? 
                parameters.get("workspaceUuid").getString().trim() : "";
        String workgroupUuid = parameters.containsKey("workgroupUuid") ? 
                parameters.get("workgroupUuid").getString().trim() : "";
        
        // Parameters with safe defaults
        boolean includeDocuments = parameters.containsKey("includeDocuments") ? 
                parameters.get("includeDocuments").getBoolean() : true;
        boolean includeLinks = parameters.containsKey("includeLinks") ? 
                parameters.get("includeLinks").getBoolean() : false;
        boolean includeComments = parameters.containsKey("includeComments") ? 
                parameters.get("includeComments").getBoolean() : false;
        int maxWorkspaces = parameters.containsKey("maxWorkspaces") ? 
                (int) parameters.get("maxWorkspaces").getLong() : 10;
        int maxDocumentsPerWorkspace = parameters.containsKey("maxDocumentsPerWorkspace") ? 
                (int) parameters.get("maxDocumentsPerWorkspace").getLong() : 1000;
        boolean recentContentOnly = parameters.containsKey("recentContentOnly") ? 
                parameters.get("recentContentOnly").getBoolean() : false;
        
        // Backward compatibility: Handle old includeFolders parameter if it exists
        if (parameters.containsKey("includeFolders")) {
            logger.info("Legacy 'includeFolders' parameter detected - ignoring as folders are now handled automatically through parent-child hierarchy");
        }
        
        logger.info("Document retrieval parameters - includeDocuments: {}, includeLinks: {}, includeComments: {}", 
                includeDocuments, includeLinks, includeComments);
        logger.info("Workspace limits - maxWorkspaces: {}, maxDocumentsPerWorkspace: {}, recentContentOnly: {}", 
                maxWorkspaces, maxDocumentsPerWorkspace, recentContentOnly);
        
    logger.info("🏢 Processing Connect workspaces");
    logger.info("📎 Include documents: {}", includeDocuments);
    logger.info("📁 Folder hierarchy: Preserved automatically (following 3Sixty SDK best practices)");
    logger.info("🔗 Include links: {}", includeLinks);
    logger.info("💬 Include comments: {}", includeComments);
    logger.info("📊 Max workspaces: {}", maxWorkspaces);
    logger.info("📊 Max documents per workspace: {}", maxDocumentsPerWorkspace);
    logger.info("🕒 Recent content only: {}", recentContentOnly);
        
        List<Document> documents = new ArrayList<>();
        
        try {
            // Get workspaces to process
            List<JSONObject> workspaces = getWorkspacesToProcess(connectUrl, workspaceUuid, workgroupUuid, maxWorkspaces);
            logger.info("📋 Found {} workspaces to process", workspaces.size());
            
            // Process each workspace
            for (int i = 0; i < workspaces.size(); i++) {
                JSONObject workspace = workspaces.get(i);
                String wsUuid = workspace.getString("uuid");
                String wsTitle = workspace.optString("name", "Untitled Workspace");
                logger.info("📄 Processing workspace {}/{}: {}", (i + 1), workspaces.size(), wsTitle);
                
                try {
                    // Determine requested page size (optional). Clamp to safe bounds.
                    // Default kept at 50 to avoid overly large server requests; admins typically do not need to change this.
                    int requestedPageSize = 50; // default
                    try {
                        if (parameters.containsKey("assetPageSize")) {
                            requestedPageSize = (int) parameters.get("assetPageSize").getLong();
                        }
                    } catch (Exception e) {
                        logger.warn("Could not read 'assetPageSize' parameter, using default {}: {}", requestedPageSize, e.getMessage());
                    }
                    logger.info("Using asset page size: {} (requested) maxDocumentsPerWorkspace={}", requestedPageSize, maxDocumentsPerWorkspace);

                    // Get assets from workspace (pass the requested page size)
                    List<JSONObject> assets = getWorkspaceAssets(connectUrl, wsUuid, maxDocumentsPerWorkspace, requestedPageSize);
                    logger.info("🗂️ Found {} assets in workspace {}", assets.size(), wsTitle);
                    
                    // Process each asset
                    for (JSONObject asset : assets) {
                        try {
                            if (shouldIncludeAsset(asset, includeDocuments, includeLinks, recentContentOnly)) {
                                Document doc = convertAssetToDocument(connectUrl, asset, workspace, includeComments);
                                if (doc != null) {
                                    documents.add(doc);
                                }
                            }
                        } catch (Exception e) {
                            logger.warn("⚠️ Failed to process asset: {}", e.getMessage(), e);
                        }
                    }
                    
                } catch (Exception e) {
                    logger.warn("⚠️ Failed to process workspace {}: {}", wsTitle, e.getMessage(), e);
                }
            }
            
        } catch (Exception e) {
            logger.error("❌ Error processing Connect workspaces: {}", e.getMessage(), e);
            throw new RuntimeException("Error processing Connect workspaces", e);
        }

        logger.info("✅ Total documents processed: {}", documents.size());
        logger.info("⏳ Documents returned to 3Sixty SDK - waiting for binary content requests...");
        logger.info("💡 Note: Binary downloads may occur later when the SDK indexes content");
        logger.info("Documents returned to SDK. Binary content requests will be logged when received.");
        return documents.stream();
    }
    
    private List<JSONObject> getWorkspacesToProcess(String connectUrl, String workspaceUuid, String workgroupUuid, int maxWorkspaces) throws Exception {
        List<JSONObject> workspaces = new ArrayList<>();
        
        if (!workspaceUuid.isEmpty()) {
            // Resolve workspace identifier (could be name or UUID)
            String resolvedUuid = resolveWorkspaceIdentifier(connectUrl, workspaceUuid);
            if (resolvedUuid != null) {
                JSONObject workspace = getWorkspace(connectUrl, resolvedUuid);
                if (workspace != null) {
                    workspaces.add(workspace);
                }
            } else {
                logger.error("❌ Could not resolve workspace: {}", workspaceUuid);
            }
        } else {
            // Get all accessible workspaces
            workspaces = getAllWorkspaces(connectUrl, maxWorkspaces);
        }
        
        // Filter by workgroup if specified
        if (!workgroupUuid.isEmpty()) {
            workspaces = workspaces.stream()
                    .filter(ws -> ws.has("workgroupUuid") && workgroupUuid.equals(ws.optString("workgroupUuid")))
                    .toList();
        }
        
        return workspaces;
    }
    
    private JSONObject getWorkspace(String connectUrl, String uuid) throws Exception {
        HttpResponse<kong.unirest.JsonNode> response = Unirest.get(connectUrl + "publicapi/1/workspaces/" + uuid)
                .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                .asJson();
                
        if (response.getStatus() == 200) {
            return new JSONObject(response.getBody().toString());
        } else {
            logger.warn("⚠️ Failed to get workspace {}: HTTP {}", uuid, response.getStatus());
            logger.debug("   URL: {}", connectUrl + "publicapi/1/workspaces/" + uuid);
            logger.debug("   Response body: {}", response.getBody());
            return null;
        }
    }
    
    private List<JSONObject> getAllWorkspaces(String connectUrl, int maxWorkspaces) throws Exception {
        List<JSONObject> allWorkspaces = new ArrayList<>();
    int page = 0; // API uses zero-based page index per OpenAPI docs
        int pageSize = 50;
        boolean hasMore = true;
        
        while (hasMore && allWorkspaces.size() < maxWorkspaces) {
            HttpResponse<kong.unirest.JsonNode> response = Unirest.get(connectUrl + "publicapi/1/myworkspaces")
                    .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                    .queryString("page", page)
                    .queryString("pageSize", pageSize)
                    .asJson();
                    
                if (response.getStatus() == 200) {
                logger.debug("✅ Successfully retrieved workspaces page {}", page);
                JSONObject responseObj = new JSONObject(response.getBody().toString());
                
                // Handle different possible response structures
                JSONArray workspaces = null;
                if (responseObj.has("content")) {
                    // Paginated response format
                    workspaces = responseObj.getJSONArray("content");
                } else if (responseObj.has("workspaces")) {
                    // Simple response format
                    workspaces = responseObj.getJSONArray("workspaces");
                } else {
                    logger.warn("⚠️ Unexpected response structure: {}", responseObj.toString());
                }
                
                    if (workspaces != null) {
                    for (int i = 0; i < workspaces.length(); i++) {
                        allWorkspaces.add(workspaces.getJSONObject(i));
                        if (allWorkspaces.size() >= maxWorkspaces) {
                            break;
                        }
                    }
                    
                    // Check if there are more pages. Prefer metadata.page/totalPages when available
                    if (responseObj.has("metadata")) {
                        JSONObject metadata = responseObj.getJSONObject("metadata");
                        if (metadata.has("page") && metadata.has("totalPages")) {
                            int currentPage = metadata.getInt("page");
                            int totalPages = metadata.getInt("totalPages");
                            hasMore = (currentPage + 1) < totalPages;
                        } else {
                            hasMore = !metadata.optBoolean("last", true);
                        }
                    } else {
                        hasMore = responseObj.optBoolean("hasMore", false);
                    }
                    page++;
                } else {
                    hasMore = false;
                }
            } else {
                logger.warn("⚠️ Failed to get workspaces: HTTP {}", response.getStatus());
                logger.debug("   URL: {}", connectUrl + "publicapi/1/myworkspaces");
                logger.debug("   Response body: {}", (response.getBody() != null ? response.getBody().toString() : "null"));
                hasMore = false;
            }
        }
        
        return allWorkspaces;
    }
    
    /**
     * Resolve workspace name to UUID
     * @param connectUrl The Connect server URL
     * @param workspaceName The workspace name to resolve
     * @return The workspace UUID, or null if not found
     */
    public String resolveWorkspaceNameToUuid(String connectUrl, String workspaceName) throws Exception {
    logger.info("🔍 Resolving workspace name '{}' to UUID...", workspaceName);
        
        List<JSONObject> allWorkspaces = getAllWorkspaces(connectUrl, Integer.MAX_VALUE);
        
        for (JSONObject workspace : allWorkspaces) {
            String name = workspace.optString("name", "");
            String uuid = workspace.optString("uuid", "");
            
            // Check for exact match (case-insensitive)
            if (name.equalsIgnoreCase(workspaceName)) {
                logger.info("✅ Found workspace: '{}' → {}", name, uuid);
                return uuid;
            }
        }
        
        // If no exact match, try partial match
        for (JSONObject workspace : allWorkspaces) {
            String name = workspace.optString("name", "");
            String uuid = workspace.optString("uuid", "");
            
            if (name.toLowerCase().contains(workspaceName.toLowerCase())) {
                logger.info("✅ Found partial match: '{}' → {}", name, uuid);
                return uuid;
            }
        }
        
        logger.error("❌ Workspace not found: {}", workspaceName);
        
        // List available workspaces for debugging
        logger.info("📋 Available workspaces:");
        for (JSONObject workspace : allWorkspaces) {
            String name = workspace.optString("name", "Unknown");
            String uuid = workspace.optString("uuid", "Unknown");
            logger.info("   • {} ({})", name, uuid);
        }
        
        return null;
    }
    
    /**
     * Enhanced workspace resolution that supports both names and UUIDs
     * @param connectUrl The Connect server URL
     * @param workspaceIdentifier Either a workspace name or UUID
     * @return The resolved workspace UUID
     */
    public String resolveWorkspaceIdentifier(String connectUrl, String workspaceIdentifier) throws Exception {
        if (workspaceIdentifier == null || workspaceIdentifier.trim().isEmpty()) {
            return null;
        }
        
        String identifier = workspaceIdentifier.trim();
        
        // Check if it's already a UUID (contains hyphens and is the right length)
        if (identifier.matches("^[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}$")) {
            logger.info("✅ Workspace identifier appears to be a UUID: {}", identifier);
            return identifier;
        }
        
        // Try to resolve as workspace name
        logger.info("🔍 Treating as workspace name and resolving...");
        return resolveWorkspaceNameToUuid(connectUrl, identifier);
    }
    
    /**
     * Extract workspace and workgroup UUIDs from Connect share URL
     * Example URL: https://secure.objectiveconnect.com/share/318d-97b1-2c87-4a32-9c45-6283-d874-67a9?workgroupUuid=64a5-18e2-5b4c-48a2-ab26-3cac-55ee-f7aa
     * @param shareUrl The Connect share URL
     * @return Map with "workspaceUuid" and "workgroupUuid" keys
     */
    public static Map<String, String> parseConnectShareUrl(String shareUrl) {
        Map<String, String> result = new HashMap<>();
        
        if (shareUrl == null || shareUrl.trim().isEmpty()) {
            return result;
        }
        
        try {
            logger.debug("🔗 Parsing Connect share URL: {}", shareUrl);
            
            // Extract workspace UUID from path
            // Format: /share/{workspace-uuid}
            String[] parts = shareUrl.split("/");
            for (int i = 0; i < parts.length; i++) {
                if ("share".equals(parts[i]) && i + 1 < parts.length) {
                    String workspaceUuid = parts[i + 1].split("\\?")[0]; // Remove query string
                    result.put("workspaceUuid", workspaceUuid);
                    logger.info("✅ Extracted workspace UUID: {}", workspaceUuid);
                    break;
                }
            }
            
            // Extract workgroup UUID from query parameters
            if (shareUrl.contains("workgroupUuid=")) {
                String[] queryParts = shareUrl.split("workgroupUuid=");
                if (queryParts.length > 1) {
                    String workgroupUuid = queryParts[1].split("&")[0]; // Get first parameter value
                    result.put("workgroupUuid", workgroupUuid);
                    logger.info("✅ Extracted workgroup UUID: {}", workgroupUuid);
                }
            }
            
            if (result.isEmpty()) {
                logger.warn("⚠️ No UUIDs found in URL");
            }
            
        } catch (Exception e) {
            logger.error("❌ Error parsing Connect share URL: {}", e.getMessage(), e);
        }
        
        return result;
    }
    
    private List<JSONObject> getWorkspaceAssets(String connectUrl, String workspaceUuid, int maxDocuments, int requestedPageSize) throws Exception {
        List<JSONObject> allAssets = new ArrayList<>();

        // Try different possible endpoints based on API documentation patterns
        String[] possibleEndpoints = {
            "publicapi/1/assets?workspaceUuid=" + workspaceUuid,  // Query parameter approach
            "publicapi/1/workspaces/" + workspaceUuid + "/assets", // Current approach
            "publicapi/1/assets/workspace/" + workspaceUuid        // Alternative path structure
        };

        for (String endpoint : possibleEndpoints) {
            logger.debug("🔄 Trying endpoint: {}", endpoint);

            int page = 0; // Use zero-based page numbering to match API docs
            // Determine effective page size: prefer requestedPageSize but don't exceed reasonable bounds
            int pageSize = requestedPageSize;
            if (pageSize < 1) pageSize = 1;
            if (pageSize > 100) pageSize = 100; // server-side may cap, keep a defensive limit
            // Also ensure we don't request more than the maxDocuments needed
            pageSize = Math.min(pageSize, Math.max(1, maxDocuments));
            boolean hasMore = true;

            // Page through results until we have enough documents or there are no more pages
            while (hasMore && allAssets.size() < maxDocuments) {
                logger.debug("📡 Requesting assets page={} size={} endpoint={}", page, pageSize, endpoint);
                HttpResponse<kong.unirest.JsonNode> response = Unirest.get(connectUrl + endpoint)
                        .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                        .queryString("page", page)
                        .queryString("size", pageSize) // prefer documented param name
                        .queryString("pageSize", pageSize) // keep legacy/fallback param for compatibility
                        .asJson();

                logger.debug("📡 Response status (page {}): {}", page, response.getStatus());
                if (response.getBody() != null) {
                    logger.debug("📄 Response body sample: {}", response.getBody().toString().substring(0, Math.min(200, response.getBody().toString().length())));
                }

                if (response.getStatus() == 200) {
                    JSONObject responseObj = new JSONObject(response.getBody().toString());

                    // Try different response structures
                    JSONArray assets = null;
                    if (responseObj.has("content")) {
                        // Paginated response structure
                        assets = responseObj.getJSONArray("content");
                    } else if (responseObj.has("assets")) {
                        // Direct assets array
                        assets = responseObj.getJSONArray("assets");
                    } else if (responseObj.has("data")) {
                        // Alternative data structure
                        assets = responseObj.getJSONArray("data");
                    }

                    if (assets != null && assets.length() > 0) {
                        logger.info("✅ Found {} assets on page {} using endpoint: {}", assets.length(), page, endpoint);
                        for (int i = 0; i < assets.length() && allAssets.size() < maxDocuments; i++) {
                            allAssets.add(assets.getJSONObject(i));
                        }

                        // Decide if there are more pages. Prefer metadata.page/totalPages when available
                        if (responseObj.has("metadata")) {
                            JSONObject metadata = responseObj.getJSONObject("metadata");
                            if (metadata.has("page") && metadata.has("totalPages")) {
                                int currentPage = metadata.getInt("page");
                                int totalPages = metadata.getInt("totalPages");
                                hasMore = (currentPage + 1) < totalPages;
                            } else {
                                hasMore = !metadata.optBoolean("last", true);
                            }
                        } else if (responseObj.has("hasMore")) {
                            hasMore = responseObj.optBoolean("hasMore", false);
                        } else {
                            // If fewer items returned than requested pageSize, assume last page
                            hasMore = assets.length() >= pageSize && allAssets.size() < maxDocuments;
                        }

                        page++;
                    } else {
                        logger.debug("⚠️ No assets found in response structure for endpoint: {} on page {}", endpoint, page);
                        hasMore = false;
                    }
                } else {
                    logger.warn("⚠️ Failed request for endpoint {} page {}: HTTP {}", endpoint, page, response.getStatus());
                    if (response.getBody() != null) {
                        logger.debug("Error details: {}", response.getBody().toString());
                    }
                    // stop paginating this endpoint on error
                    hasMore = false;
                }
            }

            if (!allAssets.isEmpty()) {
                // Return results from the first endpoint that yielded assets
                return allAssets;
            } else {
                logger.debug("No assets found for endpoint {} - trying next endpoint", endpoint);
            }
        }

        logger.error("❌ All endpoint attempts failed for workspace {}", workspaceUuid);
        return allAssets; // Return empty list if all attempts fail
    }
    
    private boolean shouldIncludeAsset(JSONObject asset, boolean includeDocuments, 
                                     boolean includeLinks, boolean recentContentOnly) {
        if (!asset.has("type")) {
            return false;
        }
        
        String assetType = asset.getString("type").toLowerCase();
        
        // Apply type filters - Skip folders as they will be created implicitly
        switch (assetType) {
            case "document":
                if (!includeDocuments) return false;
                break;
            case "folder":
                // Always skip folders - BFS creates directories automatically for child documents
                return false;
            case "link":
                if (!includeLinks) return false;
                break;
            default:
                return false; // Unknown type
        }
        
        // Apply recent content filter
        if (recentContentOnly && asset.has("lastModified")) {
            try {
                String lastModifiedStr = asset.getString("lastModified");
                LocalDateTime lastModified = LocalDateTime.parse(lastModifiedStr, DATE_FORMATTER);
                LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
                if (lastModified.isBefore(thirtyDaysAgo)) {
                    return false;
                }
            } catch (Exception e) {
                // If we can't parse the date, include the asset
                logger.warn("Failed to parse lastModified date", e);
            }
        }
        
        return true;
    }
    
    private Document convertAssetToDocument(String connectUrl, JSONObject asset, JSONObject workspace, boolean includeComments) throws Exception {
        String assetUuid = asset.getString("uuid");
        String assetType = asset.getString("type");
        String assetName = asset.optString("name", "Unknown Document");
        String extension = asset.optString("extension", "");
        String workspaceUuid = asset.optString("workspaceUuid", "");
        String workgroupUuid = workspace != null ? workspace.optString("workgroupUuid", "") : "";
        
        // Log asset information to help identify missing fileName issues
        logger.info("Converting asset to document: UUID={}, Name={}, Type={}, Extension={}", assetUuid, assetName, assetType, extension);
        
        // DEBUG: Log all available asset fields to understand the structure
        logger.info("Available asset fields for {}: {}", assetUuid, asset.keySet());
        if (asset.has("parent") && !asset.isNull("parent")) {
            logger.info("Asset {} has parent field: {}", assetUuid, asset.get("parent"));
        }
        if (asset.has("parentUuid") && !asset.isNull("parentUuid")) {
            logger.info("Asset {} has parentUuid field: {}", assetUuid, asset.getString("parentUuid"));
        }
        
        if (assetName == null || assetName.trim().isEmpty() || assetName.equals("Unknown Document")) {
            logger.warn("Missing or empty fileName for document: {} - using fallback name", assetUuid);
            assetName = assetType.equalsIgnoreCase("FOLDER") ? "Folder_" + assetUuid : "Document_" + assetUuid;
        }
        
        // Handle folders differently from documents
        if ("FOLDER".equalsIgnoreCase(assetType)) {
            // For folders, don't add file extensions - they should be directories
            logger.info("Processing folder: {} (UUID: {})", assetName, assetUuid);
        } else {
            // Ensure filename has proper extension for documents
            if (extension != null && !extension.trim().isEmpty() && !assetName.toLowerCase().endsWith("." + extension.toLowerCase())) {
                assetName = assetName + "." + extension;
                logger.info("Added extension to filename for document {}: {}", assetUuid, assetName);
            }
        }
        
        // Store filename and additional metadata in cache for later retrieval
        documentFilenameCache.put(assetUuid, assetName);
        logger.info("Cached fileName for document {}: {}", assetUuid, assetName);
        
        // Cache additional asset metadata for use in getDocumentMetadata
        if (assetMetadataCache == null) {
            assetMetadataCache = new HashMap<>();
        }
        // Add computed Connect URL to the cached metadata
        JSONObject enhancedAsset = new JSONObject(asset.toString()); // Clone the asset
        String connectShareUrl = fabricateConnectUrl(connectUrl, workspaceUuid, workgroupUuid, assetUuid, assetType);
        enhancedAsset.put("connectUrl", connectShareUrl);
        assetMetadataCache.put(assetUuid, enhancedAsset);
        logger.debug("Cached asset metadata for document {}: {} fields", assetUuid, enhancedAsset.keySet().size());
        
        // Create document with asset UUID as ID and set the name
        // For folders and child documents, set proper parent path for directory structure
        Document.Builder documentBuilder = Document.newBuilder()
                .setId(assetUuid)
                .setName(assetName);
        
        // Handle parent-child relationships for proper directory structure
        String parentPath = buildParentPath(asset);
        if (parentPath != null && !parentPath.trim().isEmpty()) {
            documentBuilder.setParentPath(parentPath);
            logger.info("Set parent path for document {}: {}", assetUuid, parentPath);
        }
        
        Document document = documentBuilder.build();
        return document;
    }
    
    /**
     * Build the parent path for a document based on its parent folder information
     * This ensures proper directory hierarchy in BFS output
     */
    private String buildParentPath(JSONObject asset) {
        try {
            // Check if asset has parent information
            if (asset.has("parentUuid") && !asset.isNull("parentUuid")) {
                String parentUuid = asset.getString("parentUuid");
                
                // Check if we have parent name information
                if (asset.has("parent") && !asset.isNull("parent")) {
                    // Parent field might be a string (folder name) or object
                    Object parentObj = asset.get("parent");
                    if (parentObj instanceof String) {
                        String parentName = (String) parentObj;
                        if (!parentName.trim().isEmpty()) {
                            logger.debug("Found parent folder name for asset: {}", parentName);
                            return parentName;
                        }
                    } else if (parentObj instanceof JSONObject) {
                        JSONObject parentFolder = (JSONObject) parentObj;
                        if (parentFolder.has("name")) {
                            String parentName = parentFolder.getString("name");
                            if (!parentName.trim().isEmpty()) {
                                logger.debug("Found parent folder name from object: {}", parentName);
                                return parentName;
                            }
                        }
                    }
                }
                
                // If we have parentUuid but no name, try to find it in our cache
                if (assetMetadataCache != null && assetMetadataCache.containsKey(parentUuid)) {
                    JSONObject parentAsset = assetMetadataCache.get(parentUuid);
                    if (parentAsset.has("name")) {
                        String parentName = parentAsset.getString("name");
                        logger.debug("Found parent folder name from cache: {}", parentName);
                        return parentName;
                    }
                }
                
                logger.debug("Parent UUID found but no parent name available: {}", parentUuid);
            }
            
            // No parent relationship found
            return null;
        } catch (Exception e) {
            logger.warn("Error building parent path for asset: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * Fabricate a Connect share URL for the given asset
     */
    private String fabricateConnectUrl(String baseConnectUrl, String workspaceUuid, String workgroupUuid, String assetUuid, String assetType) {
        try {
            String cleanBaseUrl = baseConnectUrl.endsWith("/") ? baseConnectUrl.substring(0, baseConnectUrl.length() - 1) : baseConnectUrl;
            
            String assetTypeForUrl = "FOLDER".equalsIgnoreCase(assetType) ? "folder" : "document";
            
            StringBuilder urlBuilder = new StringBuilder();
            urlBuilder.append(cleanBaseUrl)
                     .append("/share/")
                     .append(workspaceUuid)
                     .append("/")
                     .append(assetTypeForUrl)
                     .append("/")
                     .append(assetUuid);
            
            if (workgroupUuid != null && !workgroupUuid.trim().isEmpty()) {
                urlBuilder.append("?workgroupUuid=").append(workgroupUuid);
            }
            
            String fabricatedUrl = urlBuilder.toString();
            logger.debug("Fabricated Connect URL for {} {}: {}", assetType, assetUuid, fabricatedUrl);
            return fabricatedUrl;
            
        } catch (Exception e) {
            logger.warn("Failed to fabricate Connect URL for asset {}: {}", assetUuid, e.getMessage());
            return baseConnectUrl + "/asset/" + assetUuid; // Fallback URL
        }
    }
    
    private String guessContentType(String filename) {
        if (filename == null) return null;
        
        String extension = getFileExtension(filename).toLowerCase();
        return switch (extension) {
            case "pdf" -> "application/pdf";
            case "doc" -> "application/msword";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls" -> "application/vnd.ms-excel";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt" -> "application/vnd.ms-powerpoint";
            case "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "txt" -> "text/plain";
            case "html", "htm" -> "text/html";
            case "xml" -> "text/xml";
            case "json" -> "application/json";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "mp4" -> "video/mp4";
            case "mp3" -> "audio/mpeg";
            default -> "application/octet-stream";
        };
    }
    
    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex > 0 && lastDotIndex < filename.length() - 1) {
            return filename.substring(lastDotIndex + 1);
        }
        return "";
    }
    
    /**
     * Helper method to safely add optional metadata fields from JSON response
     */
    private void addOptionalMetadata(Map<String, MetadataType> metadata, JSONObject asset, String jsonField, String metadataKey) {
        try {
            if (asset.has(jsonField) && !asset.isNull(jsonField)) {
                Object value = asset.get(jsonField);
                if (value != null) {
                    String stringValue = value.toString();
                    if (!stringValue.trim().isEmpty()) {
                        metadata.put(metadataKey, MetadataType.newBuilder().setString(stringValue).build());
                        logger.debug("Added metadata field {} for document with value: {}", metadataKey, stringValue);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to extract metadata field {} from asset: {}", metadataKey, e.getMessage());
        }
    }

    @Override
    public Document getDocument(String docId, CustomParameters parameters) throws Exception {
        // Not implemented for Connect reader
        throw new UnsupportedOperationException("getDocument not implemented for Connect reader");
    }

    @Override
    public Map<String, MetadataType> getDocumentMetadata(String docId, CustomParameters parameters) {
        logger.info("Getting metadata for document: {}", docId);
        
        Map<String, MetadataType> metadata = new HashMap<>();
        
        // Check if we have a cached filename first
        String cachedFilename = documentFilenameCache.get(docId);
        if (cachedFilename != null) {
            logger.info("Found cached filename for document {}: {}", docId, cachedFilename);
        } else {
            logger.warn("No cached filename found for document: {}", docId);
        }
        
        try {
            // Use the session token for API calls
            String connectUrl = parameters.get("connectUrl").getString();
            if (!connectUrl.endsWith("/")) {
                connectUrl += "/";
            }
            
            // Get document details using the assets endpoint
            String apiUrl = connectUrl + "publicapi/1/assets/" + docId;
            logger.info("Fetching metadata from API: {}", apiUrl);
            HttpResponse<kong.unirest.JsonNode> response = Unirest.get(apiUrl)
                    .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                    .asJson();
                    
            if (response.getStatus() == 200 && response.getBody() != null) {
                JSONObject asset = new JSONObject(response.getBody().toString());
                
                // Extract filename and extension - this is critical for resolving "Missing fileName" errors
                String fileName = asset.optString("name", "");
                String extension = asset.optString("extension", "");
                
                if (fileName != null && !fileName.trim().isEmpty()) {
                    // Ensure filename has proper extension
                    if (extension != null && !extension.trim().isEmpty() && !fileName.toLowerCase().endsWith("." + extension.toLowerCase())) {
                        fileName = fileName + "." + extension;
                    }
                    logger.info("✅ Extracted fileName from API for document {}: {}", docId, fileName);
                    
                // Add fileName as MetadataType - this is what the 3Sixty SDK expects!
                metadata.put("fileName", MetadataType.newBuilder().setString(fileName).build());
                logger.info("✅ Added fileName MetadataType for document {}: {}", docId, fileName);
            } else {
                logger.warn("❌ Missing fileName in API response for document: {} - using fallback", docId);
                fileName = cachedFilename != null ? cachedFilename : "Document_" + docId;
                if (extension != null && !extension.trim().isEmpty()) {
                    fileName = fileName + "." + extension;
                }
                metadata.put("fileName", MetadataType.newBuilder().setString(fileName).build());
                logger.info("✅ Added fallback fileName MetadataType for document {}: {}", docId, fileName);
            }
            
                // Add additional metadata fields from the asset response
                addOptionalMetadata(metadata, asset, "fileSize", "File Size");
                addOptionalMetadata(metadata, asset, "extension", "File Extension");
                addOptionalMetadata(metadata, asset, "type", "Document Type");
                addOptionalMetadata(metadata, asset, "createdTime", "Created Time");
                addOptionalMetadata(metadata, asset, "modifiedTime", "Modified Time");
                addOptionalMetadata(metadata, asset, "modifiedBy", "Modified By");
                addOptionalMetadata(metadata, asset, "modifiedByUuid", "Modified By UUID");
                addOptionalMetadata(metadata, asset, "contentVersion", "Content Version");
                addOptionalMetadata(metadata, asset, "workspaceUuid", "Workspace UUID");
                addOptionalMetadata(metadata, asset, "workspace", "Workspace");
                addOptionalMetadata(metadata, asset, "status", "Status");
                addOptionalMetadata(metadata, asset, "previewStatus", "Preview Status");
                addOptionalMetadata(metadata, asset, "isLocked", "Is Locked");
                addOptionalMetadata(metadata, asset, "isLockedInOffice", "Is Locked In Office");
                addOptionalMetadata(metadata, asset, "annotationCount", "Annotation Count");
                addOptionalMetadata(metadata, asset, "commentCount", "Comment Count");
                addOptionalMetadata(metadata, asset, "mandatoryTagsPresent", "Mandatory Tags Present");
                addOptionalMetadata(metadata, asset, "latestDocumentVersion", "Latest Document Version");
                
                // NOTE: Removed complex CMIS metadata logic - BFS determines folder vs file from binary content, not metadata
                // This follows the same pattern as FileSystemReader sample which doesn't set special folder metadata
                
                // Add the fabricated Connect URL - this is what the user specifically requested
                addOptionalMetadata(metadata, asset, "connectUrl", "Connect URL");
                
                // Log all available fields in the asset response
                logger.info("Available asset fields for document {}: {}", docId, asset.keySet());
                logger.info("Added {} metadata fields for document {}", metadata.size(), docId);
                
            } else {
                logger.warn("❌ Failed to get metadata for document {}: HTTP {}", docId, response.getStatus());
                String fallbackName = cachedFilename != null ? cachedFilename : "Document_" + docId;
                logger.info("Using fallback filename for document {}: {}", docId, fallbackName);
            }
            
        } catch (Exception e) {
            logger.error("❌ Error getting metadata for document " + docId, e);
            String fallbackName = cachedFilename != null ? cachedFilename : "Document_" + docId;
            logger.info("Exception occurred, using fallback filename for document {}: {}", docId, fallbackName);
        }
        
        return metadata;
    }

    @Override
    public BinaryDetails getDocumentBinary(String docId, CustomParameters parameters) throws Exception {
    logger.info("*** BINARY CONTENT REQUEST *** getDocumentBinary called for document: {}", docId);
        
        // Check if this is a folder - folders shouldn't have binary content
        if (assetMetadataCache != null && assetMetadataCache.containsKey(docId)) {
            JSONObject asset = assetMetadataCache.get(docId);
            String assetType = asset.optString("type", "").toUpperCase();
            logger.info("Asset type for {}: {}", docId, assetType);
            
            if ("FOLDER".equals(assetType)) {
                logger.info("Asset {} is a folder - returning null InputStream for BFS directory creation", docId);
                
                // Use same MIME type determination as FileSystemReader
                String fileName = documentFilenameCache.get(docId);
                String mimeType = RepositoryUtils.getMimeTypeForFileName(fileName != null ? fileName : "folder");
                logger.debug("Folder MIME type for {}: {}", docId, mimeType);
                
                // For folders, return BinaryDetails with nullInputStream - this tells the BFS to create a directory
                BinaryDetails folderBinary = new BinaryDetails(docId, InputStream.nullInputStream(), mimeType);
                folderBinary.setSuccess(true); // CRITICAL: Set success to true for directory creation
                return folderBinary;
            }
        } else {
            logger.warn("No cached metadata found for document: {}", docId);
        }
        
        try {
            String connectUrl = parameters.get("connectUrl").getString();
            if (!connectUrl.endsWith("/")) {
                connectUrl += "/";
            }
            
            // Get filename from cache first, then try API if not found
            String fileName = documentFilenameCache.get(docId);
            String mimeType = "application/octet-stream"; // Default mime type
            
            if (fileName != null) {
                logger.info("Using cached fileName for document {}: {}", docId, fileName);
            } else {
                logger.warn("No cached filename found for document: {} - fetching from API", docId);
                
                try {
                    HttpResponse<kong.unirest.JsonNode> metadataResponse = Unirest.get(connectUrl + "publicapi/1/assets/" + docId)
                            .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                            .asJson();
                            
                    if (metadataResponse.getStatus() == 200 && metadataResponse.getBody() != null) {
                        JSONObject asset = new JSONObject(metadataResponse.getBody().toString());
                        fileName = asset.optString("name", "");
                        if (fileName != null && !fileName.trim().isEmpty()) {
                            logger.info("Fetched fileName from API for document {}: {}", docId, fileName);
                        } else {
                            logger.warn("Missing fileName in API response for document: {} - using fallback", docId);
                            fileName = "Document_" + docId + ".dat";
                        }
                    } else {
                        logger.warn("Failed to get metadata for document: {} - HTTP {} - using fallback filename", docId, metadataResponse.getStatus());
                        fileName = "Document_" + docId + ".dat";
                    }
                } catch (Exception e) {
                    logger.warn("Error getting metadata for document {} - using fallback filename: {}", docId, e.getMessage());
                    fileName = "Document_" + docId + ".dat";
                }
            }
            
            // Ensure we have a filename
            if (fileName == null || fileName.trim().isEmpty()) {
                fileName = "Document_" + docId + ".dat";
            }
            
            // Guess mime type from filename
            String guessedMimeType = guessContentType(fileName);
            if (guessedMimeType != null) {
                mimeType = guessedMimeType;
            }
            
            // Try multiple potential endpoints for binary content download
            String[] endpoints = {
                "publicapi/1/assets/" + docId + "/download",
                "publicapi/1/assets/" + docId + "/file",
                "publicapi/1/documents/" + docId + "/content", 
                "publicapi/1/documents/" + docId + "/download",
                "api/assets/" + docId + "/content",
                "download/asset/" + docId
            };
            
            HttpResponse<byte[]> response = null;
            
            for (String endpoint : endpoints) {
                try {
            logger.debug("🌐 Trying endpoint: {}{}", connectUrl, endpoint);
            HttpResponse<byte[]> testResponse = Unirest.get(connectUrl + endpoint)
                            .header("Authorization", sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken)
                            .asBytes();
            logger.debug("📊 Response status: {}", testResponse.getStatus());
                    
                        if (testResponse.getStatus() == 200) {
                            response = testResponse;
                            logger.info("✅ Found working endpoint: {}", endpoint);
                            break;
                        } else if (testResponse.getStatus() != 404) {
                            // If we get something other than 404, log it for debugging
                            logger.debug("⚠️ Endpoint {} returned HTTP {}", endpoint, testResponse.getStatus());
                            if (testResponse.getBody() != null && testResponse.getBody().length > 0) {
                                String sample = new String(testResponse.getBody(), 0, Math.min(100, testResponse.getBody().length), "UTF-8");
                                logger.debug("   Sample response: {}", sample);
                            }
                    }
                } catch (Exception e) {
                    logger.debug("❌ Error testing endpoint {}: {}", endpoint, e.getMessage());
                }
            }
            
            if (response == null || response.getStatus() != 200) {
                logger.error("❌ All binary content endpoints failed for document: {}", docId);
                throw new RuntimeException("No working binary content endpoint found for docId: " + docId);
            }
            
            logger.debug("🔑 Using session token: {}", (sessionToken.startsWith("session ") ? sessionToken : "session " + sessionToken));
                    
            if (response.getStatus() == 200) {
                byte[] content = response.getBody();
                
                if (content != null && content.length > 0) {
                    // Log binary response for debugging
                    logger.info("Raw binary response length for document {}: {}", docId, content.length);
                    
                    // Show a safe sample of the binary data (first few bytes as hex)
                    StringBuilder hexSample = new StringBuilder();
                    int sampleLength = Math.min(20, content.length);
                    for (int i = 0; i < sampleLength; i++) {
                        hexSample.append(String.format("%02X ", content[i]));
                    }
                    logger.info("Raw binary sample for document {} (first {} bytes as hex): {}", docId, sampleLength, hexSample.toString());
                    
                    // The content is already binary, no need to decode
                    InputStream contentStream = new ByteArrayInputStream(content);
                    logger.info("Binary content downloaded for document {}: filename={}, size={}, mimeType={}", docId, fileName, content.length, mimeType);
                    
                    // Use the correct BinaryDetails constructor pattern from FileSystemReader
                    // The first parameter should be the docId, not the filename
                    BinaryDetails binaryDetails = new BinaryDetails(docId, contentStream, mimeType);
                    return binaryDetails;
                } else {
                    logger.error("⚠️ No content found for document: {}", docId);
                    throw new RuntimeException("No content found for document: " + docId);
                }
            } else {
                logger.error("❌ Failed to get document content for {}: HTTP {}", docId, response.getStatus());
                throw new RuntimeException("Failed to retrieve document from Connect for docId: " + docId +
                        ". Status: " + response.getStatus());
            }
        } catch (Exception e) {
            logger.error("❌ Error retrieving document from Connect for docId: {} - {}", docId, e.getMessage(), e);
            throw new RuntimeException("Error retrieving document from Connect for docId: " + docId, e);
        }
    }

    @Override
    public void deleteDocument(String docId, CustomParameters parameters) throws Exception {
        // Not implemented for Connect reader
        throw new UnsupportedOperationException("deleteDocument not implemented for Connect reader");
    }
}
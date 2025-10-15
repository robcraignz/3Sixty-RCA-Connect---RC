package com.objective.threesixty.agent.connect;

import com.objective.threesixty.Document;
import com.objective.threesixty.MetadataType;
import com.objective.threesixty.remoteagent.sdk.agent.RepositoryWriter;
import com.objective.threesixty.remoteagent.sdk.utils.CustomParameters;
import kong.unirest.HttpResponse;
import kong.unirest.Unirest;
import kong.unirest.UnirestException;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.net.URL;
import java.util.Map;

/**
 * ConnectWriter - implements document and folder creation against Objective Connect
 * using the publicapi/1/ endpoints. This implementation borrows the authentication
 * and workspace-resolution patterns used by {@link ConnectReader}.
 *
 * <p>Design notes:
 * - Performs blocking HTTP and DataBuffer operations on a {@code boundedElastic}
 *   scheduler to remain compatible with the reactive {@code RepositoryWriter}
 *   contract while avoiding reactor thread blocking.
 * - Uploads are sent as multipart/form-data. A temporary file is created so the
 *   multipart file part can have an explicit Content-Type (workaround for some
 *   Connect server configurations that reject file parts with null Content-Type).
 *
 * This class is intentionally non-static and keeps simple authentication state
 * (session token / basic auth credentials) similar to {@link ConnectReader}.
 */
@Component
public class ConnectWriter implements RepositoryWriter {
    private static final Logger logger = LoggerFactory.getLogger(ConnectWriter.class);

    // Authentication state for this writer instance
    private String sessionToken;
    private String email;
    private String password;

    @Override
    public Mono<Document> writeDocument(Document doc, Map<String, MetadataType> metadata, Flux<DataBuffer> binaries, CustomParameters params) {
        return Mono.fromCallable(() -> {
            // Validate core parameters
            if (params == null) {
                throw new IllegalArgumentException("CustomParameters cannot be null");
            }

            String connectUrl = params.get("connectUrl").getString();
            if (!connectUrl.endsWith("/")) connectUrl = connectUrl + "/";

            String connectEmail = params.get("connectEmail").getString();
            String connectPassword = params.get("connectPassword").getString();

            // Authenticate (sets sessionToken or stores credentials for Basic Auth)
            testAuthentication(connectUrl, connectEmail, connectPassword);

            // Resolve workspace UUID (accept name or uuid)
            String workspaceIdentifier = params.containsKey("workspaceUuid") ? params.get("workspaceUuid").getString().trim() : "";
            String workspaceUuid = "";
            if (!workspaceIdentifier.isEmpty()) {
                workspaceUuid = resolveWorkspaceIdentifier(connectUrl, workspaceIdentifier);
                if (workspaceUuid == null || workspaceUuid.isEmpty()) {
                    throw new RuntimeException("Unable to resolve workspace identifier: " + workspaceIdentifier);
                }
            } else {
                throw new IllegalArgumentException("workspaceUuid parameter (name or uuid) is required for write operations");
            }

            // Collect binary content (if any) into a byte[]
            byte[] contentBytes = null;
            DataBuffer joined = DataBufferUtils.join(binaries).block();
            if (joined != null) {
                try (InputStream is = joined.asInputStream(true)) {
                    contentBytes = is.readAllBytes();
                } finally {
                    DataBufferUtils.release(joined);
                }
            }

            // Decide whether to create a folder or a document.
            // Heuristic: if metadata contains a boolean 'isFolder' true, create a folder.
            boolean isFolder = false;
            if (metadata != null && metadata.containsKey("isFolder")) {
                try {
                    MetadataType mt = metadata.get("isFolder");
                    if (mt != null && mt.hasBoolean()) {
                        isFolder = mt.getBoolean();
                    }
                } catch (Exception ignore) {
                }
            }

            if (isFolder) {
                // Create folder via POST publicapi/1/folders
                JSONObject body = new JSONObject();
                body.put("workspaceUuid", workspaceUuid);
                body.put("name", doc.getName());
                // Optionally parentUuid if provided in metadata
                if (metadata != null && metadata.containsKey("parentUuid")) {
                    try { body.put("parentUuid", metadata.get("parentUuid").getString()); } catch (Exception ignored) {}
                }

                HttpResponse<kong.unirest.JsonNode> resp = Unirest.post(connectUrl + "publicapi/1/folders")
                        .header("Accept", "application/json")
                        .header("Content-Type", "application/json")
                        .body(body.toString())
                        .asJson();

                if (resp.getStatus() == 200 || resp.getStatus() == 201) {
                    JSONObject respObj = new JSONObject(resp.getBody().toString());
                    String createdUuid = respObj.optString("uuid", respObj.optString("id", null));
                    if (createdUuid != null) {
                        return doc.toBuilder().setId(createdUuid).build();
                    } else {
                        return doc; // return original if no uuid in response
                    }
                } else {
                    throw new RuntimeException("Failed to create folder: HTTP " + resp.getStatus() + " - " + resp.getBody());
                }
            } else {
                // Create document via multipart POST publicapi/1/documents
                Unirest.config().reset(); // ensure default config
                kong.unirest.HttpRequestWithBody req = Unirest.post(connectUrl + "publicapi/1/documents")
                        .header("Accept", "application/json");

                // Apply authentication: prefer session token, otherwise Basic Auth
                if (this.sessionToken != null && !this.sessionToken.isEmpty()) {
                    String headerValue = this.sessionToken.startsWith("session ") ? this.sessionToken : "session " + this.sessionToken;
                    req.header("Authorization", headerValue);
                } else {
                    req.basicAuth(this.email, this.password);
                }

                // Add workspace and optional parentUuid/name fields
                req.field("workspaceUuid", workspaceUuid);
                if (doc.getName() != null) req.field("name", doc.getName());
                if (metadata != null && metadata.containsKey("parentUuid")) {
                    try { req.field("parentUuid", metadata.get("parentUuid").getString()); } catch (Exception ignored) {}
                }

                if (contentBytes == null || contentBytes.length == 0) {
                    // The Connect documents API expects binary content for document creation.
                    throw new RuntimeException("No binary content supplied for document creation. Provide a file in the binaries Flux.");
                }

                // Write bytes to a temporary file so Unirest will create a proper multipart/form-data
                // request with a valid Content-Type for the file part. This avoids situations where
                // the server sees Content-Type 'null' for the file field.
                File tmp = null;
                try {
                    // Preserve extension from original filename to help the server detect content-type
                    String origName = doc.getName() != null ? doc.getName() : "upload.bin";
                    String ext = "";
                    int dot = origName.lastIndexOf('.');
                    if (dot >= 0 && dot < origName.length() - 1) {
                        ext = origName.substring(dot);
                    }
                    tmp = Files.createTempFile("connect-upload-", ext.isEmpty() ? "-payload" : ("-payload" + ext)).toFile();
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(contentBytes);
                        fos.flush();
                    }
                    logger.info("Preparing to upload file to Connect: tmpPath='{}' size={} bytes originalName='{}'", tmp.getAbsolutePath(), tmp.length(), origName);
                    String partContentType = null;
                    try { partContentType = Files.probeContentType(tmp.toPath()); } catch (Exception ignored) {}
                    if (partContentType == null) {
                        if (ext.equalsIgnoreCase(".pdf")) partContentType = "application/pdf";
                        else if (ext.equalsIgnoreCase(".docx") || ext.equalsIgnoreCase(".doc")) partContentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
                        else if (ext.equalsIgnoreCase(".xlsx") || ext.equalsIgnoreCase(".xls")) partContentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
                        else if (ext.equalsIgnoreCase(".jpg") || ext.equalsIgnoreCase(".jpeg")) partContentType = "image/jpeg";
                        else if (ext.equalsIgnoreCase(".png")) partContentType = "image/png";
                        else partContentType = "application/octet-stream";
                    }
                    logger.info("Using part content-type='{}' for file part", partContentType);

                    // Build a multipart/form-data request manually using HttpURLConnection so we can
                    // explicitly set the Content-Type for the file part (avoids 'null' type issues).
                    String boundary = "----ConnectBoundary" + System.currentTimeMillis();
                    URL postUrl = new URL(connectUrl + "publicapi/1/documents");
                    java.net.HttpURLConnection conn = (java.net.HttpURLConnection) postUrl.openConnection();
                    conn.setDoOutput(true);
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                    // Authorization
                    if (this.sessionToken != null && !this.sessionToken.isEmpty()) {
                        String headerValue = this.sessionToken.startsWith("session ") ? this.sessionToken : "session " + this.sessionToken;
                        conn.setRequestProperty("Authorization", headerValue);
                    } else {
                        String basic = java.util.Base64.getEncoder().encodeToString((this.email + ":" + this.password).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        conn.setRequestProperty("Authorization", "Basic " + basic);
                    }

                    try (java.io.OutputStream out = conn.getOutputStream(); java.io.BufferedOutputStream bos = new java.io.BufferedOutputStream(out)) {
                        String LINE_FEED = "\r\n";
                        // text fields
                        StringBuilder sb = new StringBuilder();
                        sb.append("--").append(boundary).append(LINE_FEED);
                        sb.append("Content-Disposition: form-data; name=\"workspaceUuid\"").append(LINE_FEED).append(LINE_FEED);
                        sb.append(workspaceUuid).append(LINE_FEED);

                        if (doc.getName() != null) {
                            sb.append("--").append(boundary).append(LINE_FEED);
                            sb.append("Content-Disposition: form-data; name=\"name\"").append(LINE_FEED).append(LINE_FEED);
                            sb.append(doc.getName()).append(LINE_FEED);
                        }
                        if (metadata != null && metadata.containsKey("parentUuid")) {
                            try {
                                String parent = metadata.get("parentUuid").getString();
                                sb.append("--").append(boundary).append(LINE_FEED);
                                sb.append("Content-Disposition: form-data; name=\"parentUuid\"").append(LINE_FEED).append(LINE_FEED);
                                sb.append(parent).append(LINE_FEED);
                            } catch (Exception ignored) {}
                        }
                        bos.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));

                        // file part header
                        String fileHeader = "--" + boundary + LINE_FEED
                                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + origName + "\"" + LINE_FEED
                                + "Content-Type: " + partContentType + LINE_FEED
                                + LINE_FEED;
                        bos.write(fileHeader.getBytes(java.nio.charset.StandardCharsets.UTF_8));

                        // file content
                        java.nio.file.Files.copy(tmp.toPath(), bos);
                        bos.write(LINE_FEED.getBytes(java.nio.charset.StandardCharsets.UTF_8));

                        // closing boundary
                        String end = "--" + boundary + "--" + LINE_FEED;
                        bos.write(end.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        bos.flush();
                    }

                    int responseCode = conn.getResponseCode();
                    java.io.InputStream respStream = responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream();
                    String respBody = "";
                    if (respStream != null) {
                        respBody = new String(respStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    }
                    logger.info("Received response: status={} body={}", responseCode, respBody);

                    if (responseCode == 200 || responseCode == 201) {
                        JSONObject respObj = new JSONObject(respBody);
                        String createdUuid = respObj.optString("uuid", respObj.optString("id", null));
                        if (createdUuid != null) {
                            logger.info("Document created with uuid={}", createdUuid);
                            return doc.toBuilder().setId(createdUuid).build();
                        } else {
                            logger.info("Document created but response did not contain uuid; returning original document");
                            return doc;
                        }
                    } else {
                        throw new RuntimeException("Failed to create document: HTTP " + responseCode + " - " + respBody);
                    }
                } finally {
                    if (tmp != null && tmp.exists()) {
                        try {
                            Files.deleteIfExists(tmp.toPath());
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // --- Helper methods copied/adapted from ConnectReader patterns ---
    private void testAuthentication(String connectUrl, String connectEmail, String connectPassword) {
        try {
            this.email = connectEmail;
            this.password = connectPassword;

            HttpResponse<kong.unirest.JsonNode> response = Unirest.get(connectUrl + "publicapi/1/me")
                    .basicAuth(connectEmail, connectPassword)
                    .header("Accept", "application/json")
                    .asJson();

            if (response.getBody() == null) {
                throw new RuntimeException("Empty authentication response from server");
            }

            if (response.getStatus() == 200) {
                if (response.getHeaders().containsKey("Authorization")) {
                    this.sessionToken = response.getHeaders().getFirst("Authorization");
                    logger.info("Authentication successful; session token obtained");
                } else {
                    logger.info("Authentication successful; using Basic Auth for subsequent requests");
                }
            } else {
                throw new RuntimeException("Authentication failed: HTTP " + response.getStatus());
            }
        } catch (UnirestException e) {
            throw new RuntimeException("Authentication network error", e);
        }
    }

    private String resolveWorkspaceIdentifier(String connectUrl, String identifier) throws Exception {
        // If it looks like a UUID (contains dashes), try to fetch directly
        if (identifier.contains("-")) {
            // Attempt to GET the workspace by uuid
            HttpResponse<kong.unirest.JsonNode> resp = Unirest.get(connectUrl + "publicapi/1/workspaces/" + identifier)
                    .header("Authorization", this.sessionToken != null ? (this.sessionToken.startsWith("session ") ? this.sessionToken : "session " + this.sessionToken) : null)
                    .basicAuth(this.email, this.password)
                    .asJson();
            if (resp.getStatus() == 200) {
                JSONObject obj = new JSONObject(resp.getBody().toString());
                return obj.optString("uuid", null);
            }
        }

        // Otherwise list workspaces and try to match by name
        int page = 1;
        int pageSize = 50;
        while (true) {
            HttpResponse<kong.unirest.JsonNode> resp = Unirest.get(connectUrl + "publicapi/1/myworkspaces")
                    .header("Authorization", this.sessionToken != null ? (this.sessionToken.startsWith("session ") ? this.sessionToken : "session " + this.sessionToken) : null)
                    .basicAuth(this.email, this.password)
                    .queryString("page", page)
                    .queryString("pageSize", pageSize)
                    .asJson();

            if (resp.getStatus() != 200) break;
            JSONObject respObj = new JSONObject(resp.getBody().toString());
            JSONArray workspaces = null;
            if (respObj.has("content")) {
                workspaces = respObj.getJSONArray("content");
            } else if (respObj.has("workspaces")) {
                workspaces = respObj.getJSONArray("workspaces");
            }
            if (workspaces != null) {
                for (int i = 0; i < workspaces.length(); i++) {
                    JSONObject ws = workspaces.getJSONObject(i);
                    if (identifier.equals(ws.optString("name")) || identifier.equals(ws.optString("uuid"))) {
                        return ws.optString("uuid");
                    }
                }
            }

            // Check pagination - try to find a metadata.last or hasMore flag, otherwise stop
            if (respObj.has("metadata") && respObj.getJSONObject("metadata").optBoolean("last", true)) break;
            if (!respObj.optBoolean("hasMore", false)) break;
            page++;
        }

        return null;
    }
}
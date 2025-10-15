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

import com.objective.threesixty.CheckboxField;
import com.objective.threesixty.Field;
import com.objective.threesixty.NumberField;
import com.objective.threesixty.TextField;
import com.objective.threesixty.remoteagent.sdk.agent.ConnectorForm;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Connector form definition used by 3Sixty admin UI to render configuration
 * fields for the Objective Connect connector. Keeps form fields minimal and
 * aligned with the simplified configuration approach used by this agent.
 */
@Component
/**
 * ConnectConnectorForm - defines the configuration form presented in the
 * 3Sixty administration UI for both source and output connector configuration.
 *
 * <p>Fields are intentionally minimal and documented to help administrators
 * understand required values (Connect URL, credentials, workspace filters).
 */
public class ConnectConnectorForm implements ConnectorForm {
    
    @Override
    public List<Field> getSourceRepositoryFields() {
        // Connect Server URL
        Field connectUrl = Field.newBuilder()
                .setLabel("Connect Server URL")
                .setDescription("The URL of your Objective Connect server. Default is the Australian server: https://secure.objectiveconnect.com/")
                .setId("connectUrl")
                .setTextField(TextField.newBuilder()
                        .setValue("https://secure.objectiveconnect.com/")
                        .build())
                .build();
                
        // Connect Email (Username)
        Field connectEmail = Field.newBuilder()
                .setLabel("Email Address")
                .setDescription("Your Connect account email address (used as username)")
                .setId("connectEmail")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        // Connect Password
        Field connectPassword = Field.newBuilder()
                .setLabel("Password")
                .setDescription("Your Connect account password")
                .setId("connectPassword")
                // Try to create a masked/password text field where supported by the SDK.
                .setTextField(buildPasswordTextField())
                .build();
                
        // Workspace UUID (specific workspace to process)
        Field workspaceUuid = Field.newBuilder()
                .setLabel("Workspace (Name or UUID)")
                .setDescription("Enter workspace name (e.g., 'My Project Workspace') or UUID. Leave empty to process all accessible workspaces")
                .setId("workspaceUuid")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        // Workgroup UUID Filter
        Field workgroupUuid = Field.newBuilder()
                .setLabel("Workgroup UUID")
                .setDescription("Filter workspaces by specific workgroup UUID. Leave empty to process all workgroups")
                .setId("workgroupUuid")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        return List.of(connectUrl, connectEmail, connectPassword, workspaceUuid, workgroupUuid);
    }

    @Override
    public List<Field> getOutputRepositoryFields() {
        // Connect Server URL
        Field connectUrl = Field.newBuilder()
                .setLabel("Connect Server URL")
                .setDescription("The URL of your Objective Connect server for output. Default is the Australian server: https://secure.objectiveconnect.com/")
                .setId("connectUrl")
                .setTextField(TextField.newBuilder()
                        .setValue("https://secure.objectiveconnect.com/")
                        .build())
                .build();
                
        // Connect Email (Username)
        Field connectEmail = Field.newBuilder()
                .setLabel("Email Address")
                .setDescription("Your Connect account email address (used as username)")
                .setId("connectEmail")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        // Connect Password
        Field connectPassword = Field.newBuilder()
                .setLabel("Password")
                .setDescription("Your Connect account password")
                .setId("connectPassword")
                // Try to create a masked/password text field where supported by the SDK.
                .setTextField(buildPasswordTextField())
                .build();
                
        // Workspace UUID (specific workspace to process)
        Field workspaceUuid = Field.newBuilder()
                .setLabel("Workspace (Name or UUID)")
                .setDescription("Enter workspace name (e.g., 'My Project Workspace') or UUID. Leave empty to process all accessible workspaces")
                .setId("workspaceUuid")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        // Workgroup UUID Filter
        Field workgroupUuid = Field.newBuilder()
                .setLabel("Workgroup UUID")
                .setDescription("Filter workspaces by specific workgroup UUID. Leave empty to process all workgroups")
                .setId("workgroupUuid")
                .setTextField(TextField.newBuilder().build())
                .build();

        // File Path (for reading from Connect to local directory)
        Field filePath = Field.newBuilder()
                .setLabel("Output File Path")
                .setId("filePath")
                .setTextField(TextField.newBuilder().build())
                .build();
                
        return List.of(connectUrl, connectEmail, connectPassword, workspaceUuid, workgroupUuid, filePath);
    }

        /**
         * Build a TextField intended for passwords. This method attempts several
         * common SDK builder methods via reflection (e.g. setSecret, setPassword,
         * setMasked, setObfuscated). If none are available it falls back to a
         * plain TextField so the code remains compatible with multiple SDK versions.
         */
        private TextField buildPasswordTextField() {
                TextField.Builder builder = TextField.newBuilder();
                // Try common method names that SDKs sometimes provide for masked fields
                String[] candidateMethods = {"setSecret", "setPassword", "setMasked", "setObfuscated", "mask"};
                for (String mName : candidateMethods) {
                        try {
                                java.lang.reflect.Method m = builder.getClass().getMethod(mName, boolean.class);
                                if (m != null) {
                                        m.invoke(builder, true);
                                        break;
                                }
                        } catch (NoSuchMethodException ignored) {
                                // method not present on this SDK version — try next
                        } catch (Exception ex) {
                                // If reflection fails for other reasons, stop trying further to avoid hiding real errors
                                break;
                        }
                }
                return builder.build();
        }

    @Override
    public List<Field> getContentServiceFields() {
        // Include documents
        Field includeDocuments = Field.newBuilder()
                .setLabel("Include Documents")
                .setDescription("Include file documents from Connect workspaces. Folder hierarchy is preserved automatically")
                .setId("includeDocuments")
                .setCheckboxField(CheckboxField.newBuilder().setValue(true).build())
                .build();
                
        // Include links
        Field includeLinks = Field.newBuilder()
                .setLabel("Include Links")
                .setDescription("Include link assets from Connect workspaces")
                .setId("includeLinks")
                .setCheckboxField(CheckboxField.newBuilder().setValue(false).build())
                .build();
                
        // Include comments/threads
        Field includeComments = Field.newBuilder()
                .setLabel("Include Comments")
                .setDescription("Include comments and discussion threads from Connect workspaces")
                .setId("includeComments")
                .setCheckboxField(CheckboxField.newBuilder().setValue(false).build())
                .build();
                
        // Include document versions
        Field includeVersions = Field.newBuilder()
                .setLabel("Include Document Versions")
                .setDescription("Include all versions of documents (not just latest)")
                .setId("includeVersions")
                .setCheckboxField(CheckboxField.newBuilder().setValue(false).build())
                .build();
                
        // Max workspaces
        Field maxWorkspaces = Field.newBuilder()
                .setLabel("Max Workspaces")
                .setDescription("Maximum number of workspaces to process")
                .setId("maxWorkspaces")
                .setNumberField(NumberField.newBuilder().setValue(100).build())
                .build();
                
        // Max documents per workspace
        Field maxDocumentsPerWorkspace = Field.newBuilder()
                .setLabel("Max Documents per Workspace")
                .setDescription("Maximum number of documents to retrieve per workspace")
                .setId("maxDocumentsPerWorkspace")
                .setNumberField(NumberField.newBuilder().setValue(1000).build())
                .build();

        // Asset page size (how many assets to request per page from Connect API)
        Field assetPageSize = Field.newBuilder()
                .setLabel("Asset Page Size")
                .setDescription("Number of assets to request per page from the Connect API. Server may cap this value. Default: 1000")
                .setId("assetPageSize")
                .setNumberField(NumberField.newBuilder().setValue(1000).build())
                .build();
                
        // Recent content only
        Field recentContentOnly = Field.newBuilder()
                .setLabel("Recent Content Only")
                .setDescription("Process only content created or modified in the last 30 days")
                .setId("recentContentOnly")
                .setCheckboxField(CheckboxField.newBuilder().setValue(false).build())
                .build();
                
        return List.of(includeDocuments, includeLinks, includeComments, 
                includeVersions, maxWorkspaces, maxDocumentsPerWorkspace, assetPageSize, recentContentOnly);
    }
}
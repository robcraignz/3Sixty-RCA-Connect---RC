# 3Sixty Connect Remote Connector ✅ FIXED

> **Status**: ✅ **Resolved SSL and Configuration Issues** - Application now starts successfully!

This is a 3Sixty Remote Connector implementation for integrating with Objective Connect's REST API. It allows 3Sixty to read documents, assets, and metadata from Objective Connect workspaces and workgroups.

## 🚀 Quick Start (Fixed Version)

1. **Configure the application**:
   ```bash
   cp application.yaml.template src/main/resources/application.yaml
   # Edit src/main/resources/application.yaml with your settings
   ```

2. **Build and run**:
   ```bash
   mvn clean package -DskipTests
   java -jar target/3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
   ```

3. **Verify successful startup** - Look for these messages:
   ```
   ✅ 3Sixty Connect Remote Connector started successfully!
   🌐 Service is ready to accept connections
   Agent token verification successful for agent: Connect-RCA
   ```

## 🔧 Recent Fixes Applied

### Automatic Folder Hierarchy Handling ✅ NEW
- **Enhancement**: Removed complex folder configuration options
- **Improvement**: Folders now handled automatically following 3Sixty SDK FileSystemReader best practices
- **Benefit**: Prevents BFS directory creation errors ("The system cannot find the path specified")
- **Compatibility**: Full backward compatibility maintained for existing job configurations

### SSL Configuration Issues ✅ RESOLVED
- **Problem**: Keystore errors and SSL configuration failures
- **Solution**: Fixed SSL configuration, changed to localhost gRPC, added proper Spring Boot lifecycle config

### Configuration Binding Issues ✅ RESOLVED  
- **Problem**: `ConfigurationPropertiesBindException` on startup
- **Solution**: Corrected YAML structure and added missing Spring Boot configurations

**📋 See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for complete details on fixes applied.**

## Project Structure

```
3Sixty-RCA-Connect-main/
├── src/main/java/com/objective/threesixty/agent/
│   ├── Application.java                    # Main Spring Boot application
│   ├── connect/
│   │   ├── ConnectReader.java             # Primary reader implementation
│   │   ├── ConnectWriter.java             # Primary writer implementation
│   │   └── ConnectConnectorForm.java      # Primary form configuration
│   └── jira/                              # Legacy Jira components (kept for compatibility)
├── src/main/resources/
│   └── application.yaml                   # 3Sixty system configuration (MUST BE UPDATED)
├── application.yaml.template              # Configuration template with instructions
├── setup.bat                             # Windows setup script
├── pom.xml                               # Maven dependencies (Spring Boot 2.7.18)
└── README.md                             # This file
```

## Features

- **🏢 Workspace-Based Processing**: Process entire Connect workspaces or specific workgroups
- **🔍 Flexible Workspace Resolution**: Support for both workspace names and UUIDs
- **📎 Read Connect Assets**: Retrieve documents and links from Connect workspaces
- **� Automatic Folder Hierarchy**: Preserves nested folder structure automatically (following 3Sixty SDK best practices)
- **�📊 Metadata Extraction**: Extract comprehensive asset metadata (name, type, size, dates, authors)
- **📥 Binary Content**: Download asset binary content for documents
- **⚙️ Configurable**: Support for custom Connect server URLs and authentication
- **🛡️ Error Handling**: Comprehensive error handling and logging
- **📏 Scalable**: Support for large workspaces with configurable pagination and limits
- **🔗 URL Parsing**: Extract workspace and workgroup UUIDs from Connect share URLs
- **✍️ Write Support**: Upload documents and create assets in Connect workspaces
- **🔄 Backward Compatible**: Seamlessly handles legacy configurations

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- 3Sixty SDK 1.3.0
- Access to an Objective Connect server
- Connect user credentials (email and password)
- Access to the Connect workspaces you want to process

## Setup

### 1. Connect Server Access

To use this connector, you need:

1. An Objective Connect server URL (e.g., `https://secure.objectiveconnect.com/`)
2. Valid user credentials (email and password)
3. Access to the workspaces you want to process

### 2. Configuration

The connector requires configuration in two places:

#### A. Application Configuration (`src/main/resources/application.yaml`)

The `application.yaml` file contains the 3Sixty system connection settings. **You must update this file before deploying:**

```yaml
server:
  port: 8082

remote-agent:
  # REQUIRED: Update this token to match your 3Sixty system
  token: 360_ObjectiveConnect_1758607705050
  
  # REQUIRED: Update this to your actual 3Sixty admin server URL
  server-url: https://your-production-3sixty.com:8443/3sixty-admin/
  
  # Agent name as it appears in 3Sixty admin
  agent-name: ObjectiveConnect
  
  grpc-server:
    host: localhost
    port: 50052
    timeouts:
      configure-connector-form-rpc: 120
      share-document-metadata-rpc: 30
      share-documents-rpc: 300
      share-document-rpc: 60
      send-deletion-response-rpc: 60
      validate-agent-token-rpc: 60
      write-document-request-rpc: 30
      get-extended-document-rpc: 30
  
  ssl-config:
    # Set to true for production HTTPS environments
    enabled: false
    ca-certs:
      password: objective

logging:
  level:
    # Set to INFO for production, DEBUG for troubleshooting
    com.objective.threesixty:
      remoteagent.sdk: INFO
      agent: INFO
    com.objective.threesixty.agent.connect: INFO

spring:
  main:
    web-application-type: reactive
  webflux:
    base-path: /api
```

#### B. Connector Configuration (via 3Sixty Admin UI)

Once the application is running and registered with 3Sixty, configure the connector through the 3Sixty admin interface:

##### Source Repository Fields:
- **Connect Server URL**: Your Connect server URL (e.g., `https://secure.objectiveconnect.com/`)
- **Connect Email**: Your Connect account email address
- **Connect Password**: Your Connect account password
- **Workspace (Name or UUID)**: Workspace name or UUID to process
- **Workgroup UUID (Optional)**: Filter by specific workgroup

##### Content Service Fields:
- **Include Documents**: Whether to include document assets (default: true)
- **Include Links**: Whether to include link assets (default: false)
- **Max Workspaces**: Maximum number of workspaces to process (default: 10)
- **Max Assets per Workspace**: Maximum assets per workspace (default: 1000)
- **Include Comments**: Whether to include asset comments (default: false)

**📁 Folder Hierarchy**: Folder structure is preserved automatically following 3Sixty SDK best practices. Documents in nested folders will be placed in the correct directory structure without requiring separate folder configuration.

### 3. Deployment Steps

#### Option A: Using the Setup Script (Windows)

1. **Run the Setup Script**:
   ```cmd
   setup.bat
   ```
   The script will:
   - Check Java and Maven requirements
   - Help copy the configuration template
   - Build and run the application automatically

#### Option B: Manual Setup

1. **Copy Configuration Template**:
   ```bash
   # Copy the template to create your configuration
   cp application.yaml.template src/main/resources/application.yaml
   ```

2. **Update Configuration**:
   ```bash
   # Edit the application.yaml file
   nano src/main/resources/application.yaml
   ```

3. **Update Required Fields**:
   - Change `YOUR_3SIXTY_AGENT_TOKEN_HERE` to your actual token
   - Change `YOUR_3SIXTY_SERVER` to your production 3Sixty admin server
   - Set `ssl-config.enabled: true` for HTTPS environments
   - Adjust logging levels for production (`INFO` instead of `TRACE`)

4. **Build Application**:
   ```bash
   mvn clean package
   ```

5. **Deploy and Run**:
   ```bash
   java -jar target/3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
   ```

#### Verification Steps

6. **Verify Registration**: Check 3Sixty admin interface for the registered "ObjectiveConnect" agent

7. **Configure Data Source**: Set up the connector configuration through the 3Sixty admin UI

## Building and Running

### Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- 3Sixty SDK 1.3.0 (automatically downloaded via Maven)
- Spring Boot 2.7.18 (configured for 3Sixty SDK compatibility)

### Build the Project

```bash
# Clean build and package
mvn clean compile package -DskipTests

# The build will create target/3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
```

### Configuration Requirements

**⚠️ IMPORTANT**: Before running, you must update `src/main/resources/application.yaml`:

1. Set your 3Sixty admin server URL: `remote-agent.server-url`
2. Update the agent token: `remote-agent.token`
3. Configure SSL settings: `remote-agent.ssl-config.enabled`
4. Adjust logging levels for production

### Run the Application

```bash
java -jar target/3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
```

The application will:
1. Start on port 8082 by default
2. Connect to your 3Sixty admin server
3. Register as the "ObjectiveConnect" remote agent
4. Wait for configuration via the 3Sixty admin interface

### Verification

Look for these success indicators:
- Spring Boot banner appears
- No bean configuration errors
- "ObjectiveConnect" agent appears in 3Sixty admin
- Application remains running without errors

## API Endpoints Used

This connector uses the following Objective Connect REST API endpoints:

- `POST /api/v1/auth/login` - Authenticate and obtain session token
- `GET /api/v1/workspaces` - List accessible workspaces
- `GET /api/v1/workspaces/{uuid}` - Get workspace details
- `GET /api/v1/workspaces/{uuid}/assets` - List assets in workspace
- `GET /api/v1/assets/{uuid}` - Get asset details
- `GET /api/v1/assets/{uuid}/content` - Download asset binary content
- `POST /api/v1/workspaces/{uuid}/assets` - Create new asset
- `PUT /api/v1/assets/{uuid}/content` - Upload asset content

OpenAPI reference (paths fragment): `docs/openapi/paths.json` — kept in the `docs/openapi/` folder for developer reference and client generation.

Project documentation and helper scripts have been organised to reduce root clutter:

- Documentation: `docs/` (contains `TROUBLESHOOTING.md`, `API_AUTHENTICATION_FIX.md`, `JSON_PARSING_FIX.md`, `CHANGELOG.md`, and `config/` templates)
- Scripts: `scripts/` (contains `setup.bat`, `start-agent.bat`, and `validate-config.bat`)

Use the copies in `scripts/` and `docs/config/` where applicable. This keeps the project root focused on source code and `README.md` as the main entry point.

## Implementation Details

### ConnectReader

The `ConnectReader` class implements the `RepositoryReader` interface and provides:

- `getDocuments()`: Retrieves all assets from Connect workspaces with automatic folder hierarchy handling
- `getDocument()`: Gets a specific document by ID  
- `getDocumentMetadata()`: Extracts metadata from Connect assets
- `getDocumentBinary()`: Downloads the binary content of assets (folders handled automatically for directory creation)
- `deleteDocument()`: Placeholder for asset deletion
- `resolveWorkspaceIdentifier()`: Resolves workspace names to UUIDs

### Automatic Folder Hierarchy

Following 3Sixty SDK best practices, the connector now:

1. **Skips folder assets** in document processing to prevent BFS directory creation issues
2. **Preserves parent-child relationships** using `setParentPath()` for proper hierarchy
3. **Creates directories automatically** when BFS processes child documents
4. **Maintains backward compatibility** with existing job configurations containing `includeFolders` parameters
5. **Simplifies user experience** by removing complex folder configuration options

This approach aligns with the official 3Sixty SDK FileSystemReader sample and resolves common BFS folder creation errors.

### Workspace Processing Flow

1. **Authentication**: Validates credentials and obtains session token
2. **Workspace Resolution**: Resolves workspace names/UUIDs and validates access
3. **Asset Discovery**: Discovers all assets within specified workspaces
4. **Content Extraction**: Extracts asset metadata and prepares for content download
5. **Document Creation**: Creates 3Sixty documents for each asset

### ConnectConnectorForm

The `ConnectConnectorForm` class defines the simplified configuration form that users will see in the 3Sixty interface, including:

- Connect server connection parameters
- Workspace identification (name or UUID)  
- Asset type selection and processing limits (documents and links)
- Optional workgroup filtering

**Note**: Folder handling options have been removed as folders are now processed automatically to ensure proper directory structure creation.

### ConnectWriter

The `ConnectWriter` class provides functionality for writing documents back to Connect:

- Creates new assets in Connect workspaces
- Uploads binary content for documents
- Handles authentication and session management
- Supports workspace name resolution

## Workspace Resolution

The connector supports flexible workspace identification:

### By Workspace Name
```
Workspace Field: "Customer Portal Workspace"
→ System searches and resolves to UUID automatically
```

### By Workspace UUID
```
Workspace Field: "318d-97b1-2c87-4a32-9c45-6283-d874-67a9"
→ System detects UUID format and uses directly
```

### URL Parsing (Future Enhancement)
The system includes URL parsing capabilities for Connect share URLs:
```
URL: https://secure.objectiveconnect.com/share/318d-97b1-2c87-4a32-9c45-6283-d874-67a9?workgroupUuid=64a5-18e2-5b4c-48a2-ab26-3cac-55ee-f7aa
→ Extracts workspace UUID: 318d-97b1-2c87-4a32-9c45-6283-d874-67a9
→ Extracts workgroup UUID: 64a5-18e2-5b4c-48a2-ab26-3cac-55ee-f7aa
```

## Error Handling

The connector includes comprehensive error handling:

- HTTP status code validation
- Network connectivity issues
- Authentication failures  
- Workspace access validation
- Invalid workspace names or UUIDs
- Workspace name resolution failures
- Missing assets or content
- Individual asset processing failures (continues with next asset)

All errors are logged with appropriate detail levels and console feedback.

## Logging

The application uses SLF4J for logging with the following levels:

- `INFO`: General application information
- `DEBUG`: Detailed Connect API interactions  
- `ERROR`: Error conditions and exceptions

## Security Considerations

- Credentials are stored securely in the 3Sixty configuration
- HTTPS is used for all Connect API communications
- No credentials are logged or exposed in error messages
- Workspace access is validated before processing
- Session tokens are managed securely

## Performance Considerations

- **Pagination**: Uses Connect's pagination to handle large workspaces efficiently
- **Configurable Limits**: Set maximum workspaces and assets to control processing time
- **Error Resilience**: Continues processing even if individual assets fail
- **Workspace Resolution Caching**: Efficient workspace name-to-UUID resolution
- **Session Management**: Reuses authentication tokens across requests

## Limitations

- Currently focuses on reading from Connect (write operations are basic)
- Limited to documents and links (folders handled automatically for directory structure)
- Requires workspace-level access permissions
- Workspace names must be unique for proper resolution

## Future Enhancements

Potential improvements could include:

- Support for multiple workspace processing in a single configuration
- Enhanced asset filtering capabilities
- Advanced write operations (update existing assets)
- Support for Connect webhooks and real-time synchronization
- Enhanced metadata extraction for specialized asset types
- Caching for performance optimization
- Support for Connect workflows and approvals
- Asset versioning and history support

## Troubleshooting

### Configuration Issues

#### Bean Ambiguity Errors
If you encounter errors like "No qualifying bean of type 'RepositoryReader' available: expected single matching bean but found 2", ensure the Spring Boot version is compatible:

```xml
<!-- Use Spring Boot 2.7.18 for compatibility with 3Sixty SDK 1.3.0 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter</artifactId>
    <version>2.7.18</version>
</dependency>
```

#### Application Configuration
Verify your `application.yaml` has the correct structure:

```yaml
remote-agent:
  token: 360_ObjectiveConnect_1758607705050  # Update this
  server-url: https://your-server:8443/3sixty-admin/  # Update this
  agent-name: ObjectiveConnect
  # ... rest of configuration
```

#### SnakeYAML Dependency Issues
If you see `NoClassDefFoundError: org/yaml/snakeyaml/inspector/TagInspector`, ensure the dependency is included:

```xml
<dependency>
    <groupId>org.yaml</groupId>
    <artifactId>snakeyaml</artifactId>
    <version>2.0</version>
</dependency>
```

### Runtime Issues

1. **Authentication Failed**: Verify your email and password are correct
2. **Workspace Not Found**: Check workspace name spelling or use UUID directly
3. **No Assets Found**: Ensure the workspace has assets and you have access permissions
4. **Network Issues**: Verify connectivity to your Connect server
5. **Session Expired**: The connector will automatically reauthenticate as needed
6. **Workspace Resolution Failed**: Check available workspace names in logs
7. **3Sixty Connection Failed**: Verify the `server-url` and `token` in `application.yaml`
8. **BFS Directory Errors**: These should be resolved with automatic folder handling, but check logs for any legacy configuration issues

### Common Issues

1. **Authentication Failed**: Verify your email and password are correct
2. **Workspace Not Found**: Check workspace name spelling or use UUID directly
3. **No Assets Found**: Ensure the workspace has assets and you have access permissions
4. **Network Issues**: Verify connectivity to your Connect server
5. **Session Expired**: The connector will automatically reauthenticate as needed
6. **Workspace Resolution Failed**: Check available workspace names in logs

### Debug Mode

Enable debug logging by setting the log level in `application.yaml`:

```yaml
logging:
  level:
    com.objective.threesixty.agent.connect: DEBUG
```

### Console Output

The connector provides detailed console feedback including:

- 🔧 Initialization progress
- 🔐 Authentication status  
- 🏢 Workspace resolution and validation
- 🔍 Asset discovery progress
- 📄 Asset processing counts
- 📎 Content download status
- 📁 Automatic folder hierarchy preservation status
- 🔄 Backward compatibility notifications for legacy configurations
- ✅ Success confirmations
- ❌ Error details

## Migration from Jira Connector

This connector has been refactored from the original 3Sixty Jira Remote Connector. If you're migrating from the Jira version:

1. **Remove Old Directory**: The `3Sixty-RCA-Jira/` directory can be safely deleted as it contains the old Jira implementation
2. **Update Configuration**: Replace your Jira configuration with the new Connect configuration parameters
3. **Test Workspace Access**: Verify you can access your Connect workspaces before running full processing

## License

This project is licensed under the same license as the 3Sixty SDK.

## Support

For issues and questions:

1. Check the logs for detailed error messages
2. Verify your Connect server configuration and workspace access
3. Test workspace name resolution using available workspace lists
4. Ensure you have the correct permissions in Connect
5. Contact your 3Sixty administrator for assistance 
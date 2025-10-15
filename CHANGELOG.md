# Changelog

All notable changes to the 3Sixty Connect Remote Connector will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.1] - 2025-09-23

### Fixed
- **Bean Ambiguity Issues**: Resolved Spring bean conflicts by adding `@Primary` annotations to Connect components
  - ConnectReader marked as primary RepositoryReader implementation
  - ConnectWriter marked as primary RepositoryWriter implementation  
  - ConnectConnectorForm marked as primary ConnectorForm implementation
- **Spring Boot Compatibility**: Downgraded from Spring Boot 3.4.1 to 2.7.18 for 3Sixty SDK 1.3.0 compatibility
- **Maven Compiler Configuration**: Added `-parameters` flag for proper parameter name retention
- **SnakeYAML Dependency**: Added explicit SnakeYAML 2.0 dependency for YAML configuration processing

### Changed
- **Spring Boot Version**: Downgraded to 2.7.18 for better compatibility with 3Sixty SDK
- **Maven Build Configuration**: Enhanced with compiler parameters and explicit dependencies
- **Application Configuration**: Updated server URL format to include trailing slash
- **Documentation**: Enhanced README with detailed configuration instructions and troubleshooting

### Technical Improvements
- Resolved `UnsatisfiedDependencyException` for BinariesAction, WriteDocumentAction, and BaseAgent
- Fixed `ConfigurationPropertiesBindException` through Spring Boot version compatibility
- Eliminated `NoClassDefFoundError` for SnakeYAML TagInspector
- Improved error handling and logging configuration

## [1.0.0] - 2025-09-23

### Added
- Initial release of 3Sixty Connect Remote Connector
- Complete refactoring from Jira to Objective Connect integration
- ConnectConnectorForm with flexible workspace configuration
- ConnectReader for reading Connect workspaces and assets
- ConnectWriter for uploading documents to Connect workspaces
- Flexible workspace resolution supporting both names and UUIDs
- Connect share URL parsing capabilities
- Australian Connect server as default configuration
- Comprehensive error handling and logging
- Support for Spring Boot 3.4.1 and Java 17
- Integration with 3Sixty SDK 1.3.0

### Features
- **Workspace Processing**: Process entire Connect workspaces or specific workgroups
- **Asset Types**: Support for documents, folders, and links
- **Metadata Extraction**: Comprehensive asset metadata collection
- **Binary Content**: Download and upload asset binary content
- **Authentication**: JWT token-based authentication with Connect API
- **Performance**: Pagination support for large workspaces
- **Flexibility**: Configurable processing limits and asset type filtering

### Technical Details
- **Framework**: Spring Boot 3.4.1
- **Java Version**: Java 17
- **API Client**: Unirest HTTP client
- **Build Tool**: Maven
- **Architecture**: Component-based with Spring annotations
- **Logging**: SLF4J with detailed console feedback

### Documentation
- Complete README with setup and configuration instructions
- API endpoint documentation
- Troubleshooting guide
- Migration instructions from Jira connector
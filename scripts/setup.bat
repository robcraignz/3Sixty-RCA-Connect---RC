@echo off
REM Setup helper for 3Sixty Connect Remote Connector
echo Running setup tasks for 3Sixty Connect Remote Connector...
REM Add environment-specific setup steps here (install JRE, set JAVA_HOME, etc.)
echo Please edit scripts\setup.bat to customize setup tasks for your environment.
@echo off
REM 3Sixty Connect Remote Connector - Setup Script
REM This script helps setup and run the connector

echo.
echo ========================================
echo 3Sixty Connect Remote Connector Setup
echo ========================================
echo.

REM Check if Java is available
java -version > nul 2>&1
if errorlevel 1 (
    echo ERROR: Java 17 or higher is required but not found in PATH
    echo Please install Java 17+ and ensure it's in your PATH
    pause
    exit /b 1
)

REM Check if Maven is available
mvn -version > nul 2>&1
if errorlevel 1 (
    echo ERROR: Maven 3.6+ is required but not found in PATH
    echo Please install Maven and ensure it's in your PATH
    pause
    exit /b 1
)

REM Check if application.yaml exists
if not exist "src\main\resources\application.yaml" (
    echo.
    echo WARNING: application.yaml not found!
    echo You need to create src\main\resources\application.yaml from the template
    echo.
    echo Copy application.yaml.template to src\main\resources\application.yaml
    echo and update the following required fields:
    echo   - remote-agent.token: YOUR_3SIXTY_AGENT_TOKEN_HERE
    echo   - remote-agent.server-url: https://YOUR_3SIXTY_SERVER:8443/3sixty-admin/
    echo.
    echo Would you like to copy the template now? (y/n)
    set /p choice="> "
    if /i "%choice%"=="y" (
        copy application.yaml.template src\main\resources\application.yaml
        echo Template copied! Please edit src\main\resources\application.yaml before continuing.
        pause
        exit /b 0
    )
)

echo Building the application...
echo.
mvn clean compile package -DskipTests
if errorlevel 1 (
    echo.
    echo ERROR: Build failed! Please check the Maven output above.
    pause
    exit /b 1
)

echo.
echo ========================================
echo Build successful!
echo ========================================
echo.
echo Starting 3Sixty Connect Remote Connector...
echo.
echo The application will:
echo  1. Start on port 8082
echo  2. Connect to your 3Sixty admin server
echo  3. Register as 'ObjectiveConnect' remote agent
echo.
echo Press Ctrl+C to stop the application
echo.

java -jar target\3Sixty-RCA-Connect-1.0-SNAPSHOT.jar

pause


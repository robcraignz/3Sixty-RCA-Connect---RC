@echo off
REM Start the 3Sixty Connect Remote Connector (simple helper)
set JAR=target\3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
if exist %JAR% (
    echo Starting agent using %JAR%
    java -jar %JAR%
) else (
    echo Cannot find %JAR% - run mvn package first
)
@echo off
REM 3Sixty Remote Connection Agent - Startup Script

echo.
echo =====================================================
echo  3Sixty Remote Connection Agent - Startup
echo =====================================================
echo.

REM Check if JAR file exists
if not exist "target\3Sixty-RCA-Connect-1.0-SNAPSHOT.jar" (
    echo ❌ JAR file not found. Building project...
    echo.
    call mvn clean package -DskipTests
    if %errorlevel% neq 0 (
        echo ❌ Build failed! Check errors above.
        pause
        exit /b 1
    )
    echo ✅ Build successful!
    echo.
)

echo 🚀 Starting 3Sixty Remote Connection Agent...
echo.
echo Look for these success messages:
echo   - "Agent token verification successful"
echo   - "3Sixty Connect Remote Connector started successfully!"
echo.
echo Press Ctrl+C to stop the application
echo.

REM Start the application
java -jar target\3Sixty-RCA-Connect-1.0-SNAPSHOT.jar

echo.
echo Application has stopped.
pause


@echo off
REM Validate sample configuration file
if exist docs\config\application-working-example.yaml (
    echo Found example config at docs\config\application-working-example.yaml
) else (
    echo Example config not found - please see docs/ for configuration guidance
)
@echo off
REM 3Sixty Remote Connection Agent - Configuration Validator
REM This script validates your configuration before deployment

echo.
echo =====================================================
echo  3Sixty Remote Connection Agent - Config Validator
echo =====================================================
echo.

REM Check if application.yaml exists
if not exist "src\main\resources\application.yaml" (
    echo ❌ ERROR: application.yaml not found!
    echo.
    echo Please copy the template:
    echo   copy application.yaml.template src\main\resources\application.yaml
    echo.
    echo Then edit the configuration file with your settings.
    pause
    exit /b 1
)

echo ✅ Configuration file found: src\main\resources\application.yaml
echo.

REM Check for template values that need to be updated
findstr /C:"YOUR_3SIXTY_AGENT_TOKEN_HERE" "src\main\resources\application.yaml" >nul 2>&1
if %errorlevel%==0 (
    echo ❌ ERROR: Please update the agent token in application.yaml
    echo   Current: YOUR_3SIXTY_AGENT_TOKEN_HERE
    echo   Update to your actual 3Sixty agent token
    echo.
)

findstr /C:"YOUR_3SIXTY_SERVER" "src\main\resources\application.yaml" >nul 2>&1
if %errorlevel%==0 (
    echo ❌ ERROR: Please update the server URL in application.yaml
    echo   Current: YOUR_3SIXTY_SERVER
    echo   Update to your actual 3Sixty server URL
    echo.
)

REM Check for common configuration issues
findstr /C:"host: tau.objectivedemo.com" "src\main\resources\application.yaml" >nul 2>&1
if %errorlevel%==0 (
    echo ⚠️  WARNING: gRPC host should be 'localhost', not remote server
    echo   Found: host: tau.objectivedemo.com
    echo   Should be: host: localhost
    echo.
)

findstr /C:"path: keystore.jks" "src\main\resources\application.yaml" >nul 2>&1
if %errorlevel%==0 (
    echo ❌ ERROR: Invalid keystore path found
    echo   Remove 'path: keystore.jks' from ssl-config.ca-certs
    echo   This was causing SSL errors
    echo.
)

findstr /C:"enabled: true" "src\main\resources\application.yaml" >nul 2>&1
if %errorlevel%==0 (
    echo ℹ️  INFO: SSL is enabled
    echo   For development, consider setting 'enabled: false'
    echo   For production, ensure certificates are properly configured
    echo.
)

echo =====================================================
echo  Configuration Validation Complete
echo =====================================================
echo.
echo Next steps:
echo   1. Review any warnings/errors above
echo   2. Run: mvn clean package -DskipTests
echo   3. Test: java -jar target\3Sixty-RCA-Connect-1.0-SNAPSHOT.jar
echo.
echo For detailed troubleshooting, see TROUBLESHOOTING.md
echo.
+ 
pause


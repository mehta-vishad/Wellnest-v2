@echo off

REM WellNest Node Startup Scripts for Windows

echo WellNest Distributed AI Assistant
echo =================================

REM Check if .env file exists
if exist .env (
    echo Found .env file - API key will be loaded automatically
) else (
    REM Check for OpenAI API key in environment
    if "%OPENAI_API_KEY%"=="" (
        echo Error: OPENAI_API_KEY not found in .env file or environment variables
        echo Please create a .env file with: OPENAI_API_KEY=your_api_key_here
        exit /b 1
    )
)

REM Parse command line arguments
if "%1"=="wellness" goto start_wellness
if "%1"=="productivity" goto start_productivity
if "%1"=="both" goto start_both
goto usage

:start_wellness
echo Starting Wellness Node on port 25251...
mvn exec:java -Dexec.mainClass=com.wellnest.WellNestApplication -Dexec.args=wellness-node
goto end

:start_productivity
echo Starting Productivity Node on port 25252...
mvn exec:java -Dexec.mainClass=com.wellnest.WellNestApplication -Dexec.args=productivity-node
goto end

:start_both
echo Starting both WellNest nodes...
echo Opening wellness node in new window...
start "WellNest Wellness Node" cmd /k "cd /d %~dp0 && mvn exec:java -Dexec.mainClass=com.wellnest.WellNestApplication -Dexec.args=wellness-node"

echo Waiting 5 seconds before starting productivity node...
timeout /t 5 /nobreak > nul

echo Opening productivity node in new window...
start "WellNest Productivity Node" cmd /k "cd /d %~dp0 && mvn exec:java -Dexec.mainClass=com.wellnest.WellNestApplication -Dexec.args=productivity-node"

echo Both nodes are starting in separate windows...
echo You can interact with either node's CLI directly.
echo To stop, close the respective command windows.
goto end

:usage
echo Usage: %0 {wellness^|productivity^|both}
echo.
echo Examples:
echo   %0 wellness      # Start wellness node only
echo   %0 productivity  # Start productivity node only
echo   %0 both          # Start both nodes in separate windows
echo.
echo Note: API key will be loaded from .env file
exit /b 1

:end

@echo off
setlocal
cd /d "%~dp0"

rem ============================================================
rem  Warehouse WMS - one-click start (Windows)
rem  Usage: double-click this file, or run  .\start.bat
rem  Opens 2 windows: backend (8080) and frontend (5173)
rem  NOTE: keep this file ASCII-only. cmd.exe reads .bat with the
rem        system code page (GBK here); non-ASCII text breaks it.
rem ============================================================

rem --- 1. Paths: edit these two lines if JDK / Maven moved ---
if "%WAREHOUSE_JAVA_HOME%"=="" set "WAREHOUSE_JAVA_HOME=D:\HMCL-3.5.7\jdk-17.0.11.9-hotspot"
if "%WAREHOUSE_MAVEN_HOME%"=="" set "WAREHOUSE_MAVEN_HOME=D:\tools\apache-maven-3.9.9"

rem System JAVA_HOME points to JDK 8; Spring Boot 3 needs JDK 17.
set "JAVA_HOME=%WAREHOUSE_JAVA_HOME%"
set "PATH=%JAVA_HOME%\bin;%WAREHOUSE_MAVEN_HOME%\bin;%PATH%"
set "MVN=%WAREHOUSE_MAVEN_HOME%\bin\mvn.cmd"

rem --- 2. Pre-flight checks ---
if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [ERROR] JDK 17 not found: %JAVA_HOME%
  echo         Edit WAREHOUSE_JAVA_HOME at the top of start.bat
  pause & exit /b 1
)
if not exist "%MVN%" (
  echo [ERROR] Maven not found: %MVN%
  echo         Edit WAREHOUSE_MAVEN_HOME at the top of start.bat
  pause & exit /b 1
)
where node >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Node.js not found. Install Node.js 18 or newer.
  pause & exit /b 1
)

rem --- 3. Install frontend deps on first run ---
if not exist "frontend\node_modules" (
  echo [SETUP] First run: installing frontend dependencies...
  pushd frontend
  npm install
  if errorlevel 1 ( popd & echo [ERROR] npm install failed & pause & exit /b 1 )
  popd
)

rem --- 4. Start backend in its own window (close window = stop) ---
echo [1/2] Starting Spring Boot backend on port 8080 ...
start "Warehouse-Backend-8080" /d "%~dp0backend" cmd /k %MVN% spring-boot:run

rem --- 5. Wait until backend is up before opening the frontend ---
echo [2/2] Waiting for backend (max 90s) ...
set /a TRIES=0
:WAIT_BACKEND
curl -s -o NUL http://127.0.0.1:8080/h2-console >nul 2>&1
if not errorlevel 1 goto BACKEND_READY
set /a TRIES+=1
if %TRIES% GEQ 90 (
  echo [WARN] Backend not ready in 90s. Starting frontend anyway; check backend window.
  goto START_FRONTEND
)
ping -n 2 127.0.0.1 >nul
goto WAIT_BACKEND

:BACKEND_READY
echo       Backend is ready

:START_FRONTEND
start "Warehouse-Frontend-5173" /d "%~dp0frontend" cmd /k npm run dev

echo.
echo  ============================================
echo   Started. Two windows are running the services.
echo   Frontend : http://localhost:5173
echo   Backend  : http://localhost:8080
echo   H2       : http://localhost:8080/h2-console
echo   Login    : admin / 123456
echo   Close the two windows to stop both services.
echo  ============================================
echo.
exit /b 0

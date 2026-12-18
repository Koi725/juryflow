@echo off
rem Start the JuryFlow server without Docker (Windows).
rem
rem   start-server.bat [path\to\juryflow-server.jar]
rem
rem Needs Java 21 (JAVA_HOME or PATH) and a PostgreSQL database (docs\deployment.md, "Without Docker").
rem Settings come from the environment and, if it exists, from "server.env" next to this script (or the file in
rem JURYFLOW_ENV_FILE). Variables already set in the environment win over the file.
rem Jar: the argument, else juryflow-server.jar next to this script, else server\target\juryflow-server.jar.
setlocal EnableExtensions
set "HERE=%~dp0"

set "ENVFILE=%JURYFLOW_ENV_FILE%"
if "%ENVFILE%"=="" set "ENVFILE=%HERE%server.env"
if exist "%ENVFILE%" (
  for /f "usebackq eol=# tokens=1* delims==" %%A in ("%ENVFILE%") do (
    if not defined %%A set "%%A=%%B"
  )
  echo Settings read from %ENVFILE%
)

set "JAR=%~1"
if "%JAR%"=="" if exist "%HERE%juryflow-server.jar" set "JAR=%HERE%juryflow-server.jar"
if "%JAR%"=="" if exist "%HERE%..\server\target\juryflow-server.jar" set "JAR=%HERE%..\server\target\juryflow-server.jar"
if "%JAR%"=="" (
  echo juryflow-server.jar not found. Pass its path, or build it: cd server ^&^& mvnw package -DskipTests
  exit /b 1
)
if not exist "%JAR%" (
  echo File not found: %JAR%
  exit /b 1
)

set "JAVA_BIN="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_BIN (
  where java >nul 2>nul && set "JAVA_BIN=java"
)
if not defined JAVA_BIN (
  echo Java 21 not found. Install it or set JAVA_HOME.
  exit /b 1
)

if not defined SERVER_PORT set "SERVER_PORT=8080"
echo Starting %JAR% on port %SERVER_PORT%
"%JAVA_BIN%" %JAVA_OPTS% -jar "%JAR%"
exit /b %ERRORLEVEL%

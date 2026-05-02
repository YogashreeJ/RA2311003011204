@REM ----------------------------------------------------------------------------
@REM Licensed to the Apache Software Foundation (ASF) under one
@REM or more contributor license agreements.
@REM Maven Wrapper Windows Batch Script
@REM ----------------------------------------------------------------------------

@IF "%__MVNW_ARG0_NAME__%"=="" (SET __MVNW_ARG0_NAME__=%~nx0)
@SET __ MVNW_CMD__=%COMSPEC%
@IF "%COMSPEC%"=="" (SET __MVNW_CMD__=cmd.exe)

@SETLOCAL

@SET MAVEN_WRAPPER_JAR=%~dp0.mvn\wrapper\maven-wrapper.jar
@SET MAVEN_WRAPPER_PROPERTIES=%~dp0.mvn\wrapper\maven-wrapper.properties
@SET MVNW_REPOURL=
@SET MVNW_USERNAME=
@SET MVNW_PASSWORD=

@FOR /F "usebackq tokens=1,2 delims==" %%A IN ("%MAVEN_WRAPPER_PROPERTIES%") DO (
    @IF "%%A"=="distributionUrl" SET DISTRIBUTION_URL=%%B
    @IF "%%A"=="wrapperUrl" SET WRAPPER_URL=%%B
)

@SET MAVEN_USER_HOME=%USERPROFILE%\.m2
@SET MAVEN_HOME=%MAVEN_USER_HOME%\wrapper\dists\apache-maven-3.9.9

@IF EXIST "%MAVEN_HOME%\bin\mvn.cmd" GOTO run_maven

@ECHO Downloading Maven 3.9.9 (first run only, please wait)...

@SET DOWNLOAD_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip
@SET MAVEN_ZIP=%TEMP%\apache-maven-3.9.9-bin.zip

@IF NOT EXIST "%MAVEN_USER_HOME%\wrapper\dists" MKDIR "%MAVEN_USER_HOME%\wrapper\dists"

@powershell -Command "& {[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%DOWNLOAD_URL%' -OutFile '%MAVEN_ZIP%'}"

@IF NOT EXIST "%MAVEN_ZIP%" (
    @ECHO ERROR: Failed to download Maven. Check your internet connection.
    @EXIT /B 1
)

@ECHO Extracting Maven...
@powershell -Command "& {Expand-Archive -Path '%MAVEN_ZIP%' -DestinationPath '%MAVEN_USER_HOME%\wrapper\dists' -Force}"
@DEL "%MAVEN_ZIP%"

:run_maven
@SET PATH=%MAVEN_HOME%\bin;%PATH%
@"%MAVEN_HOME%\bin\mvn.cmd" %*

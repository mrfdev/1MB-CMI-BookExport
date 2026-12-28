@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem
@rem SPDX-License-Identifier: Apache-2.0
@rem

@if "%DEBUG%"=="" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
@rem This is normally unused
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

@rem Resolve any "." and ".." in APP_HOME to make it shorter.
for %%i in ("%APP_HOME%") do set APP_HOME=%%~fi

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Select the explicit installed JDKs before starting Gradle.
if not defined BOOKEXPORT_BUILD_JAVA_HOME (
    echo ERROR: Set BOOKEXPORT_BUILD_JAVA_HOME to an installed Oracle JDK 25. 1>&2
    goto fail
)
if not defined BOOKEXPORT_TEST_JAVA_HOME (
    echo ERROR: Set BOOKEXPORT_TEST_JAVA_HOME to an installed Oracle JDK 27. 1>&2
    goto fail
)
if exist "%APP_HOME%\gradle\gradle-daemon-jvm.properties" (
    echo ERROR: Remove the local Gradle daemon JVM criteria file so Oracle JDK 25 can be selected. 1>&2
    goto fail
)
call :bookexportCheckJdk "%BOOKEXPORT_BUILD_JAVA_HOME%" 25
if errorlevel 1 goto fail
call :bookexportCheckJdk "%BOOKEXPORT_TEST_JAVA_HOME%" 27
if errorlevel 1 goto fail
set "JAVA_HOME=%BOOKEXPORT_BUILD_JAVA_HOME%"

set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%/bin/java.exe

if exist "%JAVA_EXE%" goto execute

echo. 1>&2
echo ERROR: BOOKEXPORT_BUILD_JAVA_HOME does not point to a Java installation: %JAVA_HOME% 1>&2

goto fail

:execute
@rem Setup the command line



@rem Execute Gradle
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -jar "%APP_HOME%\gradle\wrapper\gradle-wrapper.jar" ^
    "-Dorg.gradle.java.home=%JAVA_HOME%" ^
    "-Dorg.gradle.java.installations.fromEnv=BOOKEXPORT_BUILD_JAVA_HOME,BOOKEXPORT_TEST_JAVA_HOME" ^
    "-Dorg.gradle.java.installations.paths=" ^
    "-Dorg.gradle.java.installations.auto-detect=false" ^
    "-Dorg.gradle.java.installations.auto-download=false" %*
goto end

:bookexportCheckJdk
if not exist "%~1\bin\javac.exe" goto bookexportJdkError
"%~1\bin\java.exe" -XshowSettings:properties -version 2>&1 | findstr /R /C:"java\.specification\.version = %~2$" >nul
if errorlevel 1 goto bookexportJdkError
"%~1\bin\java.exe" -XshowSettings:properties -version 2>&1 | findstr /R /C:"java\.vendor = Oracle Corporation$" >nul
if errorlevel 1 goto bookexportJdkError
exit /b 0

:bookexportJdkError
echo ERROR: BookExport requires an installed Oracle JDK %~2 at "%~1". 1>&2
exit /b 1

:end
@rem End local scope for the variables with windows NT shell
if %ERRORLEVEL% equ 0 goto mainEnd

:fail
rem Set variable GRADLE_EXIT_CONSOLE if you need the _script_ return code instead of
rem the _cmd.exe /c_ return code!
set EXIT_CODE=%ERRORLEVEL%
if %EXIT_CODE% equ 0 set EXIT_CODE=1
if not ""=="%GRADLE_EXIT_CONSOLE%" exit %EXIT_CODE%
exit /b %EXIT_CODE%

:mainEnd
if "%OS%"=="Windows_NT" endlocal

:omega

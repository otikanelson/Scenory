@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Scenory update
rem Working from this folder keeps the xcopy commands below free of long paths.
pushd "%~dp0"

echo.
echo  Scenory update
echo  --------------
echo.

if not exist "files\pom.xml" (
    echo  Please extract the whole zip first, then run this file from the extracted folder.
    goto stop
)

set "PROJECT=%~1"
if defined PROJECT goto check

rem Look in the likely places: around this folder, then where the project was last seen.
for %%P in ("%~dp0.." "%~dp0..\.." "%~dp0Scenory" "%~dp0..\Scenory") do if not defined PROJECT if exist "%%~fP\src\main\java\com\example\scenory" if exist "%%~fP\pom.xml" set "PROJECT=%%~fP"
if not defined PROJECT if exist "D:\Projects\Personal-Portfolio\images\projects\Scenory\pom.xml" set "PROJECT=D:\Projects\Personal-Portfolio\images\projects\Scenory"
if not defined PROJECT goto ask

echo  Found your project here:
echo      %PROJECT%
echo.
echo  Press Enter to update it. For a different folder, drag that folder here first.
echo.
set "ANSWER="
set /p "ANSWER= > "
if defined ANSWER set PROJECT=%ANSWER%
goto check

:ask
echo  Drag your Scenory project folder onto this window and press Enter.
echo  It is the folder that contains pom.xml.
echo.
set /p "PROJECT= > "
if not defined PROJECT goto notfound

:check
set PROJECT=%PROJECT:"=%
if "%PROJECT:~-1%"=="\" set "PROJECT=%PROJECT:~0,-1%"
if not exist "%PROJECT%\pom.xml" goto notfound
if not exist "%PROJECT%\src\main\java\com\example\scenory" goto notfound

set "BACKUP=%PROJECT%-backup"
set NUMBER=1
:findname
if not exist "%BACKUP%" goto backup
set /a NUMBER+=1
set "BACKUP=%PROJECT%-backup-%NUMBER%"
goto findname

:backup
echo.
echo  1 of 3  Copying your project as it is now to:
echo          %BACKUP%
xcopy "%PROJECT%" "%BACKUP%" /E /I /H /Y /Q /EXCLUDE:not-in-backup.txt >nul
if errorlevel 1 (
    echo.
    echo  The backup could not be made, so nothing was changed.
    echo  Close programs that are using the project and try again.
    goto stop
)
if not exist "%BACKUP%\pom.xml" (
    echo.
    echo  The backup could not be made, so nothing was changed.
    goto stop
)

echo  2 of 3  Adding the new files
xcopy "files" "%PROJECT%" /E /I /H /R /Y /Q >nul
if errorlevel 1 (
    echo.
    echo  Some files could not be replaced. Close programs that are using the project and run this again.
    goto stop
)

echo  3 of 3  Deleting the old files
for /f "usebackq delims=" %%F in ("files-to-delete.txt") do if exist "%PROJECT%\%%F" del /f /q "%PROJECT%\%%F"
for /f "usebackq delims=" %%D in ("folders-to-delete.txt") do if exist "%PROJECT%\%%D" rd "%PROJECT%\%%D" 2>nul

set LEFT=0
for /f "usebackq delims=" %%F in ("files-to-delete.txt") do if exist "%PROJECT%\%%F" call :notdeleted "%%F"
echo.
if "%LEFT%"=="1" (
    echo  Almost done. Delete the files listed above yourself.
) else (
    echo  Done. Scenory is updated.
)
echo.
echo  Close Scenory if it is still open. Then start it from the project folder:
echo      .\mvnw.cmd clean javafx:run
goto stop

:notfound
echo.
echo  That isn't the Scenory project folder. Look for the one that contains pom.xml and src.

:stop
popd
echo.
pause
exit /b

:notdeleted
echo          Could not delete %~1
set LEFT=1
exit /b

@echo off
setlocal
cd /d "%~dp0"
title AH Flipper - automatic GitHub build

rem ---- settings ----
set REPO=ahflip
set VISIBILITY=--private

echo.
echo ===== 1/6 Checking Git =====
where git >nul 2>&1
if errorlevel 1 (
  echo Git not found. Installing with winget...
  winget install --id Git.Git -e --silent --accept-package-agreements --accept-source-agreements
  echo.
  echo Git installed. CLOSE this window and run this file again.
  pause
  exit /b 0
)

echo ===== 2/6 Checking GitHub CLI =====
where gh >nul 2>&1
if errorlevel 1 (
  echo GitHub CLI not found. Installing with winget...
  winget install --id GitHub.cli -e --silent --accept-package-agreements --accept-source-agreements
  echo.
  echo GitHub CLI installed. CLOSE this window and run this file again.
  pause
  exit /b 0
)

echo ===== 3/6 GitHub login =====
gh auth status >nul 2>&1
if errorlevel 1 (
  echo A browser window will open. Log in to your GitHub account and paste the code shown here.
  gh auth login -h github.com -p https -w -s workflow
  if errorlevel 1 goto :fail
) else (
  gh auth status 2>&1 | findstr /i "workflow" >nul
  if errorlevel 1 gh auth refresh -h github.com -s workflow
)
gh auth setup-git >nul 2>&1

set GHUSER=
for /f "delims=" %%i in ('gh api user --jq .login') do set GHUSER=%%i
if "%GHUSER%"=="" goto :fail
echo Logged in as %GHUSER%

echo ===== 4/6 Uploading source to GitHub =====
if not exist .git git init -b main
git config user.name >nul 2>&1 || git config --local user.name "%GHUSER%"
git config user.email >nul 2>&1 || git config --local user.email "%GHUSER%@users.noreply.github.com"
git add -A
git commit -m "Update AH Flipper" >nul 2>&1
git branch -M main

git remote get-url origin >nul 2>&1
if errorlevel 1 (
  gh repo view %GHUSER%/%REPO% >nul 2>&1
  if errorlevel 1 (
    gh repo create %REPO% %VISIBILITY% --source=. --remote=origin
    if errorlevel 1 goto :fail
  ) else (
    git remote add origin https://github.com/%GHUSER%/%REPO%.git
  )
)
git push -u origin main
if errorlevel 1 (
  echo GitHub has older files from a previous upload. Overwriting them with this folder...
  git push -u origin main --force
  if errorlevel 1 goto :fail
)

echo ===== 5/6 Building on GitHub =====
set OLDID=none
for /f "delims=" %%i in ('gh run list --workflow=build.yml --limit 1 --json databaseId --jq ".[0].databaseId" 2^>nul') do set OLDID=%%i

set TRIES=0
:dispatch
gh workflow run build.yml --ref main >nul 2>&1
if not errorlevel 1 goto :dispatched
set /a TRIES+=1
if %TRIES% GEQ 8 goto :fail
timeout /t 5 /nobreak >nul
goto :dispatch

:dispatched
set WAITS=0
:getrun
set RUNID=
for /f "delims=" %%i in ('gh run list --workflow=build.yml --limit 1 --json databaseId --jq ".[0].databaseId" 2^>nul') do set RUNID=%%i
if not "%RUNID%"=="" if not "%RUNID%"=="%OLDID%" goto :gotrun
set /a WAITS+=1
if %WAITS% GEQ 20 goto :fail
timeout /t 4 /nobreak >nul
goto :getrun

:gotrun
echo Build run %RUNID% started. Watching it, this takes a few minutes...
gh run watch %RUNID% --exit-status --interval 5
if errorlevel 1 goto :buildfailed

echo ===== 6/6 Downloading the finished mod =====
if exist output rmdir /s /q output
gh run download %RUNID% -n ahflip-jar -D output
if errorlevel 1 goto :fail
echo.
echo DONE. Your mod jar is in the "output" folder. Copy it into .minecraft\mods
start "" explorer "%~dp0output"
pause
exit /b 0

:buildfailed
gh run view %RUNID% --log-failed > build-error.txt 2>&1
echo.
echo BUILD FAILED. The error log was saved to build-error.txt
echo Send that file to Claude and it will be fixed.
start "" notepad build-error.txt
pause
exit /b 1

:fail
echo.
echo Something went wrong. Read the messages above, then run this file again.
pause
exit /b 1

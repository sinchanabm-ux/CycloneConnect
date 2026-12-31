@echo off
setlocal
cd /d "%~dp0"
if "%FIREBASE_PROJECT_ID%"=="" set /p FIREBASE_PROJECT_ID=Enter Firebase Project ID [cycloneconnect-10b07]: 
if "%FIREBASE_PROJECT_ID%"=="" set "FIREBASE_PROJECT_ID=cycloneconnect-10b07"
if "%ADMIN_UIDS%"=="" set /p ADMIN_UIDS=Enter admin Firebase UID(s), comma-separated: 
if "%ADMIN_UIDS%"=="" echo At least one admin Firebase UID is required.& pause & exit /b 1
if not exist ".venv\Scripts\python.exe" py -3 -m venv .venv
call .venv\Scripts\activate.bat
python -m pip install --upgrade pip
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
pause

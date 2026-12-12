@echo off
REM Starts the local Firebase emulators (Auth + Firestore) for debug builds.
REM Data (test accounts, sample notices/events) is saved to .\emulator-data when you press Ctrl+C.
REM Emulator UI: http://127.0.0.1:4000
cd /d "%~dp0"
set IMPORT=
if exist emulator-data\firebase-export-metadata.json set IMPORT=--import=./emulator-data
npx --yes firebase-tools@15.39.0 emulators:start --only auth,firestore --project demo-campusconnect %IMPORT% --export-on-exit=./emulator-data

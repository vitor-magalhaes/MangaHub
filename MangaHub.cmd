@echo off
rem Abre o MangaHub; o backend e o Suwayomi ligam e desligam com ele
cd /d "%~dp0frontend"
call npm start
if errorlevel 1 pause

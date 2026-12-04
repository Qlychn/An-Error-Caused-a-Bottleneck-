@echo off
cd /d "%~dp0"

echo Compiling...
call mvn -q -o compile || (
    echo Compile failed. Trying online...
    call mvn -q compile
)

echo Running game...
call mvn exec:java "-Dexec.mainClass=Main"

pause

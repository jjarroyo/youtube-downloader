@echo off
REM ==================================================
REM Configura aqui la ruta de tu JavaFX SDK
REM Ejemplo: set JAVAFX_PATH=E:\Java\javafx-sdk-24.0.1\lib
REM === PEGA LA RUTA DE TU JAVAFX AQUI ABAJO ===
set JAVAFX_PATH=E:\Java\javafx-sdk-24.0.1\lib
REM ==================================================

set LIB_PATH=lib\*

if not exist bin mkdir bin

echo Compilando...
dir /s /b src\main\java\*.java > sources.txt
javac --module-path "%JAVAFX_PATH%" --add-modules javafx.controls,javafx.fxml -cp "%LIB_PATH%" -d bin @sources.txt
if %ERRORLEVEL% NEQ 0 (
    echo Fallo la compilacion
    del sources.txt
    pause
    exit /b %ERRORLEVEL%
)
del sources.txt

echo Ejecutando...
java -Dlog4j2.statusLoggerLevel=OFF --module-path "%JAVAFX_PATH%" --add-modules javafx.controls,javafx.fxml -cp "bin;src\main\resources;%LIB_PATH%" com.youtubedownloader.App
pause

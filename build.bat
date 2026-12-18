@echo off
chcp 65001 >nul
rem ============================================================
rem  Сборка zEconomy в jar
rem  Требуется JDK 17+ и Maven в PATH (https://maven.apache.org)
rem ============================================================
cd /d "%~dp0"

where mvn >nul 2>nul
if errorlevel 1 (
    echo [ОШИБКА] Maven не найден. Установите его и добавьте в PATH,
    echo или укажите путь вручную, например:
    echo   set PATH=%%PATH%%;C:\Program Files\apache-maven\bin
    pause
    exit /b 1
)

where java >nul 2>nul
if errorlevel 1 (
    echo [ОШИБКА] Java не найдена. Установите JDK 17+ и добавьте в PATH.
    pause
    exit /b 1
)

echo Сборка...
call mvn -q clean package
if errorlevel 1 (
    echo [ОШИБКА] Сборка не удалась - смотрите сообщения выше.
    pause
    exit /b 1
)

rem Готовый jar - в корень проекта
copy /y target\zEconomy-*.jar . >nul
rem Артефакт shade-плагина, в репозитории не нужен
del /q dependency-reduced-pom.xml 2>nul

echo.
echo Готово! Jar лежит в корне проекта:
dir /b zEconomy-*.jar
echo.
pause

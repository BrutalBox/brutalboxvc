@echo off
chcp 65001 >nul
echo ============================================================
echo CraftSerwer 26.4 - Budowanie pluginow do plikow .JAR
echo ============================================================
echo.
where mvn >nul 2>nul
if %errorlevel% neq 0 (
  echo [BLAD] Nie znaleziono programu Maven (mvn)!
  echo Zainstaluj Java 21 (JDK) i Apache Maven, a potem uruchom ten plik ponownie.
  pause
  exit /b 1
)

if not exist GOTOWE-DO-WGRANIA-JAR mkdir GOTOWE-DO-WGRANIA-JAR

echo [1/2] Budowanie CraftSkrzynie-1.0.0.jar ...
pushd CraftSkrzynie
call mvn -q package
popd
if exist CraftSkrzynie\target\CraftSkrzynie-1.0.0.jar copy /y CraftSkrzynie\target\CraftSkrzynie-1.0.0.jar GOTOWE-DO-WGRANIA-JAR\ >nul

echo [2/2] Budowanie CraftUstawienia-1.0.0.jar ...
pushd CraftUstawienia
call mvn -q package
popd
if exist CraftUstawienia\target\CraftUstawienia-1.0.0.jar copy /y CraftUstawienia\target\CraftUstawienia-1.0.0.jar GOTOWE-DO-WGRANIA-JAR\ >nul

echo.
echo GOTOWE! W folderze GOTOWE-DO-WGRANIA-JAR czekaja pliki .jar!
echo Wgraj same pliki .jar do folderu plugins/ na swoim serwerze Minecraft 26.4.
pause

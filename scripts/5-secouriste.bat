@echo off
REM ==================================================================
REM  Netnafess - Secouriste
REM  Prérequis : jar construit avec Maven (IntelliJ > Maven > Lifecycle > package)
REM ==================================================================
chcp 65001 >nul
cd /d "%~dp0.."
if not exist target\netnafess-jar-with-dependencies.jar (
  echo Construisez d'abord le projet : Maven ^> Lifecycle ^> package
  pause
  exit /b 1
)
title Netnafess - Secouriste
java -Dfile.encoding=UTF-8 -cp target\netnafess-jar-with-dependencies.jar com.netnafess.secours.AppSecouriste
pause

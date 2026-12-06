@echo off
REM ==================================================================
REM  Service de nommage CORBA (orbd, fourni avec le JDK 8) sur le port 1050
REM  Laisser cette fenêtre ouverte.
REM ==================================================================
cd /d "%~dp0.."
title Annuaire CORBA (orbd 1050)
echo Service de nommage CORBA sur le port 1050 - laissez cette fenetre ouverte
orbd -ORBInitialPort 1050 -ORBInitialHost localhost
pause

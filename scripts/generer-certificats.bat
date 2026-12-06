@echo off
REM ==================================================================
REM  Génère les certificats SSL du chat (outil keytool du JDK 8)
REM   certs\serveur.jks : keystore du serveur (certificat + clé privée)
REM   certs\client.jks  : truststore des clients (certificat de confiance)
REM ==================================================================
chcp 65001 >nul
cd /d "%~dp0.."
if not exist certs mkdir certs
del /q certs\serveur.jks certs\client.jks certs\serveur.cer 2>nul

keytool -genkeypair -alias netnafess -keyalg RSA -keysize 2048 -validity 365 -storetype JKS ^
  -keystore certs\serveur.jks -storepass netnafess123 -keypass netnafess123 ^
  -dname "CN=localhost, OU=Netnafess, O=FSS, L=Sfax, C=TN"
keytool -exportcert -alias netnafess -keystore certs\serveur.jks -storepass netnafess123 -file certs\serveur.cer
keytool -importcert -noprompt -alias netnafess -file certs\serveur.cer -storetype JKS ^
  -keystore certs\client.jks -storepass netnafess123

echo.
echo Certificats crees dans le dossier certs\
pause

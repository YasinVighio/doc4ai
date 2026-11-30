@echo off
rem Edit the values below, then run this script.
set "JAVA_HOME=C:\path\to\jdk"

set "DB_VENDOR=postgres"
set "DB_URL=localhost:5432"
set "DB_NAME=doc4ai"
set "DB_USER=change_me"
set "DB_PWD=change_me"

"%JAVA_HOME%\bin\java" -jar doc4ai-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod

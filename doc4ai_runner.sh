#!/usr/bin/env bash
# Edit the values below, then run this script.
export JAVA_HOME=/path/to/jdk

export DB_VENDOR=postgres      # postgres or mysql
export DB_URL=localhost:5432   # server host:port
export DB_NAME=doc4ai
export DB_USER=change_me
export DB_PWD=change_me

"$JAVA_HOME/bin/java" -jar doc4ai-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod

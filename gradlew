#!/usr/bin/env sh

# Copyright 2015 the original author or authors.
# Licensed under the Apache License, Version 2.0

APP_HOME=$(
    pwd -P
) || exit
APP_NAME="Gradle"
APP_BASE_NAME=${0##*/}

DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

EXECUTABLE="$APP_HOME/gradlew"
if [ ! -x "$EXECUTABLE" ]; then
    chmod +x "$EXECUTABLE" 2>/dev/null || true
fi

CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar

exec java $DEFAULT_JVM_OPTS \
    "-Dorg.gradle.appname=$APP_BASE_NAME" \
    -classpath "$CLASSPATH" \
    org.gradle.wrapper.GradleWrapperMain \
    "$@"

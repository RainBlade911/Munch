#!/bin/sh
# Gradle wrapper entry point. Restore the original gradle-wrapper.jar from starter repo.
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
if [ ! -f "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" ]; then
  echo "Missing official gradle-wrapper.jar. Copy gradle/wrapper/gradle-wrapper.jar from the original RainBlade911/Munch repository." >&2
  exit 1
fi
exec java -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"

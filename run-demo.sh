#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ -x .tools/amazon-corretto-21.jdk/Contents/Home/bin/java ]; then
  JAVA_HOME="$PWD/.tools/amazon-corretto-21.jdk/Contents/Home"
  export JAVA_HOME
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if [ ! -f target/peoplecore-1.0.0.jar ] || [ "${1:-}" = --build ]; then
  (cd web && npm ci && npm run build)
  if [ -f .tools/build ]; then
    bash .tools/build package
  else
    mvn package
  fi
fi
exec java -jar target/peoplecore-1.0.0.jar --spring.profiles.active=demo --server.address=127.0.0.1 --server.port=8080 '--spring.datasource.url=jdbc:h2:file:./data/demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE'

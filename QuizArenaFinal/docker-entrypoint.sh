#!/bin/sh
# Demarre le serveur QuizArena (broker JMS, TCP/SSL, UDP, RMIRegistry + JNDI).
set -e
HOTE="${PUBLIC_HOST:-localhost}"
exec java -Dquizarena.hote="$HOTE" -Djava.awt.headless=true -cp "app.jar:lib/*" quizarena.server.ServerMain

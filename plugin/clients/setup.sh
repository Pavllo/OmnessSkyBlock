#!/bin/zsh
# Prepares the test tools once: Node packages, the Vault test double and the run folder. Needs Java 21 and Node.
# Not done here on purpose: put Paper 1.21.11 at run/paper.jar and accept the Minecraft EULA yourself in run/eula.txt.
# For the MySQL tests unpack MySQL 8 into ../.tools/mysql/.
cd ${0:A:h}/..; source clients/env.sh; mkdir -p run ../.tools/bots build/vault/classes
cp clients/package.json ../.tools/bots/; (cd ../.tools/bots && npm install --silent)
API=($(find $GRADLE_USER_HOME/caches ../.tools/gradle-home/caches ~/.gradle/caches -name '*.jar' \( -name 'paper-api-1.21.11*' -o -name 'adventure-*' -o -name 'examination-*' -o -name 'annotations-*' -o -name 'bungeecord-chat-*' \) 2>/dev/null | grep -v sources))
$JAVA_HOME/bin/javac -proc:none -nowarn --release 21 -cp ${(j.:.)API} -d build/vault/classes clients/vault/**/*.java && cp clients/vault/plugin.yml build/vault/classes/ && $JAVA_HOME/bin/jar cf build/test-economy.jar -C build/vault/classes .
ls build/test-economy.jar; [ -f run/paper.jar ] || echo 'missing: run/paper.jar'; grep -qs true run/eula.txt || echo 'missing: run/eula.txt'

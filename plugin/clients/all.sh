#!/bin/zsh
# Whole acceptance run on the built JAR: all.sh one|two|three|four|five, each on its own server. perf.js runs alone afterwards.
cd ${0:A:h}/..; source clients/env.sh; export NODE_PATH=$PWD/../.tools/bots/node_modules OSB_MYSQL_PORT=33099
t() { local o=build/final-$1.out; shift; node clients/$1.js ${@:2} > $o 2>&1; print "$o $(grep -E '^[0-9]+/[0-9]+ passed' $o | tail -1)"; }
fresh() { zsh clients/reset.sh $OSB_RUN $OSB_PORT > build/reset-$1.out 2>&1; }
case $1 in
 one) export OSB_RUN=run OSB_PORT=25599
  fresh 1; t a a; python3 clients/server.py stop; python3 clients/server.py start; t a2 a2
  fresh 1; t f f gui,tool,skin,admin; fresh 1; t f-switch f switch ;;
 two) export OSB_RUN=run/two OSB_PORT=25600
  fresh 2; t b b; fresh 2; t c c
  fresh 2; python3 clients/server.py stop; cp build/test-economy.jar $OSB_RUN/plugins/; perl -pi -e 's/vault-bridge: false/vault-bridge: true/' $OSB_RUN/plugins/OmnessSkyBlock/config.yml; python3 clients/server.py start; t v v
  rm -f $OSB_RUN/plugins/test-economy.jar; fresh 2; t rec rec ;;
 three) export OSB_RUN=run/three OSB_PORT=25601
  fresh 3; t o o; fresh 3; t g g
  fresh 3; perl -pi -e 's/managed-regrow-seconds: [0-9]*/managed-regrow-seconds: 20/' $OSB_RUN/plugins/OmnessSkyBlock/config.yml; print 'osb reload' > $OSB_RUN/in.fifo; sleep 2; t d d
  fresh 3; t e e ;;
 four) export OSB_RUN=run/four OSB_PORT=25602
  # OSB_OLD_JAR: an older plugin for the update test. OSB_VAULT: folder with Vault.jar and EssentialsX.jar from their official releases.
  export OSB_OLD_JAR=${OSB_OLD_JAR:-$PWD/build/old-1.jar}; V=${OSB_VAULT:-$PWD/../.tools/vault-real}
  fresh 4; t h h; fresh 4; t k k; fresh 4; t s s; fresh 4; t q q
  if [ -f $V/Vault.jar ]; then fresh 4; python3 clients/server.py stop; cp $V/Vault.jar $V/EssentialsX.jar $OSB_RUN/plugins/; perl -pi -e 's/vault-bridge: false/vault-bridge: true/' $OSB_RUN/plugins/OmnessSkyBlock/config.yml; python3 clients/server.py start; t r r; python3 clients/server.py stop; rm -rf $OSB_RUN/plugins/Vault* $OSB_RUN/plugins/Essentials*; else print "r skipped, no Vault"; fi ;;
 five) export OSB_RUN=run/five OSB_PORT=25603 OSB_DB=osb_play OMNESS_DB_USER=root OMNESS_DB_PASSWORD= # the game on MySQL. Not at the same time as o and g, they switch MySQL off
  fresh 5; t mysql-a a; python3 clients/server.py stop; python3 clients/server.py start; t mysql-a2 a2
  fresh 5; t mysql-b b; fresh 5; t mysql-c c; fresh 5; t mysql-rec rec; fresh 5; t mysql-q q; fresh 5; t mysql-e e; fresh 5; t mysql-f f gui,tool,skin,admin ;;
esac
print "chain $1 done"

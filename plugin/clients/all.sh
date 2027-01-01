#!/bin/zsh
# Whole acceptance run on the built JAR: all.sh one|two|three|four, each on its own server. perf.js runs alone afterwards.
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
  fresh 3; perl -pi -e 's/managed-regrow-seconds: [0-9]*/managed-regrow-seconds: 20/' $OSB_RUN/plugins/OmnessSkyBlock/config.yml; print 'osb reload' > $OSB_RUN/in.fifo; sleep 2; t d d
  ;;
 four) export OSB_RUN=run/four OSB_PORT=25602
  fresh 4; t g g; fresh 4; t e e ;;
esac
print "chain $1 done"

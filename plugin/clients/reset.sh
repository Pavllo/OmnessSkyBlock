#!/bin/zsh
# Fresh test server in its own folder: reset.sh <run folder> <port>. Removes only worlds and data of that folder.
cd ${0:A:h}/..; export OSB_RUN=${1:-run} OSB_PORT=${2:-25599}
[ -f $OSB_RUN/server.pid ] && kill -0 $(cat $OSB_RUN/server.pid) 2>/dev/null && python3 clients/server.py stop
mkdir -p $OSB_RUN/plugins; rm -rf $OSB_RUN/omness_* $OSB_RUN/main* $OSB_RUN/plugins/OmnessSkyBlock
if [ $OSB_RUN != run ]; then cp run/eula.txt $OSB_RUN/; for d in cache libraries versions; do [ -d $OSB_RUN/$d ] || cp -Rc run/$d $OSB_RUN/; done; fi
sed "s/^server-port=.*/server-port=$OSB_PORT/" run/server.properties > $OSB_RUN/p.tmp && mv $OSB_RUN/p.tmp $OSB_RUN/server.properties
cp build/libs/OmnessSkyBlock-*.jar $OSB_RUN/plugins/; rm -f $OSB_RUN/plugins/*-thin.jar(N)
python3 clients/server.py start

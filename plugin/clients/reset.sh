#!/bin/zsh
# Fresh test server in its own folder: reset.sh <run folder> <port>. Removes only worlds and data of that folder.
cd ${0:A:h}/..; source clients/env.sh; export OSB_RUN=${1:-run} OSB_PORT=${2:-25599}
python3 clients/server.py stop
mkdir -p $OSB_RUN/plugins; rm -rf $OSB_RUN/omness_*(N) $OSB_RUN/main*(N) $OSB_RUN/plugins/OmnessSkyBlock
if [ $OSB_RUN != run ]; then cp run/eula.txt $OSB_RUN/; for d in cache libraries versions; do [ -d $OSB_RUN/$d ] || cp -Rc run/$d $OSB_RUN/ 2>/dev/null || cp -R run/$d $OSB_RUN/; done; fi
sed "s/^server-port=.*/server-port=$OSB_PORT/" clients/server.properties > $OSB_RUN/p.tmp && mv $OSB_RUN/p.tmp $OSB_RUN/server.properties
if [ -n "$OSB_DB" ]; then # the same run on the private MySQL, with an empty database of that name
  zsh clients/mysql.sh start; zsh clients/mysql.sh sql "DROP DATABASE IF EXISTS $OSB_DB; CREATE DATABASE $OSB_DB"; mkdir -p $OSB_RUN/plugins/OmnessSkyBlock
  sed -e 's/type: sqlite/type: mysql/' -e 's/host: localhost/host: 127.0.0.1/' -e 's/port: 3306/port: 33099/' -e "s/database: omness$/database: $OSB_DB/" -e 's/tls: true/tls: false/' src/main/resources/config.yml > $OSB_RUN/plugins/OmnessSkyBlock/config.yml
fi
cp build/libs/OmnessSkyBlock-*.jar $OSB_RUN/plugins/; rm -f $OSB_RUN/plugins/*-thin.jar(N)
python3 clients/server.py start

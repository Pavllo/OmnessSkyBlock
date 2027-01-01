#!/bin/zsh
# Private MySQL 8 for tests: start | stop | kill | sql <statements>. Reachable only on 127.0.0.1:33099, data under .tools/mysql-data.
H=${0:A:h}/../../.tools; M=($H/mysql/mysql-8*(/)); M=$M[1]; D=$H/mysql-data; S=/tmp/osb-mysql.sock
[ $UID = 0 ] && ROOT=--user=root
case $1 in
 start) $M/bin/mysqladmin --no-defaults -uroot -S $S ping >/dev/null 2>&1 && echo up && exit
   [ -d $D ] || $M/bin/mysqld --no-defaults ${ROOT} --initialize-insecure --datadir=$D --basedir=$M 2>$H/mysql-init.log
   nohup $M/bin/mysqld --no-defaults ${ROOT} --datadir=$D --basedir=$M --bind-address=127.0.0.1 --port=33099 --socket=$S --pid-file=$H/mysql.pid --mysqlx=OFF --innodb-flush-log-at-trx-commit=1 >$H/mysql.log 2>&1 &
   for i in {1..60}; do $M/bin/mysqladmin --no-defaults -uroot -S $S ping >/dev/null 2>&1 && echo up && exit; sleep .5; done; tail -5 $H/mysql.log;;
 stop) $M/bin/mysqladmin --no-defaults -uroot -S $S shutdown;;
 kill) kill -9 $(<$H/mysql.pid);;
 sql) $M/bin/mysql --no-defaults -uroot -S $S -N -e $2;;
esac

# Sourced by the test scripts. ../.tools/env.sh may set JAVA_HOME and GRADLE_USER_HOME for a private toolchain.
[ -f ../.tools/env.sh ] && source ../.tools/env.sh
[ -n "$JAVA_HOME" ] || export JAVA_HOME=$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.home = //p')

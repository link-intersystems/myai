#!/bin/sh
set -eu

# Writable, isolated IDE state, including when run as the host's numeric UID.
state=$(mktemp -d /tmp/idea-formatter.XXXXXX)
export IDEA_PROPERTIES="$state/idea.properties"
cat > "$IDEA_PROPERTIES" <<EOF
idea.config.path=$state/config
idea.system.path=$state/system
idea.plugins.path=/opt/idea/plugins
idea.log.path=$state/log
EOF

# Explicit arguments are passed through to IDEA's formatter.
if [ "$#" -eq 0 ]; then
    if [ -f /project/.idea/codeStyles/Project.xml ]; then
        set -- -r -s /project/.idea/codeStyles/Project.xml /project
    else
        set -- -r -allowDefaults /project
    fi
fi

exec /opt/idea/bin/format.sh "$@"

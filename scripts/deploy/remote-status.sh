#!/usr/bin/env bash
set -euo pipefail

log=/tmp/miniprogram-xzq1.log

if pgrep -f '[j]ava.*miniprogram-1.0.0-SNAPSHOT.jar' >/dev/null; then echo PROCESS_RUNNING; else echo PROCESS_STOPPED; fi
if ss -ltn | grep -q ':8090'; then echo PORT_LISTENING; else echo PORT_NOT_LISTENING; fi
if grep -q 'Started.*Application' "$log"; then echo LOG_STARTED; fi
if grep -q 'APPLICATION FAILED TO START' "$log"; then echo LOG_APPLICATION_START_FAILED; fi
if grep -q 'BeanCreationException\|Error creating bean' "$log"; then echo CATEGORY_BEAN; fi
if grep -q 'ClassNotFound\|NoClassDefFound\|NoSuchMethod' "$log"; then echo CATEGORY_CLASS; fi
if grep -q 'Unknown column\|Table.*doesn.t exist\|SQLSyntaxError' "$log"; then echo CATEGORY_DATABASE_SCHEMA; fi
if grep -q 'Failed to configure a DataSource\|Could not resolve placeholder' "$log"; then echo CATEGORY_CONFIGURATION; fi
if grep -q 'Access denied for user' "$log"; then echo CATEGORY_DATABASE_AUTH; fi
if grep -q 'Address already in use' "$log"; then echo CATEGORY_PORT_CONFLICT; fi
if grep -q 'Exception' "$log"; then echo HAS_EXCEPTION; fi

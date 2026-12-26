#!/bin/sh
cd "$(dirname "$0")" || exit 1
javac -encoding UTF-8 -d out src/lms/*.java || exit 1
java -cp out lms.Main "$@"

#!/bin/sh
# Builds the publishing files from the converted folders and prints the commands that would upload them.
# Dry run unless --really is given. See `tools/publish.sh --help`.
exec python3 -I "$(dirname "$0")/publish.py" "$@"

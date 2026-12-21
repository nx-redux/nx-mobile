#!/bin/sh
# nx-mobile - netplay engine, link, DS link and shared TCP host tests. GPL-3.0-or-later.
# Run through `make -C libretrodroid/src/test/native/netplay test` (it builds out/ first, and names the tests to run).
# Logs and failed-check details go to out/<test>.log, shown only on failure.
if [ $# -eq 0 ]; then
	echo "usage: make -C libretrodroid/src/test/native/netplay test   (run.sh alone builds nothing and has no tests to run)" >&2
	exit 2
fi
cd "$(dirname "$0")"
status=0
for t in "$@"; do
	if ./out/$t 2> out/$t.log; then
		echo "$t: ALL PASS"
	else
		echo "--- out/$t.log"
		cat out/$t.log
		status=1
	fi
done
exit $status

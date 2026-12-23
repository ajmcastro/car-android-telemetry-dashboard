#!/bin/bash
# Looks for what must never be published: VINs, positions, adapter addresses, signing files, credentials, real drives.
# Checks the files git would commit. Run it before each commit; GitHub runs it on every push.
cd "$(dirname "$0")/.." || exit 2
found=0
report() { echo "✘ $1"; echo "$2" | sed 's/^/    /'; found=1; }
files() { git ls-files -z --cached --others --exclude-standard; }

# 17 characters of a VIN with at least 5 digits, except the obviously made-up ones.
hits=$(files | xargs -0 grep -InoE '\b[A-HJ-NPR-Z0-9]{17}\b' /dev/null 2>/dev/null | grep -v TESTCAR \
  | awk -F: '{ v = $3; if (gsub(/[0-9]/, "", v) >= 5 && $3 ~ /[A-Z]/) print $1 ":" $2 }')
[ -n "$hits" ] && report "looks like a VIN" "$hits"

# The raw answer that carries a VIN. Tests may hold made-up ones.
hits=$(files | grep -zv '/src/test/' | xargs -0 grep -InoE '49 ?02 ?01( ?[0-9A-F]{2}){6,}' /dev/null 2>/dev/null | cut -d: -f1,2)
[ -n "$hits" ] && report "raw answer with a VIN" "$hits"

# Two numbers with 5 or more decimals next to each other are a position.
hits=$(files | grep -zvE '\.svg$|/src/test/' | xargs -0 grep -InoE -- '-?[0-9]{1,3}\.[0-9]{5,}[^0-9A-Za-z]{1,12}-?[0-9]{1,3}\.[0-9]{5,}' /dev/null 2>/dev/null | cut -d: -f1,2)
[ -n "$hits" ] && report "looks like a position" "$hits"

# The address of a real Bluetooth adapter. Made-up ones start with 00:00:00.
hits=$(files | xargs -0 grep -InoE '\b([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\b' /dev/null 2>/dev/null | grep -v ':00:00:00:' | cut -d: -f1,2)
[ -n "$hits" ] && report "looks like a Bluetooth address" "$hits"

hits=$(files | xargs -0 grep -InE 'BEGIN ([A-Z]+ )?PRIVATE KEY|AIza[0-9A-Za-z_-]{35}|(store|key)Password *= *"[^"]+"' /dev/null 2>/dev/null | cut -d: -f1,2)
[ -n "$hits" ] && report "key or password" "$hits"

hits=$(files | tr '\0' '\n' | grep -E '(^|/)(keystore\.properties|local\.properties|google-services\.json|[^/]*service-account[^/]*\.json)$|\.(jks|keystore|p12|gpx|sqlite|db|log)$')
[ -n "$hits" ] && report "file that must stay private" "$hits"

[ $found = 0 ] && echo "✔ no private data found"
exit $found

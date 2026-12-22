#!/usr/bin/env bash
set -euo pipefail
# Sign a Windows PE executable (.exe) using open-source osslsigncode + RFC 3161 timestamp.
# Usage: ./scripts/sign-windows-osslsigncode.sh <input.exe> <output.exe> <cert.p12> <password>
INPUT="${1:?Usage: $0 <input.exe> <output.exe> <cert.p12> <password>}"
OUTPUT="${2:?Missing output path}"
CERT="${3:?Missing PKCS#12 certificate path}"
PASS="${4:?Missing certificate password}"

osslsigncode sign \
  -pkcs12 "$CERT" \
  -pass "$PASS" \
  -n "BoxStream Player" \
  -i "https://boxstream.stream" \
  -t "http://timestamp.digicert.com" \
  -h sha256 \
  -in "$INPUT" \
  -out "$OUTPUT"

osslsigncode verify -in "$OUTPUT" || true

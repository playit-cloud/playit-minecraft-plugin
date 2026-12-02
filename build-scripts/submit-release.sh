#!/usr/bin/env bash
# Registers the version in build.gradle with playit.gg. Agents of an unregistered version cannot be offered
# the right tunnel types. Set PLAYIT_API_KEY to a key with the /release/agent_version scope.
set -euo pipefail
cd "$(dirname "$0")/.."

version=$(sed -n "s/^version = '\([0-9]*\.[0-9]*\.[0-9]*\).*/\1/p" build.gradle)
IFS=. read -r major minor patch <<< "$version"
: "${PLAYIT_API_KEY:?}"

cat << JSON | curl --silent --show-error --config <(echo "header = \"Authorization: Api-Key $PLAYIT_API_KEY\"") \
  --header "Content-Type: application/json" --data-binary @- "https://api.playit.gg/release/agent_version"
{
  "agent_variant_id": "f4e73f52-f35c-4f18-9ab2-3aaa5c4488c1",
  "version_major": $major,
  "version_minor": $minor,
  "version_patch": $patch,
  "proto_version": 2,
  "allow_self_managed": true,
  "release_url": "https://github.com/playit-cloud/playit-minecraft-plugin",
  "schema": $(cat build-scripts/agent-schema.json)
}
JSON
echo

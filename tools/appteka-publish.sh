#!/usr/bin/env bash
# Appteka store publisher for Haqin Pro.
#
#   tools/appteka-publish.sh login  <email> [--code <code>]   # first login creates the account
#   tools/appteka-publish.sh upload <apk> <icon.png>
#   tools/appteka-publish.sh shots  <app_id>
#   tools/appteka-publish.sh meta   <app_id> [scr_id...]
#   tools/appteka-publish.sh status <app_id>
#   tools/appteka-publish.sh delete <app_id>   # only the owner account can delete
#   tools/appteka-publish.sh wait   <app_id> [minutes]
#   tools/appteka-publish.sh publish <apk> <icon.png>   # upload + screenshots + listing + wait
#
# The session cookie lives in $APPTEKA_JAR (default: $XDG_CACHE_HOME/appteka/cookies).
# Listing copy is read from docs/appteka-listing.md, so the repo stays the single source of truth.
set -u

BASE=https://appteka.store
JAR=${APPTEKA_JAR:-${XDG_CACHE_HOME:-$HOME/.cache}/appteka/cookies}
DEVICE_ID=${APPTEKA_DEVICE_ID:-haqin-pro-publisher}
ROOT=$(cd "$(dirname "$0")/.." && pwd)

die() { echo "appteka: $*" >&2; exit 1; }

post() { # post <path> [curl -F/--form-string args...]
  local path=$1; shift
  curl -sS -m 300 -b "$JAR" -c "$JAR" -H "X-Device-ID: $DEVICE_ID" \
       -X POST "$BASE$path" "$@"
}

require_session() {
  [ -f "$JAR" ] || die "no session in $JAR — run: $0 login <email>"
  local code
  code=$(curl -sS -m 30 -b "$JAR" -o /dev/null -w '%{http_code}' \
         "$BASE/api/1/app/meta?app_id=$1")
  [ "$code" = "200" ] || die "session expired (HTTP $code) — run: $0 login <email>"
}

json_field() { # json_field <key> ; reads stdin
  python3 -c 'import json,sys;d=json.load(sys.stdin);d=d.get("result",d);print(eval("d"+sys.argv[1]))' "$1"
}

cmd_login() {
  local email="" code="" request_id pending="$JAR.pending"
  while [ $# -gt 0 ]; do
    case "$1" in
      --code) code=${2:?--code needs a value}; shift 2 ;;
      *) email=$1; shift ;;
    esac
  done
  [ -n "$email" ] || die "usage: login <email> [--code <code>]"
  mkdir -p "$(dirname "$JAR")"
  if [ -z "$code" ]; then
    request_id=$(post /api/auth/request --form-string "email=$email" | json_field '["request_id"]') \
      || die "auth request failed"
    [ -n "$request_id" ] || die "auth request returned no request_id"
    printf '%s\n' "$request_id" > "$pending"
    echo "Verification code sent to $email (valid 5 minutes)."
    if [ -t 0 ]; then
      read -r -p "Code: " code
    else
      echo "Next: $0 login $email --code <code>"
      return 0
    fi
  else
    [ -f "$pending" ] || die "no pending request for a code — run: $0 login $email"
    request_id=$(cat "$pending")
  fi
  post /api/auth/verify --form-string "request_id=$request_id" --form-string "code=$code" \
    > /tmp/appteka-verify.json
  grep -q '"status":200' /tmp/appteka-verify.json \
    || die "code rejected: $(head -c 300 /tmp/appteka-verify.json)"
  rm -f "$pending"
  echo "Session stored in $JAR"
}

cmd_upload() {
  local apk=${1:?usage: upload <apk> <icon.png>} icon=${2:?usage: upload <apk> <icon.png>}
  [ -f "$apk" ] || die "missing APK: $apk"
  [ -f "$icon" ] || die "missing icon: $icon"
  post /api/1/app/upload -F "apk_file=@$apk" -F "icon_file=@$icon;type=image/png" \
    | tee /dev/stderr | json_field '["app_id"]'
}

cmd_meta() {
  local app_id=${1:?usage: meta <app_id> [scr_id...]}
  shift
  require_session "$app_id"
  # /api/1/app/meta replaces every field, so all of them are always sent.
  python3 - "$ROOT" "/tmp/appteka-desc-$$.txt" "/tmp/appteka-whats-$$.txt" <<'PY'
import re, sys
root, desc_path, whats_path = sys.argv[1], sys.argv[2], sys.argv[3]
doc = open(f"{root}/docs/appteka-listing.md", encoding="utf-8").read()
def section(title):
    return re.search(r"## " + re.escape(title) + r"[^\n]*\n(.*?)(?=\n## |\Z)", doc, re.S).group(1)
match = re.search(r"## \u0645\u0627 \u0627\u0644\u062c\u062f\u064a\u062f[^\n]*\n+```\n(.*?)```", doc, re.S)
if not match:
    sys.exit("docs/appteka-listing.md has no whats-new block")
try:
    body = section("\u0627\u0644\u0648\u0635\u0641 \u0627\u0644\u0645\u0646\u0634\u0648\u0631")
except AttributeError:
    body = section("\u0627\u0644\u0648\u0635\u0641 \u0627\u0644\u0643\u0627\u0645\u0644 \u2014 English")
lines = [line.rstrip() for line in body.splitlines()]
desc = "\n".join(line for line in lines if line.strip() and line.strip() != "---").strip()
open(desc_path, "w", encoding="utf-8").write(desc)
open(whats_path, "w", encoding="utf-8").write(" ".join(match.group(1).split()))
PY
  local desc whats
  desc=$(cat "/tmp/appteka-desc-$$.txt")
  whats=$(cat "/tmp/appteka-whats-$$.txt")
  rm -f "/tmp/appteka-desc-$$.txt" "/tmp/appteka-whats-$$.txt"
  # scr_ids ride in the same call: the store replaces the whole listing on every save.
  local ids=() id
  for id in "$@"; do ids+=(--form-string "scr_ids=$id"); done
  post /api/1/app/meta --form-string "app_id=$app_id" \
       --form-string "description=$desc" --form-string "whats_new=$whats" \
       --form-string "category=10" --form-string "origin=own" \
       --form-string "source_url=" "${ids[@]+"${ids[@]}"}" \
    | grep -q '"status":200' || die "meta rejected"
  echo "Listing text updated: description $(printf %s "$desc" | wc -m) chars, whats-new $(printf %s "$whats" | wc -m) chars, $# screenshot ids."
}

cmd_shots() {
  local app_id=${1:?usage: shots <app_id>}
  require_session "$app_id"
  python3 -c 'import PIL' 2>/dev/null || die "Pillow is required to make the JPEGs: pip install pillow"
  local dir=${TMPDIR:-/tmp}/appteka-shots
  rm -rf "$dir" && mkdir -p "$dir"
  local args=() file
  while read -r file; do
    args+=(-F "images=@$file;type=image/jpeg;filename=$(basename "$file")")
  done < <(python3 - "$ROOT" "$dir" <<'PY'
import re, sys
root, out = sys.argv[1], sys.argv[2]
doc = open(f"{root}/docs/appteka-listing.md", encoding="utf-8").read()
order = re.search(r"## ترتيب الصور[^\n]*\n(.*?)(?=\n## )", doc, re.S).group(1)
from PIL import Image
for index, name in enumerate(re.findall(r"`([0-9a-z-]+\.png)`", order), 1):
    target = f"{out}/src{index}.jpg"
    Image.open(f"{root}/docs/screenshots/{name}").convert("RGB").save(target, "JPEG", quality=90, optimize=True)
    print(target)
PY
)
  [ "${#args[@]}" -gt 0 ] || die "no screenshots listed in docs/appteka-listing.md"
  local response ids
  response=$(post /api/1/screenshot/upload "${args[@]}")
  ids=$(printf %s "$response" | python3 -c 'import json, sys
print(" ".join(json.load(sys.stdin)["result"]["scr_ids"]))' 2>/dev/null) \
    || die "unexpected answer: $response"
  [ -n "$ids" ] || die "store accepted the upload but returned no ids: $response"
  echo "Uploaded $(printf %s "$ids" | wc -w) screenshots."
  # shellcheck disable=SC2086 # ids is a deliberate space-separated list
  cmd_meta "$app_id" $ids
}

cmd_publish() {
  local apk=${1:?usage: publish <apk> <icon.png>}
  local icon=${2:?usage: publish <apk> <icon.png>}
  local uploaded id
  [ -f "$JAR" ] || die "no session in $JAR — run: $0 login <email>"
  # Every upload creates a new app id; the listing and screenshots must follow that id, never a
  # previous one, or the new build is left without a description.
  uploaded=$(cmd_upload "$apk" "$icon") || die "upload failed"
  id=$uploaded
  [ -n "$id" ] || die "upload returned no app id"
  echo "app $id"
  # cmd_shots ends by saving the listing with the new screenshot ids, which is the whole listing.
  cmd_shots "$id" || die "screenshots or listing failed"
  cmd_wait "$id"
}

cmd_status() {
  local app_id=${1:?usage: status <app_id>}
  require_session "$app_id"
  curl -sS -m 60 -b "$JAR" "$BASE/api/1/app/info?app_id=$app_id" | python3 -c '
import json, sys
r = json.load(sys.stdin)["result"]
info, meta = r["info"], r["meta"]
state = {0: "live", -2: "in moderation", -3: "re-review after edit"}.get(
    info["file_status"], info["file_status"])
print(" ".join([info["label"], info["ver_name"], "(" + str(info["ver_code"]) + ")", "—", state]))
print("  page    " + str(r.get("url")))
print("  size    " + str(info["size"]))
category = (meta.get("category") or {}).get("id")
print("  listing description {} chars, whats-new {} chars, category {}, screenshots {}".format(
    len(meta.get("description") or ""), len(meta.get("whats_new") or ""),
    category, len(meta.get("screenshots") or [])))
' || die "could not read $app_id"
}

cmd_wait() {
  local app_id=${1:?usage: wait <app_id> [minutes]} minutes=${2:-20} i=0 status
  while [ "$i" -lt "$minutes" ]; do
    # Read the target build's own status: a sibling version being live says nothing about this one.
    status=$(curl -sS -m 60 -b "$JAR" "$BASE/api/1/app/info?app_id=$app_id" \
      | python3 -c 'import json,sys;print(json.load(sys.stdin)["result"]["info"].get("file_status"))' 2>/dev/null)
    case "$status" in
      0) echo "$app_id is live"; return 0 ;;
    esac
    sleep 60; i=$((i + 1))
  done
  echo "$app_id still not live after $minutes minutes (last file_status=$status)" >&2; return 1
}

cmd_delete() {
  local app_id=${1:?usage: delete <app_id>}
  require_session "$app_id"
  post /api/1/app/delete --form-string "app_id=$app_id" | grep -q '"status":200' || die "delete rejected"
  echo "Deleted $app_id."
}

case "${1:-}" in
  delete) shift; cmd_delete "$@" ;;
  login)  shift; cmd_login  "$@" ;;
  upload) shift; cmd_upload "$@" ;;
  shots)  shift; cmd_shots  "$@" ;;
  meta)   shift; cmd_meta   "$@" ;;
  status) shift; cmd_status "$@" ;;
  wait)   shift; cmd_wait   "$@" ;;
  publish) shift; cmd_publish "$@" ;;
  *) sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac

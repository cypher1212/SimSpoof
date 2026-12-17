#!/data/data/com.termux/files/usr/bin/bash
set -e
TOKEN="$1"
[ -z "$TOKEN" ] && { echo "usage: ./push.sh <token>"; exit 1; }
curl -s -H "Authorization: token $TOKEN" https://api.github.com/user/repos \
  -d '{"name":"SimSpoof","private":false,"description":"Per-app SIM spoof LSPosed module"}' >/dev/null || true
cd "$(dirname "$0")"
git init -q
git add -A
git -c user.name=cypher1212 -c user.email=cypher1212@users.noreply.github.com \
  commit -q -m "initial" || true
git branch -M main
git remote remove origin 2>/dev/null || true
git remote add origin "https://cypher1212:$TOKEN@github.com/cypher1212/SimSpoof.git"
git push -u origin main

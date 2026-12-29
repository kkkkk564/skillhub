#!/bin/bash
set -uo pipefail
chown -R skillhub:skillhub /opt/skillhub/static
chmod 755 /opt/skillhub/static
chmod 644 /opt/skillhub/static/version.json /opt/skillhub/static/SkillHub-2.8.0-release.apk
echo '--- static dir ---'
ls -la /opt/skillhub/static
sha256sum /opt/skillhub/static/SkillHub-2.8.0-release.apk
echo '--- version.json over http ---'
curl -sS -m 10 http://127.0.0.1:8080/download/version.json
echo
echo '--- apk over http ---'
curl -sS -m 30 -o /dev/null -w 'apk http=%{http_code} size=%{size_download}\n' http://127.0.0.1:8080/download/SkillHub-2.8.0-release.apk
echo '--- announcements ---'
curl -sS -m 10 -w '\nhttp=%{http_code}\n' 'http://127.0.0.1:8080/api/v1/announcements?page=1&pageSize=1'
echo '--- root ---'
curl -sS -m 10 -o /dev/null -w 'root http=%{http_code}\n' http://127.0.0.1:8080/
echo '--- ssh key install ---'
mkdir -p /root/.ssh
chmod 700 /root/.ssh
if [ -f /root/skillhub_deploy.pub ]; then
  touch /root/.ssh/authorized_keys
  chmod 600 /root/.ssh/authorized_keys
  grep -qxF "$(cat /root/skillhub_deploy.pub)" /root/.ssh/authorized_keys || cat /root/skillhub_deploy.pub >> /root/.ssh/authorized_keys
  echo 'deploy key installed'
fi

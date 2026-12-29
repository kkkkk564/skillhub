#!/bin/bash
set -euo pipefail
timedatectl set-timezone Asia/Shanghai || true
# 2G swap for safety
if ! swapon --show | grep -q '/swapfile'; then
  if [ ! -f /swapfile ]; then
    fallocate -l 2G /swapfile || dd if=/dev/zero of=/swapfile bs=1M count=2048
  fi
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  grep -q '/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi
dnf install -y java-17-openjdk-headless mysql-server
echo '--- versions ---'
/usr/bin/java -version 2>&1
mysqld --version
free -m

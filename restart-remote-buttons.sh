#!/usr/bin/env bash
# Restarts Key Mapper's Expert Mode on the TV after it restarted (power cut, update), so the remapped buttons work again.
# Started by restart-remote-buttons.bat (double-click).
cd "$(dirname "$0")"
echo "جاري تشغيل أزرار الريموت على التلفزيون..."
if optimize/venv/bin/python -I optimize/tv.py 'sh /data/user_de/0/io.github.sds100.keymapper/start.sh' 2>/dev/null | grep -q 'exit with 0'; then
  echo "تم: الأزرار رجعت تشتغل."
else
  echo "ما زبط: تأكد إن التلفزيون شغّال وعلى نفس الواي فاي، وجرّب مرة ثانية."
fi

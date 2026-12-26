#!/usr/bin/env bash
# Changes the link (and, if wanted, the name on the home screen) of the «المشاهدة» app; TV+ double press opens the same app.
# Started by set-link.bat (double-click).
cd "$(dirname "$0")"
T="optimize/venv/bin/python -I optimize/tv.py"
echo "الرابط الحالي: $($T 'cat /data/local/tmp/my-link.txt' 2>/dev/null | head -1)"
echo
read -r -p "الصق الرابط الجديد واضغط Enter: " url
# keep only the link itself: drops invisible marks, quotes or words pasted around it
url=$(printf '%s' "$url" | tr -d '\r' | grep -oE 'https?://[^[:space:]"'\''<>`]+' | head -1)
case "$url" in
  http://*|https://*) ;;
  *) echo "لازم يبدأ الرابط بـ https:// أو http:// — ما تغيّر شي."; exit 1 ;;
esac
case "$url" in *[\'\"\ \`\$\\]*) echo "الرابط فيه مسافة أو علامات تنصيص — ما تغيّر شي."; exit 1 ;; esac
read -r -p "اسم التطبيق على الشاشة (Enter = يبقى زي ما هو، - = المشاهدة): " name
name=$(printf '%s' "$name" | tr -d "\r'\"\`\$\\\\" | sed 's/^ *//; s/ *$//')

tmp=$(mktemp); printf '%s\n' "$url" > "$tmp"
$T --push-b64 "$tmp" /data/local/tmp/my-link.txt > /dev/null 2>&1; rm -f "$tmp"
if $T "am broadcast -n sa.mylink.watch/.SetLink -a sa.mylink.watch.SET --es url '$url'" 2>/dev/null | grep -q 'data="ok'; then
  echo "تم: «المشاهدة» وزر TV+ مرتين صاروا يفتحون $url"
else
  echo "ما زبط: تأكد إن التلفزيون شغّال وعلى نفس الواي فاي، وجرّب مرة ثانية."; exit 1
fi
if [ "$name" = "-" ]; then
  optimize/dock.sh name sa.mylink.watch '' > /dev/null && echo "تم: الاسم رجع «المشاهدة»"
elif [ -n "$name" ]; then
  optimize/dock.sh name sa.mylink.watch "$name" > /dev/null && echo "تم: اسم التطبيق صار «$name»"
fi

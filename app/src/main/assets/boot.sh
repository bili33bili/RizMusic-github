# Dijalankan aplikasi RizMusic lewat: bash -c "<isi file ini>" rizmusic-boot <rizmusic.sh base64> <perintah...>
# Memasang rizmusic.sh terbaru dari aplikasi, lalu menjalankan perintah yang diminta.
P="${PREFIX:-/data/data/com.termux/files/usr}"
D="$HOME/.rizmusic/original"
mkdir -p "$D" || exit 1
chmod u+w "$D/rizmusic.sh" 2>/dev/null
printf '%s' "$1" | base64 -d > "$D/rizmusic.sh" || exit 1
shift
bash "$D/rizmusic.sh" __install || exit 1
# "restore" selalu memakai salinan asli, supaya tetap jalan walau script hasil AI rusak
if [ "$1" = "restore" ]; then exec bash "$D/rizmusic.sh" "$@"; fi
exec bash "$P/bin/rizmusic" "$@"

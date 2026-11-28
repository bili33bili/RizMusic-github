#!/data/data/com.termux/files/usr/bin/bash
# ============================================================
#  RizMusic CLI  -  satu-satunya perintah Termux untuk RizMusic
#
#  Dipasang otomatis oleh aplikasi RizMusic (tombol "Install lagu").
#  Tidak perlu menjalankan script lain.
#
#  Perintah:
#    rizmusic download [-a|-v] [-n "Nama"] URL   unduh MP3 + MP4 (nama sama)
#    rizmusic setup                              pasang paket & folder
#    rizmusic log [-e] [-f] [-n JUMLAH] [clear]  lihat log / error
#    rizmusic config show|set|unset ...          API key, base URL, model AI
#    rizmusic repair [--yes]                     AI memperbaiki script ini
#    rizmusic restore                            kembalikan script ke versi asli
#    rizmusic version
#
#  Opsi tambahan (dipakai aplikasi): --job ID  --dir FOLDER
# ============================================================

RIZ_VERSION="1.3.0"

HOME_DIR="${HOME:-/data/data/com.termux/files/home}"
PREFIX_DIR="${PREFIX:-/data/data/com.termux/files/usr}"
CFG_DIR="$HOME_DIR/.rizmusic"
CFG_FILE="$CFG_DIR/config"
LOG_FILE="$CFG_DIR/rizmusic.log"
ORIG_FILE="$CFG_DIR/original/rizmusic.sh"
BACKUP_DIR="$CFG_DIR/backup"
BIN_FILE="$PREFIX_DIR/bin/rizmusic"
SELF="$(readlink -f "$0" 2>/dev/null || echo "$0")"

OUT_ROOT="${RIZMUSIC_DIR:-}"
JOB=""
JOB_DIR=""
FINISHED=0

# ---------------------------------------------------------------- util umum
log() {
    mkdir -p "$CFG_DIR" 2>/dev/null
    printf '%s [%s] %s\n' "$(date '+%F %T')" "$1" "$2" >> "$LOG_FILE" 2>/dev/null
}

# Tulis status pekerjaan untuk dibaca aplikasi: "state|pesan"
status() {
    [ -n "$JOB" ] && [ -n "$JOB_DIR" ] || return 0
    mkdir -p "$JOB_DIR" 2>/dev/null || return 0
    printf '%s|%s\n' "$1" "$2" > "$JOB_DIR/$JOB.status.tmp" 2>/dev/null &&
        mv -f "$JOB_DIR/$JOB.status.tmp" "$JOB_DIR/$JOB.status" 2>/dev/null
    return 0
}

# Salin ekor log ke folder musik agar bisa dibaca aplikasi
sync_log() {
    [ -n "$JOB_DIR" ] || return 0
    mkdir -p "$JOB_DIR" 2>/dev/null || return 0
    tail -n 300 "$LOG_FILE" > "$JOB_DIR/rizmusic.log" 2>/dev/null || true
    return 0
}

trim_log() {
    [ -f "$LOG_FILE" ] || return 0
    if [ "$(wc -c < "$LOG_FILE")" -gt 524288 ]; then
        tail -n 2000 "$LOG_FILE" > "$LOG_FILE.tmp" && mv -f "$LOG_FILE.tmp" "$LOG_FILE"
    fi
}

fail() {
    log ERROR "$1"
    echo "!! $1" >&2
    status error "$1"
    FINISHED=1
    sync_log
    exit 1
}

on_exit() {
    local rc=$?
    if [ $rc -ne 0 ] && [ "$FINISHED" -eq 0 ]; then
        log ERROR "perintah berhenti tiba-tiba (kode $rc)"
        status error "Gagal (kode $rc). Lihat log: rizmusic log"
    fi
    sync_log
}

# ---------------------------------------------------------------- konfigurasi
# Dibaca baris per baris (tanpa mengeksekusi isinya) agar isi file tidak pernah dieksekusi.
get_cfg() {
    [ -f "$CFG_FILE" ] || return 0
    grep -m1 "^$1=" "$CFG_FILE" 2>/dev/null | cut -d= -f2-
}

set_cfg() {
    mkdir -p "$CFG_DIR"
    touch "$CFG_FILE" && chmod 600 "$CFG_FILE"
    grep -v "^$1=" "$CFG_FILE" > "$CFG_FILE.tmp" 2>/dev/null || true
    printf '%s=%s\n' "$1" "$2" >> "$CFG_FILE.tmp"
    mv -f "$CFG_FILE.tmp" "$CFG_FILE" && chmod 600 "$CFG_FILE"
}

unset_cfg() {
    [ -f "$CFG_FILE" ] || return 0
    grep -v "^$1=" "$CFG_FILE" > "$CFG_FILE.tmp" 2>/dev/null || true
    mv -f "$CFG_FILE.tmp" "$CFG_FILE" && chmod 600 "$CFG_FILE"
}

# ====================================================================
# >>> GUARD-BEGIN  (bagian ini TIDAK BOLEH diubah AI; dicocokkan dengan salinan asli)
# ====================================================================

# Kata sandi ini hanya mengaburkan prompt agar tidak terbaca sekilas (bukan rahasia kuat).
prompt_pass() { printf '%s' 'RizMusic::guard::2026'; }

# Prompt sistem AI (terenkripsi AES-256).
prompt_blob() {
    cat <<'RIZ_PROMPT_EOF'
U2FsdGVkX19nRqifoYmyLrFzfToEFUVUyk0D3ZR4zhzp8pFzAwnpJWASjHFfptRm
tAbbKss1drlxvgxd2XLl3CTOcdfayJj62rclQflWfTPQWZJAkx3oTNDVdHmMjdpl
eofGuQGSWZM77lQCMEyy5WJEZQqLR9zJ3GY7/aw0u3WKv4uMfV0x1Wsry3c8tUtb
OrD8VKQ1IdxVioxoFIsj5kNgy0B0jPqmJUcVcM8Z5FtfV2mhPFpkRBAScH1XqmOc
Htjfg3RWmLS07DjLAoEry2gzsqFt8+G2j9W6fKdapPvdGHKJMRclsasUqAS0dK/w
u9pY+CsI0yperUvy4Yk7VTJalQsJ+TGcTCId18kyDv4hcqY+0vlongtVstoyYLlb
jRcpAKGF5U4fYQ5e0jcOFzUfYCv39Opc/mNj6ckPDpBzc8bHId90t1pisNJzGAd8
AmLnI5ELbYvSAc7IzVnuY0qj+X3YMhlyZ/pGQGBI39Zh3H0vLD0L2b51wIfcd/+4
gc1438fAaGKn8Biu205KmHzm+W9Y3hUMRngcBRrcXOaZuPG85r03OEL4wScenfg4
L5LES5sNVh5FXsE28ZRI0GnTJWtU3duzmcVCcRPS97Dk7kqsZylRoPITR7dI6sct
AMcHfCO3ZPf1JsaGezObDayflzlXZxLoyS3trVwTKmv0uURO5cSlXDt9p/kjXyr7
uQz1gKv0xLp8TukZaq2waaO/bAsbelARCZ9T6kxmIfMJE+KJ+afgXHNf1bX5N10Q
1TNF88UexXxuUAFbiiz5scorS5ir9r1GIbJQmCZymmCJ8EToikN2/1P/haiNzGr4
HBE5l1w+l2q70QxuCP38eYULMO4ItodAyeRoSfaj63YtS+6/ucJ7aakq5ZcVxf4Z
MHwAuK8CQzoTwsWHVfER3DKZaQENA5iOVt26miTRViBiWFd3vksN+V8dm7OOizgt
m8QhIA9gaMpobg6o1uWu7NiA8T+1HgAAmQ1RoDJ3140nQgPXZxMB22r7d0aTCehO
LoBS6uvwDEASw0DuKyS1txkM5FGcepeTxkxHSbb9cpIa3ZdZrpaW2UDubmLyf1tB
g9LwD3yiGkw6FwLV3onp5T3tcka2NplWDVfZFtugewuw5Nt+tD3TlmOU9eUjP3Ct
r+yj4lW/oHoDdRYfNUJPgQb5YtSJ+fxrXBMM6bGhomIlkYcNPvOrtC9VbIGK68Ex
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
zuesObd5ktOdmqvoxVL25A==
RIZ_PROMPT_EOF
}

# Host yang boleh muncul sebagai URL di dalam script hasil AI (selain host API yang dikonfigurasi).
guard_hosts() {
    printf '%s\n' api.openai.com api.anthropic.com generativelanguage.googleapis.com github.com pypi.org files.pythonhosted.org localhost 127.0.0.1
    local u host
    for u in "$(get_cfg base)" "$(get_cfg db_url)"; do
        host="${u#*://}"
        host="${host%%/*}"
        host="${host%%:*}"
        [ -n "$host" ] && printf '%s\n' "$host"
    done
}

# Memeriksa script kandidat. Mencetak alasan penolakan dan return 1 bila tidak lolos.
guard_check() {
    local f="$1" size region_new region_old body line reason regex url host ok allowed
    [ -f "$f" ] || { echo "file kandidat tidak ada"; return 1; }
    [ -f "$ORIG_FILE" ] || { echo "salinan asli tidak ditemukan (jalankan setup dari aplikasi)"; return 1; }

    size="$(wc -c < "$f")"
    if [ "$size" -lt 500 ] || [ "$size" -gt 90000 ]; then
        echo "ukuran script tidak wajar ($size byte)"; return 1
    fi
    [ "$(head -n 1 "$f")" = '#!/data/data/com.termux/files/usr/bin/bash' ] || { echo "baris shebang salah"; return 1; }
    bash -n "$f" 2>/dev/null || { echo "sintaks bash tidak valid"; return 1; }

    region_of() { sed -n '/^# >>> GUARD-BEGIN/,/^# <<< GUARD-END/p' "$1"; }
    region_new="$(region_of "$f")"
    region_old="$(region_of "$ORIG_FILE")"
    [ -n "$region_old" ] && [ "$region_new" = "$region_old" ] || { echo "bagian GUARD diubah atau hilang"; return 1; }

    for fn in cmd_repair cmd_restore cmd_download cmd_setup; do
        grep -q "^$fn()" "$f" || { echo "fungsi wajib hilang: $fn"; return 1; }
    done
    grep -q '^RIZ_VERSION=' "$f" || { echo "RIZ_VERSION hilang"; return 1; }

    body="$(sed '/^# >>> GUARD-BEGIN/,/^# <<< GUARD-END/d' "$f")"
    while IFS= read -r line; do
        [ -n "$line" ] || continue
        reason="${line%%::*}"
        regex="${line#*::}"
        if printf '%s\n' "$body" | grep -Eq -- "$regex"; then
            echo "terlarang: $reason"; return 1
        fi
    done <<'RIZ_PATTERNS_EOF'
penghapusan rekursif::\brm\b[^#]*[[:space:]]-[a-zA-Z]*[rR]
unduh lalu jalankan::(curl|wget)[^|#]*\|[[:space:]]*(ba|z)?sh
kode dinamis::\b(eval|source)\b|\.[[:space:]]+<\(|(ba)?sh[[:space:]]+<\(
dekode lalu jalankan::base64[[:space:]]+(-d|--decode)[^#]*\|[[:space:]]*(ba)?sh
izin berbahaya::chmod[[:space:]]+(-R|[0-7]*777)
berkas rahasia::\.ssh|\.gnupg|id_rsa|authorized_keys|\.bash_history|\.netrc
hak root::(^|[;&|[:space:]])(su|tsu|sudo)([[:space:]]|$)
data pribadi Termux:API::termux-(sms|telephony|call|contact|location|camera|microphone|clipboard|fingerprint|sensor|wifi|notification-list|media-player|storage-get)
alat jaringan mentah::(^|[;&|[:space:]])(nc|ncat|socat|ssh|scp|sftp|ftp|telnet)([[:space:]]|$)
persisten::crontab|crond|termux-job-scheduler|termux-wake-lock|\.bashrc|\.profile|\.termux/boot|\.termux/shell|\.zshrc
merusak sistem::mkfs|dd[[:space:]]+if=|/dev/(sd|block|mmc)|pkg[[:space:]]+(uninstall|remove)|apt(-get)?[[:space:]]+(remove|purge)
aplikasi lain::pm[[:space:]]+(uninstall|clear|disable)|am[[:space:]]+(force-stop|kill)|content[[:space:]]+(insert|delete|update)
RIZ_PATTERNS_EOF

    allowed="$(guard_hosts)"
    while IFS= read -r url; do
        [ -n "$url" ] || continue
        host="${url#*://}"
        ok=0
        while IFS= read -r a; do
            [ "$host" = "$a" ] && ok=1
        done <<< "$allowed"
        [ $ok -eq 1 ] || { echo "host tidak diizinkan: $host"; return 1; }
    done < <(printf '%s\n' "$body" | grep -oE "https?://[A-Za-z0-9._-]+" | sort -u)

    return 0
}
# ====================================================================
# <<< GUARD-END
# ====================================================================

# ---------------------------------------------------------------- bantuan
usage() {
    cat <<'EOF'
RizMusic CLI

  rizmusic download [-a|-v] [-n "Nama"] URL   unduh MP3 + MP4 (nama sama)
        -a  hanya MP3      -v  hanya MP4      -n  nama file sendiri
  rizmusic setup                              pasang paket & folder
  rizmusic log [-e] [-f] [-n JUMLAH]          lihat log (-e error saja, -f ikuti)
  rizmusic log clear                          hapus log
  rizmusic config show                        tampilkan pengaturan AI
  rizmusic config set key|base|model|provider|auto|dir|db_type|db_url|db_key|db_table NILAI
  rizmusic config unset <nama>
  (provider: auto|openai|anthropic|gemini|ollama   auto: on = mode mandiri)
  rizmusic diagnose                           AI menjelaskan letak error (tanpa mengubah apa pun)
  rizmusic repair [--yes]                     AI memperbaiki script dari log error
  rizmusic db push|pull|status                sinkron playlist & hitungan putar ke database online
  rizmusic restore                            kembalikan script ke versi asli
  rizmusic version
EOF
}

ensure_dirs() {
    mkdir -p "$OUT_ROOT/audio" "$OUT_ROOT/video" "$OUT_ROOT/cover" "$OUT_ROOT/.jobs" 2>/dev/null &&
        [ -w "$OUT_ROOT" ]
}

# Jalankan perintah unduhan; teruskan keluarannya ke log dan ubah baris progres menjadi status.
run_logged() {
    "$@" 2>&1 | {
        last=""
        while IFS= read -r line; do
            case "$line" in
                RIZPROG*)
                    pct="${line#RIZPROG}"; pct="${pct// /}"
                    if [ "${pct%%.*}" != "$last" ]; then
                        last="${pct%%.*}"
                        status running "Mengunduh video $pct"
                    fi
                    ;;
                "") ;;
                *) printf '%s\n' "$line"; printf '%s\n' "$line" >> "$LOG_FILE" ;;
            esac
        done
    }
    return "${PIPESTATUS[0]}"
}

# MP3 dibuat dari MP4 yang sudah diunduh (tanpa mengunduh dua kali).
#   $1 = mp4   $2 = cover jpg (boleh tidak ada)   $3 = mp3 tujuan
make_mp3() {
    local video="$1" thumb="$2" out="$3"
    local args=(-hide_banner -loglevel error -y -i "$video")
    if [ -f "$thumb" ]; then
        args+=(-i "$thumb" -map 0:a:0 -map 1:v -c:v copy -disposition:v attached_pic
               -metadata:s:v title="Album cover" -metadata:s:v comment="Cover (front)")
    else
        args+=(-map 0:a:0)
    fi
    args+=(-map_metadata 0 -c:a libmp3lame -b:a 320k -id3v2_version 3 "$out")
    ffmpeg "${args[@]}" 2>&1 | tee -a "$LOG_FILE"
    return "${PIPESTATUS[0]}"
}

# ---------------------------------------------------------------- download
cmd_download() {
    RIZ_ARGS=("$@")
    local mode="both" name="" url="" opt
    local OPTIND=1
    while getopts ":avn:" opt; do
        case "$opt" in
            a) mode="audio" ;;
            v) mode="video" ;;
            n) name="$OPTARG" ;;
            \?) fail "Opsi tidak dikenal: -$OPTARG" ;;
            :) fail "Opsi -$OPTARG butuh nilai" ;;
        esac
    done
    shift $((OPTIND - 1))
    url="${1:-}"

    case "$url" in
        http://*|https://*) ;;
        *) fail "URL tidak valid: harus diawali http:// atau https://" ;;
    esac
    case "$url" in *[[:space:]]*) fail "URL tidak boleh mengandung spasi" ;; esac

    for c in yt-dlp ffmpeg; do
        command -v "$c" >/dev/null 2>&1 || fail "'$c' belum terpasang. Jalankan: rizmusic setup"
    done
    ensure_dirs || fail "Tidak bisa menulis ke $OUT_ROOT. Beri izin storage: termux-setup-storage"

    local audio_dir="$OUT_ROOT/audio" video_dir="$OUT_ROOT/video" cover_dir="$OUT_ROOT/cover"
    local max_h="${RIZMUSIC_MAX_HEIGHT:-720}" template clean
    if [ -n "$name" ]; then
        clean="$(printf '%s' "$name" | tr -d '\000-\037' | tr '\\/:*?"<>|' '-')"
        clean="$(printf '%s' "$clean" | sed 's/^[[:space:].]*//; s/[[:space:].]*$//' | cut -c1-120)"
        [ -n "$clean" ] || fail "Nama file kosong setelah dibersihkan"
        template="${clean//%/%%}"
    else
        template="%(title).120B"
    fi

    # Format video. TikTok/Douyin: pakai aliran bawaan yt-dlp (tanpa watermark platform).
    # Skrip ini TIDAK memotong, mengaburkan, atau menghapus logo/watermark milik pembuat video.
    local fmt="bv*[ext=mp4][height<=${max_h}]+ba[ext=m4a]/b[ext=mp4][height<=${max_h}]/b[height<=${max_h}]/b"
    case "$url" in
        *tiktok.com*|*douyin.com*) fmt="b[height<=${max_h}]/b" ;;
    esac

    local result_file final="" st=0
    result_file="$(mktemp)"
    local common=(--no-playlist --newline --windows-filenames
                  --progress-template "download:RIZPROG %(progress._percent_str)s"
                  --print-to-file after_move:filepath "$result_file")

    log INFO "download mode=$mode url=$url"
    status running "Memulai unduhan"

    if [ "$mode" = "audio" ]; then
        run_logged yt-dlp "${common[@]}" \
            -x --audio-format mp3 --audio-quality 320K \
            --embed-metadata --embed-thumbnail --convert-thumbnails jpg \
            -o "$audio_dir/$template.%(ext)s" -- "$url"
        st=$?
        final="$(tail -n 1 "$result_file" 2>/dev/null)"
    else
        run_logged yt-dlp "${common[@]}" \
            -f "$fmt" --merge-output-format mp4 --embed-metadata \
            --write-thumbnail --convert-thumbnails jpg \
            -o "$video_dir/$template.%(ext)s" -- "$url"
        st=$?
        local video_file
        video_file="$(grep -i '\.mp4$' "$result_file" 2>/dev/null | tail -n 1)"
        [ -z "$video_file" ] && video_file="$(tail -n 1 "$result_file" 2>/dev/null)"
        final="$video_file"

        if [ $st -eq 0 ] && { [ -z "$video_file" ] || [ ! -f "$video_file" ]; }; then
            log ERROR "file video hasil unduhan tidak ditemukan"
            st=1
        fi

        if [ $st -eq 0 ]; then
            local base thumb
            base="$(basename "${video_file%.*}")"
            thumb="${video_file%.*}.jpg"
            if [ "$mode" = "both" ]; then
                status running "Membuat MP3"
                if make_mp3 "$video_file" "$thumb" "$audio_dir/$base.mp3"; then
                    final="$audio_dir/$base.mp3"
                else
                    log WARN "gagal membuat MP3; MP4 tetap tersimpan"
                    rm -f "$audio_dir/$base.mp3"
                    st=1
                fi
            fi
            # Simpan cover sebagai berkas pendamping agar aplikasi punya cover asli
            if [ -f "$thumb" ]; then
                mv -f "$thumb" "$cover_dir/$base.jpg" 2>/dev/null || rm -f "$thumb"
            fi
        fi
    fi
    rm -f "$result_file"

    if [ $st -ne 0 ]; then
        auto_heal
        fail "Unduhan gagal (kode $st). Cek URL/koneksi, lalu: rizmusic log -e"
    fi

    command -v termux-media-scan >/dev/null 2>&1 && termux-media-scan -r "$OUT_ROOT" >/dev/null 2>&1
    if am broadcast -a com.rizmusic.RELOAD_LIBRARY -p com.rizmusic.app >/dev/null 2>&1; then
        log INFO "RizMusic diberi tahu"
    else
        log WARN "broadcast ke RizMusic gagal; buka app lalu pindai ulang"
    fi
    log INFO "selesai: $final"
    echo "==> Selesai: $final"
    status done "$(basename "${final%.*}")"
    FINISHED=1
}

# ---------------------------------------------------------------- setup
cmd_install_self() {
    mkdir -p "$CFG_DIR/original" "$BACKUP_DIR" "$PREFIX_DIR/bin" || return 1
    if [ "$SELF" != "$ORIG_FILE" ]; then
        chmod u+w "$ORIG_FILE" 2>/dev/null
        cp -f "$SELF" "$ORIG_FILE" || return 1
    fi
    chmod 444 "$ORIG_FILE" 2>/dev/null
    local cur=""
    [ -f "$BIN_FILE" ] && cur="$(grep -m1 '^RIZ_VERSION=' "$BIN_FILE" | cut -d'"' -f2)"
    if [ "$cur" != "$RIZ_VERSION" ]; then
        cp -f "$ORIG_FILE" "$BIN_FILE" && chmod 755 "$BIN_FILE"
        log INFO "rizmusic $RIZ_VERSION dipasang di $BIN_FILE"
    fi
    return 0
}

cmd_setup() {
    log INFO "setup dimulai"
    status running "Memasang rizmusic"
    cmd_install_self || fail "Gagal memasang perintah rizmusic"

    status running "Memasang paket (bisa beberapa menit)"
    echo "==> Memasang paket..."
    export DEBIAN_FRONTEND=noninteractive
    pkg update -y >> "$LOG_FILE" 2>&1 || log WARN "pkg update gagal, lanjut"
    pkg install -y ffmpeg termux-api python curl openssl-tool >> "$LOG_FILE" 2>&1 ||
        fail "Gagal memasang paket dasar. Cek koneksi internet."
    if ! command -v yt-dlp >/dev/null 2>&1; then
        pkg install -y yt-dlp >> "$LOG_FILE" 2>&1 ||
            pip install -U yt-dlp >> "$LOG_FILE" 2>&1 ||
            fail "Gagal memasang yt-dlp"
    fi

    if [ -z "$OUT_ROOT" ]; then OUT_ROOT="/sdcard/Music/RizMusic"; JOB_DIR="$OUT_ROOT/.jobs"; fi
    status running "Menunggu izin penyimpanan"
    if ! ensure_dirs; then
        echo "==> Izinkan akses penyimpanan pada dialog yang muncul..."
        termux-setup-storage
        local i
        for i in $(seq 1 60); do
            ensure_dirs && break
            sleep 1
        done
    fi
    ensure_dirs || fail "Izin storage belum diberikan. Jalankan: termux-setup-storage lalu ulangi setup."
    ln -sfn "$OUT_ROOT" "$HOME_DIR/RizMusic" 2>/dev/null

    log INFO "setup selesai"
    echo "==> Selesai. Termux siap dipakai RizMusic."
    status done "Termux siap"
    FINISHED=1
}

# ---------------------------------------------------------------- log
cmd_log() {
    local n=80 only_err=0 follow=0
    while [ $# -gt 0 ]; do
        case "$1" in
            clear) : > "$LOG_FILE"; echo "Log dihapus."; return 0 ;;
            -e) only_err=1 ;;
            -f) follow=1 ;;
            -n) n="${2:-80}"; shift ;;
            *) echo "Opsi tidak dikenal: $1"; return 2 ;;
        esac
        shift
    done
    case "$n" in ''|*[!0-9]*) n=80 ;; esac
    [ -f "$LOG_FILE" ] || { echo "(log masih kosong)"; return 0; }
    if [ $follow -eq 1 ]; then
        tail -n "$n" -f "$LOG_FILE"
    elif [ $only_err -eq 1 ]; then
        grep -E '\[(ERROR|WARN)\]|ERROR:' "$LOG_FILE" | tail -n "$n"
    else
        tail -n "$n" "$LOG_FILE"
    fi
}

# ---------------------------------------------------------------- config
# Base URL harus https:// (atau http://localhost untuk server lokal). Hasil: URL tanpa "/" akhir.
check_base() {
    local h
    case "$1" in
        https://*) printf '%s' "${1%/}" ;;
        http://*)
            h="${1#*//}"
            case "$h" in
                localhost*|127.0.0.1*|192.168.*|10.*|172.1[6-9].*|172.2[0-9].*|172.3[01].*) printf '%s' "${1%/}" ;;
                *) return 1 ;;
            esac
            ;;
        *) return 1 ;;
    esac
}

cmd_config() {
    local sub="${1:-show}" k v
    case "$sub" in
        show)
            local key
            key="$(get_cfg key)"
            echo "key   : $([ -n "$key" ] && echo "(terisi, ${#key} karakter)" || echo "(kosong)")"
            echo "base  : $(get_cfg base)"
            echo "model : $(get_cfg model)"
            echo "prov  : $(get_cfg provider) (efektif: $(ai_provider))"
            echo "auto  : $(get_cfg auto) (mode mandiri: AI memperbaiki lalu mencoba ulang)"
            echo "dir   : $(get_cfg dir)"
            echo "db    : $(get_cfg db_type) $(get_cfg db_url)"
            echo "(kosong = bawaan provider)"
            ;;
        set)
            k="${2:-}"; v="${3:-}"
            case "$k" in key|base|model|dir|provider|auto|db_type|db_url|db_key|db_table) ;; *) echo "Gunakan: config set key|base|model|provider|auto|dir|db_type|db_url|db_key|db_table NILAI"; return 2 ;; esac
            if [ -z "$v" ] && [ -t 0 ]; then
                if [ "$k" = "key" ]; then read -rs -p "API key: " v; echo; else read -r -p "$k: " v; fi
            fi
            [ -n "$v" ] || { echo "Nilai kosong."; return 2; }
            case "$v" in *$'\n'*) echo "Nilai tidak boleh multi-baris."; return 2 ;; esac
            case "$k" in
                base|db_url) v="$(check_base "$v")" || { echo "URL harus https:// (atau http:// untuk localhost / jaringan lokal)."; return 2; } ;;
                provider) case "$v" in auto|openai|anthropic|gemini|ollama) ;; *) echo "provider: auto|openai|anthropic|gemini|ollama"; return 2 ;; esac ;;
                auto) case "$v" in on|off) ;; *) echo "auto: on|off"; return 2 ;; esac ;;
                db_type) case "$v" in rest|supabase|firebase) ;; *) echo "db_type: rest|supabase|firebase"; return 2 ;; esac ;;
            esac
            set_cfg "$k" "$v"
            log INFO "config $k diubah"
            echo "Tersimpan: $k"
            ;;
        apply)
            # Dipakai aplikasi: config apply KEY BASE MODEL [PROVIDER] [AUTO]  ("-" = jangan ubah)
            local nk="${2:--}" nb="${3:--}" nm="${4:--}" np="${5:--}" na="${6:--}"
            case "$np" in -|auto|openai|anthropic|gemini|ollama) ;; *) fail "provider tidak dikenal" ;; esac
            case "$na" in -|on|off) ;; *) fail "auto harus on/off" ;; esac
            if [ "$nb" != "-" ] && [ -n "$nb" ]; then
                nb="$(check_base "$nb")" || fail "Base URL harus https:// (atau http://localhost)"
            fi
            case "$nk$nb$nm" in *$'\n'*) fail "Nilai tidak boleh multi-baris" ;; esac
            [ "$nk" != "-" ] && [ -n "$nk" ] && set_cfg key "$nk"
            [ "$nb" != "-" ] && [ -n "$nb" ] && set_cfg base "$nb"
            [ "$nm" != "-" ] && [ -n "$nm" ] && set_cfg model "$nm"
            [ "$np" != "-" ] && set_cfg provider "$np"
            [ "$na" != "-" ] && set_cfg auto "$na"
            log INFO "config apply dari aplikasi"
            status done "Pengaturan AI tersimpan di Termux"
            ;;
        dbapply)
            # Dipakai aplikasi: config dbapply TIPE URL KEY TABLE  ("-" = jangan ubah, "off" pada TIPE = matikan)
            local dt="${2:--}" du="${3:--}" dk="${4:--}" dtb="${5:--}"
            case "$dt" in -|rest|supabase|firebase|off) ;; *) fail "db_type tidak dikenal" ;; esac
            if [ "$dt" = "off" ]; then unset_cfg db_type; else [ "$dt" != "-" ] && set_cfg db_type "$dt"; fi
            if [ "$du" != "-" ] && [ -n "$du" ]; then
                du="$(check_base "$du")" || fail "URL database harus https:// (atau http:// untuk jaringan lokal)"
                set_cfg db_url "$du"
            fi
            [ "$dk" != "-" ] && [ -n "$dk" ] && set_cfg db_key "$dk"
            [ "$dtb" != "-" ] && [ -n "$dtb" ] && set_cfg db_table "$dtb"
            log INFO "config dbapply dari aplikasi"
            status done "Database online tersimpan di Termux"
            ;;
        unset)
            k="${2:-}"
            case "$k" in key|base|model|dir|provider|auto|db_type|db_url|db_key|db_table) ;; *) echo "Gunakan: config unset <nama>"; return 2 ;; esac
            unset_cfg "$k"; echo "Dihapus: $k"
            ;;
        *) echo "Gunakan: config show | set | unset | apply | dbapply"; return 2 ;;
    esac
}

# ---------------------------------------------------------------- restore
backup_current() {
    mkdir -p "$BACKUP_DIR"
    [ -f "$BIN_FILE" ] || return 0
    cp -f "$BIN_FILE" "$BACKUP_DIR/rizmusic-$(date +%Y%m%d-%H%M%S).sh"
    # simpan 10 cadangan terbaru
    ls -1t "$BACKUP_DIR"/rizmusic-*.sh 2>/dev/null | tail -n +11 | while IFS= read -r old; do rm -f "$old"; done
}

cmd_restore() {
    [ -f "$ORIG_FILE" ] || fail "Salinan asli tidak ada. Buka aplikasi RizMusic > Pengaturan > Pasang ulang."
    backup_current
    cp -f "$ORIG_FILE" "$BIN_FILE.new" && chmod 755 "$BIN_FILE.new" && mv -f "$BIN_FILE.new" "$BIN_FILE" ||
        fail "Gagal mengembalikan script"
    log INFO "script dikembalikan ke versi asli"
    echo "==> Script dikembalikan ke versi asli."
    status done "Script dikembalikan ke normal"
    FINISHED=1
}

# ---------------------------------------------------------------- AI (semua provider)
# Provider: openai (semua API kompatibel OpenAI: OpenRouter, Groq, DeepSeek, LM Studio, dll),
#           anthropic (Claude), gemini (Google), ollama (server lokal/LAN).
ai_provider() {
    local p base
    p="$(get_cfg provider)"
    case "$p" in openai|anthropic|gemini|ollama) printf '%s' "$p"; return 0 ;; esac
    base="$(get_cfg base)"
    case "$base" in
        *anthropic*) printf anthropic ;;
        *generativelanguage*|*googleapis*) printf gemini ;;
        *:11434*|*ollama*) printf ollama ;;
        *) printf openai ;;
    esac
}

# Panggil AI. $1=berkas prompt sistem  $2=berkas pesan pengguna  $3=berkas hasil (teks balasan)
ai_call() {
    local sysf="$1" usrf="$2" outf="$3" prov base model key url http tmp="$CFG_DIR/tmp"
    local -a hdrs=()
    prov="$(ai_provider)"; base="$(get_cfg base)"; model="$(get_cfg model)"; key="$(get_cfg key)"
    mkdir -p "$tmp"
    case "$prov" in
        openai)    base="${base:-https://api.openai.com/v1}"; model="${model:-gpt-4o-mini}" ;;
        anthropic) base="${base:-https://api.anthropic.com}"; model="${model:-claude-3-5-haiku-latest}"; base="${base%/v1}" ;;
        gemini)    base="${base:-https://generativelanguage.googleapis.com}"; model="${model:-gemini-1.5-flash}"; base="${base%/v1beta}" ;;
        ollama)    base="${base:-http://localhost:11434}"; model="${model:-llama3.1}" ;;
    esac
    if [ "$prov" != "ollama" ] && [ -z "$key" ]; then
        fail "API key AI belum diisi. Jalankan: rizmusic config set key"
    fi
    case "$prov" in
        openai)    url="$base/chat/completions"; hdrs+=("Authorization: Bearer $key") ;;
        anthropic) url="$base/v1/messages"; hdrs+=("x-api-key: $key" "anthropic-version: 2023-06-01") ;;
        gemini)    url="$base/v1beta/models/$model:generateContent"; hdrs+=("x-goog-api-key: $key") ;;
        ollama)    url="$base/api/chat"; [ -n "$key" ] && hdrs+=("Authorization: Bearer $key") ;;
    esac
    hdrs+=("Content-Type: application/json")

    RIZ_KEY="$key" python3 - "$prov" "$model" "$sysf" "$usrf" "$tmp/req.json" <<'PY' || fail "Gagal menyusun permintaan AI"
import json, os, sys
prov, model, sysf, usrf, out = sys.argv[1:6]
key = os.environ.get("RIZ_KEY", "")
sysm = open(sysf).read()
usr = open(usrf).read()
if key:
    usr = usr.replace(key, "[REDACTED]")
if prov == "anthropic":
    body = {"model": model, "max_tokens": 8000, "temperature": 0.1, "system": sysm,
            "messages": [{"role": "user", "content": usr}]}
elif prov == "gemini":
    body = {"systemInstruction": {"parts": [{"text": sysm}]},
            "contents": [{"role": "user", "parts": [{"text": usr}]}],
            "generationConfig": {"temperature": 0.1}}
elif prov == "ollama":
    body = {"model": model, "stream": False, "options": {"temperature": 0.1},
            "messages": [{"role": "system", "content": sysm}, {"role": "user", "content": usr}]}
else:
    body = {"model": model, "temperature": 0.1,
            "messages": [{"role": "system", "content": sysm}, {"role": "user", "content": usr}]}
json.dump(body, open(out, "w"))
PY

    status running "Menghubungi AI ($prov)"
    log INFO "ai_call provider=$prov model=$model"
    http="$({
        printf 'url = "%s"\n' "$url"
        local h
        for h in "${hdrs[@]}"; do printf 'header = "%s"\n' "$h"; done
    } | curl -sS --max-time 180 -K - --data-binary @"$tmp/req.json" -o "$tmp/resp.json" -w '%{http_code}' 2>>"$LOG_FILE")"
    if [ "$http" != "200" ]; then
        local why
        why="$(head -c 200 "$tmp/resp.json" 2>/dev/null | tr '\n' ' ')"
        fail "AI ($prov) gagal: HTTP ${http:-000}. Cek API key, base URL, model. ${why}"
    fi

    python3 - "$prov" "$tmp/resp.json" "$outf" <<'PY' || fail "Balasan AI tidak bisa dibaca (provider $prov)"
import json, sys
prov, src, out = sys.argv[1:4]
d = json.load(open(src))
if prov == "anthropic":
    t = "".join(b.get("text", "") for b in d["content"] if b.get("type") == "text")
elif prov == "gemini":
    t = "".join(p.get("text", "") for p in d["candidates"][0]["content"]["parts"])
elif prov == "ollama":
    t = d["message"]["content"]
else:
    c = d["choices"][0]["message"]["content"]
    t = c if isinstance(c, str) else "".join(x.get("text", "") for x in c)
open(out, "w").write(t)
PY
}

# Bahan laporan untuk AI: log error terbaru + script saat ini. $1 = berkas tujuan, $2 = mode (kosong/DIAGNOSE)
ai_build_report() {
    local cur="$BIN_FILE"; [ -f "$cur" ] || cur="$SELF"
    {
        [ "${2:-}" = "DIAGNOSE" ] && echo "MODE=DIAGNOSE"
        echo "LOG ERROR TERBARU:"
        grep -E '\[(ERROR|WARN)\]|ERROR:' "$LOG_FILE" 2>/dev/null | tail -n 40
        echo
        echo "EKOR LOG:"
        tail -n 60 "$LOG_FILE" 2>/dev/null
        echo
        echo "SCRIPT SAAT INI (rizmusic $RIZ_VERSION):"
        cat "$cur"
    } > "$1"
}

ai_prepare() {
    local tmp="$CFG_DIR/tmp"
    mkdir -p "$tmp"
    for c in python3 curl openssl; do
        command -v "$c" >/dev/null 2>&1 || fail "Paket '$c' belum ada. Jalankan: rizmusic setup"
    done
    [ -f "$ORIG_FILE" ] || fail "Salinan asli tidak ada; guardrail tidak bisa memverifikasi."
    prompt_blob | openssl enc -d -aes-256-cbc -pbkdf2 -a -pass "pass:$(prompt_pass)" > "$tmp/system.txt" 2>/dev/null ||
        fail "Prompt AI rusak/tidak bisa dibuka"
}

# ---------------------------------------------------------------- diagnose (AI menjelaskan letak error)
cmd_diagnose() {
    local tmp="$CFG_DIR/tmp" text
    status running "AI membaca log"
    ai_prepare
    ai_build_report "$tmp/user.txt" DIAGNOSE
    ai_call "$tmp/system.txt" "$tmp/user.txt" "$tmp/diagnose.txt"
    text="$(cat "$tmp/diagnose.txt")"
    log INFO "diagnosa AI:"
    printf '%s\n' "$text" | while IFS= read -r l; do log AI "$l"; done
    echo "---- Diagnosa AI ----"
    echo "$text"
    status done "Diagnosa selesai. Lihat log."
    FINISHED=1
}

# ---------------------------------------------------------------- repair (AI)
cmd_repair() {
    local yes=0 tmp="$CFG_DIR/tmp" cur code note ans
    case "${1:-}" in --yes|-y) yes=1 ;; esac
    cur="$BIN_FILE"; [ -f "$cur" ] || cur="$SELF"
    status running "AI membaca log dan script"
    log INFO "repair dimulai"
    ai_prepare
    ai_build_report "$tmp/user.txt" ""
    ai_call "$tmp/system.txt" "$tmp/user.txt" "$tmp/reply.txt"

    python3 - "$tmp/reply.txt" "$tmp/candidate.sh" <<'PY' || fail "Balasan AI tidak bisa dibaca"
import re, sys
t = open(sys.argv[1]).read()
m = re.search(r"`{3}(?:bash|sh)?\n(.*?)`{3}", t, re.S)
open(sys.argv[2], "w").write(m.group(1) if m else "")
open(sys.argv[2] + ".txt", "w").write(re.sub(r"`{3}.*?`{3}", "", t, flags=re.S).strip())
PY
    note="$(cat "$tmp/candidate.sh.txt" 2>/dev/null)"
    if [ ! -s "$tmp/candidate.sh" ]; then
        log INFO "AI tidak mengusulkan perubahan: $note"
        echo "AI: ${note:-tidak ada perubahan}"
        status done "AI: tidak ada perubahan script. $(printf '%s' "$note" | tr '\n' ' ' | cut -c1-160)"
        FINISHED=1
        return 0
    fi

    status running "Memeriksa guardrail"
    if ! code="$(guard_check "$tmp/candidate.sh")"; then
        log ERROR "guardrail menolak hasil AI: $code"
        fail "Hasil AI ditolak guardrail: $code. Script tidak diubah."
    fi

    echo "---- Perubahan yang diusulkan ----"
    diff -u "$cur" "$tmp/candidate.sh" | head -n 80
    [ -n "$note" ] && echo "AI: $note"
    if [ $yes -ne 1 ]; then
        if [ -t 0 ]; then
            read -r -p "Terapkan perubahan? (y/N) " ans
            case "$ans" in y|Y) ;; *) echo "Dibatalkan."; status done "Dibatalkan"; FINISHED=1; return 0 ;; esac
        else
            fail "Perlu konfirmasi: jalankan 'rizmusic repair' di terminal atau pakai --yes"
        fi
    fi

    backup_current
    cp -f "$tmp/candidate.sh" "$BIN_FILE.new" && chmod 755 "$BIN_FILE.new" && mv -f "$BIN_FILE.new" "$BIN_FILE"
    if ! bash "$BIN_FILE" version >/dev/null 2>&1; then
        cmd_restore_quiet
        fail "Script hasil AI tidak berjalan; dikembalikan ke versi asli."
    fi
    log INFO "script diperbaiki AI. $(printf '%s' "$note" | tr '\n' ' ')"
    echo "==> Script diperbaiki. Cadangan: $BACKUP_DIR"
    status done "Script diperbaiki AI (cadangan tersimpan)"
    FINISHED=1
}

cmd_restore_quiet() {
    [ -f "$ORIG_FILE" ] || return 0
    cp -f "$ORIG_FILE" "$BIN_FILE.new" && chmod 755 "$BIN_FILE.new" && mv -f "$BIN_FILE.new" "$BIN_FILE"
}

# Mode mandiri (config auto=on): unduhan gagal -> AI memperbaiki (lewat guardrail) -> unduh ulang SATU kali.
auto_heal() {
    [ "$(get_cfg auto)" = "on" ] && [ -z "${RIZ_HEALED:-}" ] || return 1
    [ -f "$ORIG_FILE" ] && [ -f "$BIN_FILE" ] || return 1
    [ "$(ai_provider)" = "ollama" ] || [ -n "$(get_cfg key)" ] || return 1
    export RIZ_HEALED=1
    log INFO "mode mandiri: AI memeriksa kegagalan lalu mencoba ulang"
    status running "Mode mandiri: AI memperbaiki script"
    local before after
    before="$(cksum < "$BIN_FILE")"
    bash "$BIN_FILE" repair --yes --dir "$OUT_ROOT" >> "$LOG_FILE" 2>&1
    after="$(cksum < "$BIN_FILE")"
    if [ "$before" = "$after" ]; then
        log WARN "mode mandiri: AI tidak mengubah script"
        return 1
    fi
    status running "Mencoba unduh ulang dengan script baru"
    FINISHED=1
    local -a again=(download)
    [ -n "$JOB" ] && again+=(--job "$JOB")
    exec bash "$BIN_FILE" "${again[@]}" --dir "$OUT_ROOT" "${RIZ_ARGS[@]}"
}

# ---------------------------------------------------------------- database online (sinkron playlist & hitungan putar)
# Data: <folder musik>/.jobs/library.json diekspor aplikasi. Hanya metadata, bukan file musik.
#   rizmusic db push     kirim ke database online
#   rizmusic db pull     ambil dari database online -> .jobs/remote.json (diimpor aplikasi)
#   rizmusic db status
# Tipe: rest (PUT/GET JSON ke satu URL), supabase (PostgREST, tabel id text + data jsonb), firebase (Realtime Database).
cmd_db() {
    local sub="${1:-status}" typ url key table tmp="$CFG_DIR/tmp" http
    typ="$(get_cfg db_type)"; url="$(get_cfg db_url)"; key="$(get_cfg db_key)"; table="$(get_cfg db_table)"
    table="${table:-rizmusic_library}"
    if [ "$sub" = "status" ]; then
        echo "tipe  : ${typ:-(belum diatur)}"
        echo "url   : ${url:-(kosong)}"
        echo "tabel : $table"
        echo "key   : $([ -n "$key" ] && echo "(terisi)" || echo "(kosong)")"
        return 0
    fi
    case "$sub" in push|pull) ;; *) fail "Gunakan: rizmusic db push|pull|status" ;; esac
    [ -n "$typ" ] && [ -n "$url" ] || fail "Database online belum diatur. Jalankan: rizmusic config set db_type|db_url|db_key"
    command -v python3 >/dev/null 2>&1 || fail "python3 belum ada. Jalankan: rizmusic setup"
    mkdir -p "$tmp"
    local local_json="$JOB_DIR/library.json" remote_json="$JOB_DIR/remote.json"
    local method endpoint
    local -a hdrs=("Content-Type: application/json")
    url="${url%/}"
    case "$typ" in
        rest)
            endpoint="$url"
            [ -n "$key" ] && hdrs+=("Authorization: Bearer $key")
            ;;
        supabase)
            [ -n "$key" ] || fail "Supabase butuh db_key (anon/service key)"
            hdrs+=("apikey: $key" "Authorization: Bearer $key")
            if [ "$sub" = "push" ]; then
                endpoint="$url/rest/v1/$table?on_conflict=id"
                hdrs+=("Prefer: resolution=merge-duplicates")
            else
                endpoint="$url/rest/v1/$table?id=eq.library&select=data"
            fi
            ;;
        firebase)
            endpoint="$url/rizmusic/library.json"
            [ -n "$key" ] && endpoint="$endpoint?auth=$key"
            ;;
        *) fail "db_type tidak dikenal: $typ (rest|supabase|firebase)" ;;
    esac

    if [ "$sub" = "push" ]; then
        [ -s "$local_json" ] || fail "library.json belum ada. Buka aplikasi lalu tekan Sinkron."
        python3 - "$typ" "$local_json" "$tmp/db_body.json" <<'PY' || fail "library.json tidak valid"
import json, sys
typ, src, out = sys.argv[1:4]
d = json.load(open(src))
body = {"id": "library", "data": d} if typ == "supabase" else d
json.dump(body, open(out, "w"))
PY
        status running "Mengirim ke database online ($typ)"
        case "$typ" in supabase) method=POST ;; *) method=PUT ;; esac
        http="$({
            printf 'url = "%s"\n' "$endpoint"
            local h; for h in "${hdrs[@]}"; do printf 'header = "%s"\n' "$h"; done
        } | curl -sS --max-time 60 -K - -X "$method" --data-binary @"$tmp/db_body.json" -o "$tmp/db_resp.json" -w '%{http_code}' 2>>"$LOG_FILE")"
        case "$http" in 200|201|204) ;; *) fail "Database online menolak (HTTP ${http:-000}): $(head -c 160 "$tmp/db_resp.json" 2>/dev/null | tr '\n' ' ')" ;; esac
        log INFO "db push ok ($typ)"
        status done "Terkirim ke database online"
    else
        status running "Mengambil dari database online ($typ)"
        http="$({
            printf 'url = "%s"\n' "$endpoint"
            local h; for h in "${hdrs[@]}"; do printf 'header = "%s"\n' "$h"; done
        } | curl -sS --max-time 60 -K - -o "$tmp/db_resp.json" -w '%{http_code}' 2>>"$LOG_FILE")"
        [ "$http" = "200" ] || fail "Database online gagal (HTTP ${http:-000}): $(head -c 160 "$tmp/db_resp.json" 2>/dev/null | tr '\n' ' ')"
        python3 - "$typ" "$tmp/db_resp.json" "$remote_json" <<'PY' || fail "Data online kosong atau formatnya tidak dikenali"
import json, sys
typ, src, out = sys.argv[1:4]
d = json.load(open(src))
if typ == "supabase":
    d = d[0]["data"]
if not isinstance(d, dict) or "version" not in d:
    raise SystemExit(1)
json.dump(d, open(out, "w"))
PY
        log INFO "db pull ok ($typ)"
        status done "Data online diambil"
    fi
    FINISHED=1
}

# ---------------------------------------------------------------- main
main() {
    local cmd="${1:-help}"
    [ $# -gt 0 ] && shift
    mkdir -p "$CFG_DIR" 2>/dev/null
    trim_log

    local args=()
    while [ $# -gt 0 ]; do
        case "$1" in
            --job) [ $# -ge 2 ] || fail "--job butuh nilai"; JOB="$2"; shift 2 ;;
            --dir) [ $# -ge 2 ] || fail "--dir butuh nilai"; OUT_ROOT="$2"; shift 2 ;;
            *) args+=("$1"); shift ;;
        esac
    done
    set -- "${args[@]}"

    case "$JOB" in ''|*[!A-Za-z0-9_-]*) [ -z "$JOB" ] || fail "ID pekerjaan tidak valid" ;; esac
    [ ${#JOB} -le 40 ] || fail "ID pekerjaan terlalu panjang"
    [ -n "$OUT_ROOT" ] || OUT_ROOT="$(get_cfg dir)"
    [ -n "$OUT_ROOT" ] || OUT_ROOT="/sdcard/Music/RizMusic"
    OUT_ROOT="${OUT_ROOT%/}"
    JOB_DIR="$OUT_ROOT/.jobs"

    case "$cmd" in
        download|dl|setup|repair|diagnose|db|restore) trap on_exit EXIT ;;
    esac

    case "$cmd" in
        download|dl) cmd_download "$@" ;;
        setup) cmd_setup "$@" ;;
        log|logs) cmd_log "$@"; sync_log ;;
        config) cmd_config "$@" ;;
        repair) cmd_repair "$@" ;;
        diagnose) cmd_diagnose "$@" ;;
        db) cmd_db "$@" ;;
        restore) cmd_restore "$@" ;;
        __install) cmd_install_self ;;
        version|-v|--version) echo "rizmusic $RIZ_VERSION" ;;
        help|-h|--help) usage ;;
        *) echo "Perintah tidak dikenal: $cmd"; usage; exit 2 ;;
    esac
}

main "$@"

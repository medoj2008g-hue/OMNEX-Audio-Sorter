#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
umask 077

output_dir="$HOME/.omnex-signing"
keystore="$output_dir/omnex-upload.p12"
password_file="$output_dir/keystore-password.txt"
base64_file="$output_dir/keystore-base64.txt"
alias="omnex-medo-sound-release"

if [[ -e "$output_dir" ]]; then
    printf 'Refusing to overwrite existing signing files in %s\n' "$output_dir" >&2
    exit 1
fi

mkdir -m 700 "$output_dir"
password="$(openssl rand -hex 32)"
printf '%s' "$password" > "$password_file"
chmod 600 "$password_file"

keytool -genkeypair \
    -keystore "$keystore" \
    -storetype PKCS12 \
    -alias "$alias" \
    -keyalg RSA \
    -keysize 3072 \
    -validity 10000 \
    -dname "CN=OMNEX Medo sound, O=OMNEX" \
    -storepass "$password" \
    -keypass "$password"

base64 "$keystore" | tr -d '\r\n' > "$base64_file"
chmod 600 "$keystore" "$base64_file"

printf '\nPermanent OMNEX signing key created.\n'
printf 'Keystore file: %s\n' "$keystore"
printf 'Keystore base64 for GitHub secret: %s\n' "$base64_file"
printf 'Password for both password secrets: %s\n' "$password_file"
printf 'Key alias: %s\n' "$alias"
printf '\nBack up the .p12 file securely. Never commit or share the key or password.\n'

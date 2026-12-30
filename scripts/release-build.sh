#!/usr/bin/env bash
#
# Сборка, которую отдаём другим людям: поднимает versionCode, прогоняет тесты, собирает APK,
# коммитит новый номер и ставит тег build-<versionCode>. Ничего не пушит.
# Зачем и когда — docs/features/app-version/README.md.
#
#   scripts/release-build.sh                             # отладочная сборка gplay
#   scripts/release-build.sh --name 1.1                  # заодно сменить versionName
#   scripts/release-build.sh --release gplay rustore     # релизные APK для нескольких магазинов, номер один

set -euo pipefail
cd "$(dirname "$0")/.."

GRADLE_FILE=app/build.gradle.kts
OUT_DIR=releases

fail() { echo "Ошибка: $*" >&2; exit 1; }

build_type=debug
new_name=""
stores=""
while [ $# -gt 0 ]; do
    case "$1" in
        --release) build_type=release ;;
        --name)
            [ $# -ge 2 ] || fail "после --name нужна версия, например 1.1"
            new_name=$2
            shift
            ;;
        gplay|rustore|huawei) stores="$stores $1" ;;
        *) fail "неизвестный параметр «$1». Можно: --release, --name <версия>, gplay, rustore, huawei" ;;
    esac
    shift
done
stores=${stores:- gplay}

if [ -n "$new_name" ] && ! [[ $new_name =~ ^[0-9]+(\.[0-9]+)*$ ]]; then
    fail "версия «$new_name» должна быть вида 1.1"
fi
if [ "$build_type" = release ] && [ ! -f keystore.properties ] && [ -z "${KEYSTORE_FILE:-}" ]; then
    fail "для релизной сборки нужен ключ подписи (keystore.properties)"
fi

# Документация и настройки IDE в APK не попадают, поэтому сборке не мешают.
uncommitted() {
    git status --porcelain -- . ':(exclude).idea' ':(exclude)docs' ':(exclude,glob)**/*.md' "$@"
}

changes=$(uncommitted)
[ -z "$changes" ] || fail "есть незакоммиченные изменения, сначала закоммить их:
$changes"

current=$(sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p' "$GRADLE_FILE")
name=$(sed -nE 's/^ *versionName = "(.*)"$/\1/p' "$GRADLE_FILE")
[[ $current =~ ^[0-9]+$ ]] && [ -n "$name" ] || fail "не нашёл versionCode или versionName в $GRADLE_FILE"

# Учитываем и теги: сборку могли выпустить из другой ветки, где номер уже больше.
last_tag=$(git tag --list 'build-*' | sed -nE 's/^build-([0-9]+)$/\1/p' | sort -n | tail -1)
code=$current
if [ "${last_tag:-0}" -gt "$code" ]; then code=$last_tag; fi
code=$((code + 1))
name=${new_name:-$name}

head=$(git rev-parse HEAD)
backup=$(mktemp)
cp "$GRADLE_FILE" "$backup"
committed=false
files=""
cleanup() {
    if [ "$committed" = false ]; then
        cat "$backup" > "$GRADLE_FILE"
        # shellcheck disable=SC2086 — в именах APK нет пробелов
        [ -z "$files" ] || rm -f $files
        echo "Сборка не выпущена, versionCode остался $current." >&2
    fi
    rm -f "$backup"
}
trap cleanup EXIT

sed -E -e "s/^( *versionCode = )[0-9]+$/\1$code/" -e "s/^( *versionName = )\".*\"$/\1\"$name\"/" \
    "$backup" > "$GRADLE_FILE"

echo "Собираю $name (build $code):$stores, $build_type"
tasks=""
for store in $stores; do
    tasks="$tasks :app:assemble$(echo "${store:0:1}" | tr '[:lower:]' '[:upper:]')${store:1}"
    tasks="$tasks$(echo "${build_type:0:1}" | tr '[:lower:]' '[:upper:]')${build_type:1}"
done
# shellcheck disable=SC2086 — задачи передаются отдельными аргументами
./gradlew test $tasks

# Пока шла сборка, код могли поменять: тогда тег указывал бы не на то, что лежит в APK.
[ "$(git rev-parse HEAD)" = "$head" ] || fail "во время сборки появился новый коммит, запусти команду ещё раз"
changes=$(uncommitted ":(exclude)$GRADLE_FILE")
[ -z "$changes" ] || fail "во время сборки изменились файлы:
$changes"

mkdir -p "$OUT_DIR"
for store in $stores; do
    suffix=""
    [ "$store" = gplay ] || suffix="-$store"
    [ "$build_type" = debug ] || suffix="$suffix-$build_type"
    apk="$OUT_DIR/competra-$name-$code$suffix.apk"
    cp "app/build/outputs/apk/$store/$build_type/app-$store-$build_type.apk" "$apk"
    files="$files $apk"
done

git commit --quiet -m "Bump version to $name (build $code)" -- "$GRADLE_FILE"
committed=true
git tag "build-$code"

printf '\nГотово: %s (build %s), тег build-%s\n' "$name" "$code" "$code"
# shellcheck disable=SC2086
printf '  %s\n' $files
echo "Коммит и тег только на этом компьютере. Отправить: git push && git push origin build-$code"

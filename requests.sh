#!/usr/bin/env bash
set -euo pipefail

base_url="${BASE_URL:-http://localhost:8080}"
response_file=$(mktemp)
trap 'rm -f -- "$response_file"' EXIT
checks=0
auth=()
: "${ADMIN_PASSWORD:?Set ADMIN_PASSWORD to the current admin password}"
suffix="$(date +%s)_$RANDOM"
alice="alice_$suffix"
bob="bob_$suffix"
password="demo_${suffix}_$RANDOM"
response=''

check() {
    local expected=$1 method=$2 path=$3 status
    shift 3
    status=$(curl --silent --show-error --max-time 10 \
        --output "$response_file" --write-out '%{http_code}' \
        "${auth[@]}" --request "$method" "$base_url$path" "$@")
    response=$(<"$response_file")
    if [[ "$status" != "$expected" ]]; then
        printf 'FAIL %s %s: expected %s, got %s\n%s\n' \
            "$method" "$path" "$expected" "$status" "$response" >&2
        exit 1
    fi
    printf '%s %s -> %s\n' "$method" "$path" "$status"
    if [[ -n "$response" ]]; then
        printf '%s\n' "$response"
    fi
    checks=$((checks + 1))
}

json() {
    local expected=$1 method=$2 path=$3 body=$4
    shift 4
    check "$expected" "$method" "$path" \
        --header 'Content-Type: application/json' --data-binary "$body" "$@"
}

create() {
    json 201 POST "$1" "$2"
    local id_pattern='"id"[[:space:]]*:[[:space:]]*([0-9]+)'
    if [[ ! "$response" =~ $id_pattern ]]; then
        printf 'Missing ID in response: %s\n' "$response" >&2
        exit 1
    fi
    created_id="${BASH_REMATCH[1]}"
}

check 200 GET /ping
check 405 HEAD /ping --head
check 401 GET /items
check 401 GET /admin/accounts
json 400 POST /register '{"login":"newuser","password":"testing-123456","role":"ADMIN"}'
json 400 POST /register '{"login":"abc","password":"short"}'
for login in "$alice" "$bob"; do
    json 201 POST /register "{\"login\":\"$login\",\"password\":\"$password\"}"
done
json 409 POST /register "{\"login\":\"$alice\",\"password\":\"$password\"}"
check 401 GET /survivors --user "$alice:wrong-password"
auth=(--user "$alice:$password")
check 403 GET /admin/accounts
check 405 OPTIONS /items
check 405 HEAD /survivors --head
for method in OPTIONS POST PUT PATCH DELETE HEAD; do
    flags=(--include)
    if [[ "$method" == HEAD ]]; then flags=(--head); fi
    check 405 "$method" /items/with-owners "${flags[@]}"
    printf '%s\n' "$response" | tr -d '\r' | grep -ix 'Allow: GET'
done

check 200 GET /survivors
survivors_before=$response
json 400 POST /survivors '{"name":"A\uD800B"}'
json 400 POST /survivors '{"name":"A\uDC00B"}'
json 400 POST /survivors '{"name":"A\u0000B"}'
check 200 GET /survivors
[[ "$response" == "$survivors_before" ]]
json 406 POST /survivors '{"name":"Rejected"}' --header 'Accept: application/xml'
json 406 POST /survivors '{"name":"Rejected"}' --header 'Accept: application/xml'
check 200 GET /survivors
[[ "$response" == "$survivors_before" ]]
check 400 GET '/items?type=%'
check 400 GET '/survivors?name=%FF'
check 400 GET '/survivors?name'
check 400 GET '/survivors?n%61me'
check 200 GET '/survivors?name='

check 200 GET /items
items_before=$response
json 406 POST /items '{"type":"medkit"}' --header 'Accept: application/xml'
check 200 GET /items
[[ "$response" == "$items_before" ]]

create /survivors '{"name":"James"}'
james=$created_id
create /survivors '{"name":"Heather"}'
heather=$created_id
check 200 GET /survivors
check 200 GET "/survivors/$james"
json 204 PUT "/survivors/$james" '{"name":"James Mason"}'
check 200 GET '/survivors?name=Mason&alive=true'

create /items '{"type":"medkit"}'
medkit=$created_id
create /items '{"type":"energyDrink"}'
drink=$created_id
create /items '{"type":"medkit"}'
spare=$created_id
check 200 GET /items
check 200 GET "/items/$drink"
drink_before=$response
auth=(--user "$bob:$password")
check 200 GET /survivors
[[ "$response" == '[]' ]]
check 200 GET /items/with-owners
[[ "$response" == '[]' ]]
check 404 GET "/survivors/$james"
check 404 DELETE "/items/$drink"
check 403 DELETE "/admin/items/$drink"
json 404 POST "/survivors/$james/damage" '{"amount":100}'
create /survivors '{"name":"Harry"}'
harry=$created_id
json 409 POST "/survivors/$harry/inventory" "{\"itemId\":$drink}"
check 204 DELETE "/survivors/$harry"
auth=(--user "$alice:$password")
check 200 GET "/items/$drink"
[[ "$response" == "$drink_before" ]]
check 200 GET '/items?type=medkit&source=test'
check 200 GET '/items?type=energy%44rink'
check 200 GET '/items?type=unknown'
check 200 GET "/items/$spare"
spare_before=$response
check 400 DELETE "/items/$spare;v=1"
check 400 DELETE "/items/$spare;"
json 400 PUT "/items/$spare;v=1" '{"type":"energyDrink"}'
check 200 GET "/items/$spare"
[[ "$response" == "$spare_before" ]]
json 204 PUT "/items/$spare" '{"type":"energyDrink"}'
check 200 GET "/items/$spare"
check 204 DELETE "/items/$spare"
check 404 GET "/items/$spare"

check 200 GET "/survivors/$james"
james_before=$response
json 400 PUT "/survivors/$james" '{"name":"A\uD800B"}'
json 400 PUT "/survivors/$james" '{"name":"A\u0000B"}'
check 200 GET "/survivors/$james"
[[ "$response" == "$james_before" ]]
json 400 POST "/survivors/$james;v=1/damage" '{"amount":100}'
check 200 GET "/survivors/$james"
[[ "$response" == "$james_before" ]]
json 204 POST "/survivors/$james/damage" '{"amount":50}'
json 204 POST "/survivors/$james/inventory" "{\"itemId\":$medkit}"
json 409 POST "/survivors/$heather/inventory" "{\"itemId\":$medkit}"
check 200 GET /items/with-owners
[[ "$response" == *"\"ownerId\":$james,"* ]]
check 409 DELETE "/survivors/$heather/inventory/$medkit"
check 204 DELETE "/survivors/$james/inventory/$medkit"
check 409 DELETE "/survivors/$james/inventory/$medkit"
check 200 GET "/items/$medkit"
json 204 POST "/survivors/$james/inventory" "{\"itemId\":$medkit}"
check 400 POST "/survivors/$james/inventory/$medkit;v=1/use"
check 204 POST "/survivors/$james/inventory/$medkit/use"
check 409 POST "/survivors/$james/inventory/$medkit/use"
check 404 GET "/items/$medkit"
check 200 GET "/survivors/$james"

check 204 POST "/survivors/$james/sprint"
json 204 POST "/survivors/$james/inventory" "{\"itemId\":$drink}"
check 204 POST "/survivors/$james/inventory/$drink/use"
check 200 GET "/survivors/$james"
check 204 POST "/survivors/$james/sprint"
check 204 POST "/survivors/$james/sprint"
check 409 POST "/survivors/$james/sprint"

json 204 POST "/survivors/$heather/damage" '{"amount":100}'
check 200 GET '/survivors?alive=false'
check 200 GET '/survivors?alive=false&name=Heath'
check 200 GET '/survivors?name=Heath&alive=true'
check 409 POST "/survivors/$heather/sprint"

json 400 POST /survivors '{"name":""}'
json 400 POST /items '{"type":"unknown"}'
json 400 POST /items '{"type":'
json 400 POST "/survivors/$james/damage" '{"amount":0}'
check 400 GET '/survivors?alive=maybe'
check 400 GET '/survivors?alive=true&alive=false'
check 400 GET '/items?type=medkit&type=energyDrink'
json 400 POST "/survivors/$james/inventory" '{"itemId":-1}'
json 400 POST "/survivors/$james/inventory" '{"itemId":0}'
check 400 POST "/survivors/$james/inventory/-1/use"
check 400 GET '/survivors?name=James&name=Heather'
check 400 GET '/survivors?alive='
check 400 GET '/items?type='
check 400 GET /items/abc
check 404 GET "/items/$drink/something"
check 404 POST "/survivors/$james/unknown"
check 405 PUT /items
check 405 GET "/survivors/$james/damage"

printf -v oversized '{"type":"medkit"}%*s' 16368 ''
json 413 POST /items "$oversized"

create /items '{"type":"medkit"}'
moderated=$created_id
auth=(--user "admin:$ADMIN_PASSWORD")
check 200 GET /admin/accounts
[[ "$response" == *"\"$alice\""* ]]
check 204 DELETE "/admin/items/$moderated"
check 404 DELETE "/admin/items/$moderated"
auth=(--user "$alice:$password")
check 404 GET "/items/$moderated"
check 204 DELETE "/survivors/$james"
check 204 DELETE "/survivors/$heather"
check 404 GET "/survivors/$james"

printf '%s HTTP checks passed\n' "$checks"

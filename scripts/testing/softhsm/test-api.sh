#!/bin/bash

# Kullanım:
#   bash scripts/testing/test-api.sh [softhsm|cex]
# Örnek:
#   bash scripts/testing/test-api.sh cex

# CEX Signature Service - API Test Script
# This script tests the API endpoints using the test environment

set -e

# Require jq
if ! command -v jq >/dev/null 2>&1; then
  echo "jq gerekli. Lütfen kurun (apt-get install -y jq | yum install -y jq | apk add jq | brew install jq)" >&2
  exit 1
fi

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Configuration
BASE_URL="http://localhost:8080"
CLIENT_ID="test-client"
TIMEOUT=30

# Profile selection (default: softhsm). Allowed: softhsm | cex
PROFILE="${1:-softhsm}"

echo -e "${YELLOW}🧪 CEX Signature Service - API Test${NC}"
echo "=================================="

# Function to check if service is ready
wait_for_service() {
    echo -e "${YELLOW}⏳ Waiting for service to be ready...${NC}"
    for i in {1..30}; do
        if curl -s -f "$BASE_URL/api/v1/health" > /dev/null 2>&1; then
            echo -e "${GREEN}✅ Service is ready!${NC}"
            return 0
        fi
        echo -n "."
        sleep 2
    done
    echo -e "${RED}❌ Service not ready after 60 seconds${NC}"
    return 1
}

# Function to make API calls
api_call() {
    local method=$1
    local endpoint=$2
    local data=$3
    local expected_status=$4
    
    echo -e "${YELLOW}📡 Testing $method $endpoint${NC}"
    
    if [ -n "$data" ]; then
        response=$(curl -s -w "\n%{http_code}" -X "$method" \
            -H "Content-Type: application/json" \
            -H "X-Client-ID: $CLIENT_ID" \
            -d "$data" \
            "$BASE_URL$endpoint")
    else
        response=$(curl -s -w "\n%{http_code}" -X "$method" \
            -H "X-Client-ID: $CLIENT_ID" \
            "$BASE_URL$endpoint")
    fi
    
    http_code=$(echo "$response" | tail -n1)
    body=$(echo "$response" | sed '$d')
    
    if [ "$http_code" -eq "$expected_status" ]; then
        echo -e "${GREEN}✅ Success (HTTP $http_code)${NC}"
        echo "$body" | jq '.' 2>/dev/null || echo "$body"
    else
        echo -e "${RED}❌ Failed (HTTP $http_code, expected $expected_status)${NC}"
        echo "$body"
        return 1
    fi
    echo ""
}

# Ensure environment up for selected profile
echo -e "${YELLOW}🚀 Ensuring test environment (profile: ${PROFILE})...${NC}"
if curl -s -f "$BASE_URL/api/v1/health" >/dev/null 2>&1; then
  echo -e "${GREEN}✅ Service already running${NC}"
else
  case "$PROFILE" in
    softhsm)
      docker compose -f docker/compose/compose.yaml --profile softhsm up -d
      ;;
    cex)
      ENV_FILE=../env/cex.env docker compose -f docker/compose/compose.yaml --profile cex up -d
      ;;
    *)
      echo -e "${RED}❌ Unknown profile: ${PROFILE}${NC}" >&2
      exit 1
      ;;
  esac
  # Wait for service to be ready
  wait_for_service
fi

# Test 1: Health Check
echo -e "${YELLOW}🔍 Test 1: Health Check${NC}"
api_call "GET" "/api/v1/health" "" 200

# Test 2: List Keys (should be empty initially)
echo -e "${YELLOW}🔑 Test 2: List Keys${NC}"
api_call "GET" "/api/v1/keys" "" 200

# Test 3: Generate Key Pair
echo -e "${YELLOW}🔐 Test 3: Generate Key Pair${NC}"

# Create external unique key label (timestamp + random)
KEY_LABEL="TEST_API_KEY_$(date +%s)_$RANDOM$RANDOM"

generate_response=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "{\"curve\": \"secp256r1\", \"keyLabel\": \"$KEY_LABEL\"}" \
    "$BASE_URL/api/v1/keys/generate")

if echo "$generate_response" | jq -e '.keyLabel' > /dev/null 2>&1; then
    echo -e "${GREEN}✅ Key generation successful${NC}"
    echo "$generate_response" | jq '.'
    
    # Confirm key label
    RESP_LABEL=$(echo "$generate_response" | jq -r '.keyLabel')
    echo -e "${YELLOW}📝 Key label (requested -> response): $KEY_LABEL -> $RESP_LABEL${NC}"
else
    echo -e "${RED}❌ Key generation failed${NC}"
    echo "$generate_response"
    exit 1
fi

# Test 3.1: Duplicate Key Label (only for softhsm profile with DB enabled)
if [ "$PROFILE" = "softhsm" ]; then
  echo -e "${YELLOW}🧪 Test 3.1: Duplicate Key Label${NC}"
  dup_response=$(curl -s -w "\n%{http_code}" -X POST \
      -H "Content-Type: application/json" \
      -H "X-Client-ID: $CLIENT_ID" \
      -d "{\"curve\": \"secp256r1\", \"keyLabel\": \"$KEY_LABEL\"}" \
      "$BASE_URL/api/v1/keys/generate")

  dup_http_code=$(echo "$dup_response" | tail -n1)
  dup_body=$(echo "$dup_response" | sed '$d')

  if [ "$dup_http_code" -ne 200 ]; then
      echo -e "${GREEN}✅ Duplicate key label correctly rejected (HTTP $dup_http_code)${NC}"
  else
      echo -e "${RED}❌ Duplicate key label was accepted unexpectedly${NC}"
      echo "$dup_body"
      exit 1
  fi
else
  echo -e "${YELLOW}⏭️  Skipping duplicate label test for profile: ${PROFILE} (no DB-backed uniqueness)${NC}"
fi

# Test 4: List Keys (should now contain the generated key)
echo -e "${YELLOW}📋 Test 4: List Keys (after generation)${NC}"
api_call "GET" "/api/v1/keys" "" 200

# Test 5: Sign Payload
echo -e "${YELLOW}✍️ Test 5: Sign Payload (JSON)${NC}"
json_payload='{ "a":1, "b": {"y":2, "x":1}, "arr":[{"z":2},{"z":1}] }'
sign_data_json="{\"keyLabel\": \"$KEY_LABEL\", \"payload\": $json_payload }"
sign_response=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "$sign_data_json" \
    "$BASE_URL/api/v1/sign/payload")

if echo "$sign_response" | jq -e '.signature' > /dev/null 2>&1; then
    echo -e "${GREEN}✅ Signing successful${NC}"
    echo "$sign_response" | jq '.'
    
    # Extract values for verification test
    PUBLIC_KEY=$(echo "$sign_response" | jq -r '.publicKey')
    JSON_PAYLOAD=$(echo "$sign_response" | jq -r '.payload')
    SIGNATURE=$(echo "$sign_response" | jq -r '.signature')
else
    echo -e "${RED}❌ Signing failed${NC}"
    echo "$sign_response"
    exit 1
fi

# Test 6: Verify Signature (JSON)
echo -e "${YELLOW}✅ Test 6: Verify Signature (JSON)${NC}"
verify_data=$(jq -n --arg pk "$PUBLIC_KEY" --arg payload "$JSON_PAYLOAD" --arg sig "$SIGNATURE" '{publicKey:$pk,payload:$payload,signature:$sig}')
verify_response=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "$verify_data" \
    "$BASE_URL/api/v1/verify")

if echo "$verify_response" | jq -e '.valid' > /dev/null 2>&1; then
    VALID=$(echo "$verify_response" | jq -r '.valid')
    if [ "$VALID" = "true" ]; then
        echo -e "${GREEN}✅ Signature verification successful${NC}"
        echo "$verify_response" | jq '.'
    else
        echo -e "${RED}❌ Signature verification failed${NC}"
        echo "$verify_response"
        exit 1
    fi
else
    echo -e "${RED}❌ Verification request failed${NC}"
    echo "$verify_response"
    exit 1
fi

# Test 7: Verify Invalid Signature (JSON)
echo -e "${YELLOW}❌ Test 7: Verify Invalid Signature (JSON)${NC}"
invalid_verify_data=$(jq -n --arg pk "$PUBLIC_KEY" --arg payload "$JSON_PAYLOAD" --arg sig "invalid_signature_here" '{publicKey:$pk,payload:$payload,signature:$sig}')

echo -e "${YELLOW}✍️ Test 8: Sign String${NC}"
SIGN_STRING_PAYLOAD="Hello, CEX Signature Service!"
sign_string_body=$(jq -n --arg kl "$KEY_LABEL" --arg pl "$SIGN_STRING_PAYLOAD" '{keyLabel:$kl,payload:$pl}')
sign_string_resp=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "$sign_string_body" \
    "$BASE_URL/api/v1/sign/string")

if echo "$sign_string_resp" | jq -e '.signature' > /dev/null 2>&1; then
    echo -e "${GREEN}✅ Signing string successful${NC}"
    echo "$sign_string_resp" | jq '.'
    SIGNATURE_STR=$(echo "$sign_string_resp" | jq -r '.signature')
    PUBLIC_KEY_STR=$(echo "$sign_string_resp" | jq -r '.publicKey')
else
    echo -e "${RED}❌ Signing string failed${NC}"
    echo "$sign_string_resp"
    exit 1
fi

# Test 9: Verify Signature (STRING)
echo -e "${YELLOW}✅ Test 9: Verify Signature (STRING)${NC}"
verify_string_data=$(jq -n --arg pk "$PUBLIC_KEY_STR" --arg payload "$SIGN_STRING_PAYLOAD" --arg sig "$SIGNATURE_STR" '{publicKey:$pk,payload:$payload,signature:$sig}')
verify_string_response=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "$verify_string_data" \
    "$BASE_URL/api/v1/verify")

if echo "$verify_string_response" | jq -e '.valid' > /dev/null 2>&1; then
    VALID_STR=$(echo "$verify_string_response" | jq -r '.valid')
    if [ "$VALID_STR" = "true" ]; then
        echo -e "${GREEN}✅ String signature verification successful${NC}"
    else
        echo -e "${RED}❌ String signature verification failed${NC}"
        echo "$verify_string_response"
        exit 1
    fi
else
    echo -e "${RED}❌ String verification request failed${NC}"
    echo "$verify_string_response"
    exit 1
fi
invalid_verify_response=$(curl -s -X POST \
    -H "Content-Type: application/json" \
    -H "X-Client-ID: $CLIENT_ID" \
    -d "$invalid_verify_data" \
    "$BASE_URL/api/v1/verify")

if echo "$invalid_verify_response" | jq -e 'type=="object" and has("valid")' > /dev/null 2>&1; then
    VALID=$(echo "$invalid_verify_response" | jq -r '.valid // empty')
    if [ "$VALID" = "false" ]; then
        echo -e "${GREEN}✅ Invalid signature correctly rejected${NC}"
        echo "$invalid_verify_response" | jq '.'
    else
        echo -e "${RED}❌ Invalid signature incorrectly accepted${NC}"
        echo "$invalid_verify_response"
        exit 1
    fi
else
    echo -e "${RED}❌ Invalid verification request failed${NC}"
    echo "$invalid_verify_response"
    exit 1
fi

echo ""
echo -e "${GREEN}🎉 All tests passed successfully!${NC}"
echo "=================================="

# Optional: Stop test environment
read -p "Do you want to stop the test environment? (y/n): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${YELLOW}🛑 Stopping test environment...${NC}"
    docker compose -f docker/compose/compose.yaml down
    echo -e "${GREEN}✅ Test environment stopped${NC}"
else
    echo -e "${YELLOW}ℹ️ Test environment is still running${NC}"
    echo "To stop it manually: docker compose -f docker/compose/compose.yaml down"
fi 
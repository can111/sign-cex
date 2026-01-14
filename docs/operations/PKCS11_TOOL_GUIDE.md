# PKCS11-Tool Quick Guide

This guide shows how to validate PKCS#11 access with pkcs11-tool for on‑prem opencryptoki (local PKCS#11).

## opencryptoki (local PKCS#11)

Prereqs:
- Library: /usr/lib64/pkcs11/libopencryptoki.so (distro‑specific)
- Token created via pkcsconf (slot/label/PIN)

Checks & ops:
```bash
# Slots
yes | pkcs11-tool --module /usr/lib64/pkcs11/libopencryptoki.so --list-slots

# Mechanisms & login
pkcs11-tool --module /usr/lib64/pkcs11/libopencryptoki.so --slot <slot> --login --pin '<PIN>' --list-mechanisms | grep -E 'ECDSA|EC-KEY'

# Generate EC P-256
pkcs11-tool --module /usr/lib64/pkcs11/libopencryptoki.so --slot <slot> --login --pin '<PIN>' \
  --keypairgen --key-type EC:prime256v1 --label TEST_P256 --id 0101 --verbose

# Sign/Verify (raw ECDSA)
echo -n 'hello world' > msg.txt
openssl dgst -sha256 -binary msg.txt > msg.sha256
pkcs11-tool --module /usr/lib64/pkcs11/libopencryptoki.so --slot <slot> --login --pin '<PIN>' \
  --sign --mechanism ECDSA --id 0101 --input-file msg.sha256 --output-file sig.der
pkcs11-tool --module /usr/lib64/pkcs11/libopencryptoki.so --slot <slot> --login --pin '<PIN>' \
  --verify --mechanism ECDSA --id 0101 --input-file msg.sha256 --signature-file sig.der -v
```

Troubleshooting:
- `CKR_PIN_INVALID`: opencryptoki → correct PIN.
- `CKR_KEY_FUNCTION_NOT_PERMITTED`: ensure keys are generated with sign/verify attributes; verify policy.

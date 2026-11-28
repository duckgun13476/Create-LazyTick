"""Keep the scoped CLT periodic Vault identity alive on NAS111."""

import json
import sys
import time
import urllib.request
from pathlib import Path

TOKEN = Path('/run/clt-vault/clt-read-token')
URL = 'http://127.0.0.1:18200/v1/auth/token/renew-self'


def renew():
    request = urllib.request.Request(
        URL, data=b'{}', method='POST',
        headers={'X-Vault-Token': TOKEN.read_text(encoding='utf-8').strip(),
                 'Content-Type': 'application/json'},
    )
    with urllib.request.urlopen(request, timeout=10) as response:
        result = json.load(response)
    if not result.get('auth', {}).get('renewable'):
        raise ValueError('token not renewable')
    return int(result['auth']['lease_duration'])


if __name__ == '__main__':
    while True:
        try:
            ttl = renew()
            print('CLT Vault identity renewed; TTL seconds:', ttl, flush=True)
            time.sleep(min(43200, max(3600, ttl // 3)))
        except Exception as exc:
            print('CLT Vault identity renewal failed:', type(exc).__name__, file=sys.stderr, flush=True)
            time.sleep(3600)

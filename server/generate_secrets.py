#!/usr/bin/env python3
import secrets
import os
from pathlib import Path
p = Path(__file__).resolve().parent / '.env'
os.umask(0o077)
with p.open('x',encoding='ascii') as f:
    f.write('ADMIN_PASSWORD='+secrets.token_urlsafe(32)+'\n')
    f.write('DEVICE_TOKEN='+secrets.token_urlsafe(32)+'\n')
print('Created .env. Keep it private; use ADMIN_PASSWORD for web login and DEVICE_TOKEN in APK.')

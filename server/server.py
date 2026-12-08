#!/usr/bin/env python3
"""Single-device WoL command queue. Run behind an HTTPS reverse proxy."""
import base64
import hashlib
import hmac
import html
import json
import os
import re
import sqlite3
import time
import uuid
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs

TTL = 120
LEASE = 20
TOKEN_RE = re.compile(r'[A-Za-z0-9_-]{32,128}\Z')
ID_RE = re.compile(r'[0-9a-f]{32}\Z')


class Store:
    def __init__(self, path):
        self.path = path
        with self.tx() as db:
            db.execute('CREATE TABLE IF NOT EXISTS commands (id TEXT PRIMARY KEY, created REAL NOT NULL, state TEXT NOT NULL, lease REAL NOT NULL DEFAULT 0)')
            db.execute('CREATE TABLE IF NOT EXISTS gateway (id INTEGER PRIMARY KEY CHECK(id=1), seen REAL NOT NULL)')

    @contextmanager
    def tx(self):
        db = sqlite3.connect(self.path, timeout=5, isolation_level=None)
        db.row_factory = sqlite3.Row
        try:
            db.execute('BEGIN IMMEDIATE')
            yield db
            db.commit()
        except Exception:
            db.rollback()
            raise
        finally:
            db.close()

    @staticmethod
    def expire(db, now):
        db.execute("UPDATE commands SET state='expired' WHERE state IN ('queued','leased') AND created<=?", (now-TTL,))
        db.execute('DELETE FROM commands WHERE created<?', (now-86400,))

    def enqueue(self):
        now = time.time()
        with self.tx() as db:
            self.expire(db, now)
            active = db.execute("SELECT id FROM commands WHERE state IN ('queued','leased') LIMIT 1").fetchone()
            if active:
                return active['id']
            last = db.execute('SELECT created FROM commands ORDER BY created DESC LIMIT 1').fetchone()
            if last and now-last['created'] < 5:
                return None
            cid = uuid.uuid4().hex
            db.execute("INSERT INTO commands(id,created,state) VALUES(?,?,'queued')", (cid, now))
            return cid

    def poll(self):
        now = time.time()
        with self.tx() as db:
            self.expire(db, now)
            db.execute('INSERT OR REPLACE INTO gateway(id,seen) VALUES(1,?)', (now,))
            row = db.execute("SELECT id FROM commands WHERE state='queued' OR (state='leased' AND lease<=?) ORDER BY created LIMIT 1", (now,)).fetchone()
            if not row:
                return None
            db.execute("UPDATE commands SET state='leased',lease=? WHERE id=?", (now+LEASE,row['id']))
            return {'id': row['id']}

    def ack(self, cid, result):
        now = time.time()
        with self.tx() as db:
            self.expire(db, now)
            row = db.execute('SELECT state FROM commands WHERE id=?',(cid,)).fetchone()
            if not row or row['state'] not in ('leased', result):
                return False
            db.execute('UPDATE commands SET state=? WHERE id=?',(result,cid))
            db.execute('INSERT OR REPLACE INTO gateway(id,seen) VALUES(1,?)',(now,))
            return True

    def status(self):
        now = time.time()
        with self.tx() as db:
            self.expire(db, now)
            seen = db.execute('SELECT seen FROM gateway WHERE id=1').fetchone()
            row = db.execute('SELECT id,created,state FROM commands ORDER BY created DESC LIMIT 1').fetchone()
            age = max(0,int(now-seen['seen'])) if seen else None
            return age, dict(row) if row else None


def secure_equal(a, b):
    return hmac.compare_digest(a.encode('utf-8'), b.encode('utf-8'))


def page(age, row, csrf):
    gateway = '아직 접속하지 않음' if age is None else ('연결 최근 확인 · %d초 전' if age<=20 else '연결 확인 필요 · %d초 전') % age
    labels = {'queued':'명령 대기','leased':'기기에 명령 전달','sent':'매직 패킷 전송 완료','failed':'패킷 전송 실패','expired':'명령 만료'}
    state = labels.get(row['state'],'알 수 없음') if row else '아직 명령 없음'
    return f'''<!doctype html><html lang="ko"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="refresh" content="10"><title>Galaxy Win WoL</title>
<style>*{{box-sizing:border-box}}body{{background:#f2f3f5;color:#20242b;font-family:system-ui,sans-serif;margin:0;padding:24px}}main{{max-width:520px;margin:7vh auto;background:#fff;border:1px solid #ddd;border-radius:18px;padding:26px}}h1{{margin:0;color:#a50034;font-size:29px}}p{{line-height:1.6}}.label{{color:#5c626b;font-size:13px;margin:0}}.value{{font-weight:600;margin:5px 0 20px}}button{{display:block;width:100%;padding:16px;border:0;border-radius:10px;background:#a50034;color:white;font-size:18px;font-weight:bold;cursor:pointer}}small{{display:block;color:#616975;margin-top:18px;line-height:1.6}}a{{color:#a50034}}</style></head><body><main>
<h1>Galaxy Win WoL</h1><p>KT GIGA WiFi Wave 2 · 원격 전원 제어</p><hr><p class="label">GATEWAY</p><p class="value">{html.escape(gateway)}</p><p class="label">LAST COMMAND</p><p class="value">{html.escape(state)}</p>
<form method="post" action="/wake"><input type="hidden" name="csrf" value="{html.escape(csrf)}"><button type="submit">⏻ 컴퓨터 켜기</button></form><small>명령은 120초 뒤 만료됩니다. 전송 완료는 컴퓨터가 실제로 켜졌다는 뜻이 아닙니다. 10초마다 화면이 갱신됩니다. <a href="/">새로고침</a></small></main></body></html>'''.encode('utf-8')


def make_handler(store, admin_password, device_token):
    basic = 'Basic '+base64.b64encode(('admin:'+admin_password).encode('utf-8')).decode('ascii')
    bearer = 'Bearer '+device_token
    csrf = hmac.new(admin_password.encode(), b'wol-web-csrf-v1', hashlib.sha256).hexdigest()

    class Handler(BaseHTTPRequestHandler):
        server_version = 'WoLGateway/1.0'
        sys_version = ''

        def setup(self):
            super().setup()
            self.connection.settimeout(12)

        def log_message(self, fmt, *args):
            # Avoid recording Authorization or request bodies; do not log URLs.
            pass

        def reply(self, code, body=b'', content_type='text/plain; charset=utf-8', headers=()):
            self.send_response(code)
            self.send_header('Content-Type',content_type)
            self.send_header('Content-Length',str(len(body)))
            self.send_header('Cache-Control','no-store')
            self.send_header('X-Content-Type-Options','nosniff')
            self.send_header('X-Frame-Options','DENY')
            self.send_header('Referrer-Policy','no-referrer')
            self.send_header('Content-Security-Policy',"default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'")
            for key,value in headers:
                self.send_header(key,value)
            self.end_headers()
            if body:
                self.wfile.write(body)

        def json_reply(self, code, payload):
            self.reply(code,json.dumps(payload,separators=(',',':')).encode(),'application/json; charset=utf-8')

        def auth(self, api=False):
            if secure_equal(self.headers.get('Authorization',''),bearer if api else basic):
                return True
            self.reply(401,b'Unauthorized',headers=() if api else (('WWW-Authenticate','Basic realm="WoL Admin", charset="UTF-8"'),))
            return False

        def body(self):
            if self.headers.get('Transfer-Encoding'):
                raise ValueError('Unsupported encoding')
            length = int(self.headers.get('Content-Length','0'))
            if not 0 < length <= 4096:
                raise ValueError('Invalid length')
            data = self.rfile.read(length)
            if len(data)!=length:
                raise ValueError('Incomplete body')
            return data.decode('utf-8')

        def do_GET(self):
            if self.path != '/':
                self.reply(404,b'Not found'); return
            if not self.auth(): return
            try:
                age,row = store.status()
                self.reply(200,page(age,row,csrf),'text/html; charset=utf-8')
            except sqlite3.Error:
                self.reply(503,b'Database unavailable')

        def do_POST(self):
            if self.path not in ('/wake','/api/poll','/api/ack'):
                self.reply(404,b'Not found'); return
            api = self.path.startswith('/api/')
            if not self.auth(api): return
            try:
                raw = self.body()
                content_type = self.headers.get('Content-Type','').split(';')[0].strip().lower()
                if not api:
                    if content_type!='application/x-www-form-urlencoded':
                        self.reply(415,b'Invalid content type'); return
                    token = parse_qs(raw,max_num_fields=4).get('csrf',[''])[0]
                    if not secure_equal(token,csrf):
                        self.reply(403,b'CSRF check failed'); return
                    if store.enqueue() is None:
                        self.reply(429,b'Wait five seconds'); return
                    self.reply(303,headers=(('Location','/'),)); return
                if content_type!='application/json':
                    self.reply(415,b'Invalid content type'); return
                payload = json.loads(raw)
                if not isinstance(payload,dict): raise ValueError('Invalid JSON')
                if self.path=='/api/poll':
                    self.json_reply(200,{'command':store.poll()}); return
                cid,result = payload.get('id'),payload.get('result')
                if not isinstance(cid,str) or not ID_RE.fullmatch(cid) or result not in ('sent','failed'):
                    raise ValueError('Invalid ack')
                if not store.ack(cid,result):
                    self.json_reply(409,{'ok':False}); return
                self.json_reply(200,{'ok':True})
            except (ValueError, UnicodeError):
                self.reply(400,b'Bad request')
            except sqlite3.Error:
                self.reply(503,b'Database unavailable')
    return Handler


def main():
    admin = os.environ.get('ADMIN_PASSWORD','')
    token = os.environ.get('DEVICE_TOKEN','')
    if not TOKEN_RE.fullmatch(admin) or not TOKEN_RE.fullmatch(token) or secure_equal(admin,token):
        raise SystemExit('Set different random ADMIN_PASSWORD and DEVICE_TOKEN (32–128 URL-safe characters).')
    os.umask(0o077)
    store=Store(os.environ.get('WOL_DB','wol.sqlite3'))
    # Loopback only: terminate TLS at a trusted reverse proxy on the same host.
    port=int(os.environ.get('PORT','8787'))
    httpd=ThreadingHTTPServer(('127.0.0.1',port),make_handler(store,admin,token))
    print(f'WoL backend: 127.0.0.1:{port} (HTTPS reverse proxy required)',flush=True)
    httpd.serve_forever()

if __name__=='__main__':
    main()

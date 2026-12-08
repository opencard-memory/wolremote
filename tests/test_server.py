import base64
import http.client
import json
import re
import sys
import tempfile
import threading
import unittest
from pathlib import Path
from http.server import ThreadingHTTPServer
from urllib.parse import urlencode
from unittest.mock import patch

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'server'))
import server

class TestStore(unittest.TestCase):
    def test_expiration_and_lease(self):
        with tempfile.TemporaryDirectory() as d:
            s=server.Store(str(Path(d)/'db'))
            with patch('server.time.time',return_value=1000):
                cid=s.enqueue(); self.assertEqual(s.enqueue(),cid)
                self.assertEqual(s.poll(),{'id':cid});self.assertIsNone(s.poll())
            with patch('server.time.time',return_value=1021):
                self.assertEqual(s.poll(),{'id':cid})
            with patch('server.time.time',return_value=1121):
                self.assertIsNone(s.poll()); self.assertFalse(s.ack(cid,'sent'));self.assertEqual(s.status()[1]['state'],'expired')

class TestHTTP(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.store=server.Store(str(Path(self.temp.name)/'db'))
        self.web='Basic '+base64.b64encode(('admin:'+'a'*43).encode()).decode()
        self.device='Bearer '+'b'*43
        self.http=ThreadingHTTPServer(('127.0.0.1',0),server.make_handler(self.store,'a'*43,'b'*43))
        self.thread=threading.Thread(target=self.http.serve_forever,daemon=True);self.thread.start()
    def tearDown(self):
        self.http.shutdown();self.http.server_close();self.thread.join();self.temp.cleanup()
    def req(self,method,path,auth=None,body=None,ctype='application/json'):
        conn=http.client.HTTPConnection('127.0.0.1',self.http.server_port,timeout=3)
        headers={'Content-Type':ctype}
        if auth:headers['Authorization']=auth
        try:
            conn.request(method,path,body=body,headers=headers);r=conn.getresponse();return r.status,r.read().decode()
        finally:conn.close()
    def test_full_workflow(self):
        self.assertEqual(self.req('GET','/')[0],401)
        self.assertEqual(self.req('POST','/api/poll',self.web,'{}')[0],401)
        self.assertEqual(self.req('POST','/wake',self.device,'csrf=x','application/x-www-form-urlencoded')[0],401)
        code,doc=self.req('GET','/',self.web);self.assertEqual(code,200)
        csrf=re.search(r'name="csrf" value="([0-9a-f]+)"',doc).group(1)
        self.assertEqual(self.req('POST','/wake',self.web,'csrf=invalid','application/x-www-form-urlencoded')[0],403)
        self.assertEqual(self.req('POST','/wake',self.web,urlencode({'csrf':csrf}),'application/x-www-form-urlencoded')[0],303)
        code,out=self.req('POST','/api/poll',self.device,'{}');self.assertEqual(code,200)
        cid=json.loads(out)['command']['id'];self.assertEqual(len(cid),32)
        self.assertIsNone(json.loads(self.req('POST','/api/poll',self.device,'{}')[1])['command'])
        ack=json.dumps({'id':cid,'result':'sent'})
        self.assertEqual(self.req('POST','/api/ack',self.device,ack)[0],200)
        self.assertEqual(self.req('POST','/api/ack',self.device,ack)[0],200)
        self.assertIn('매직 패킷 전송 완료',self.req('GET','/',self.web)[1])
    def test_invalid_requests(self):
        self.assertEqual(self.req('POST','/api/ack',self.device,'{"id":"invalid","result":"sent"}')[0],400)
        self.assertEqual(self.req('POST','/api/poll',self.device,'[]')[0],400)
        self.assertEqual(self.req('POST','/api/poll',self.device,'x'*4097)[0],400)
        self.assertEqual(self.req('GET','/api/poll',self.device)[0],404)

if __name__=='__main__':unittest.main()

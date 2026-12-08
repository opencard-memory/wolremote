package kr.wol.galaxywin;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.HttpURLConnection;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

final class RemoteClient {
    private final Tls12Factory tls;
    RemoteClient() throws Exception { tls=new Tls12Factory(); }
    JSONObject request(Config c,String path,JSONObject body) throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(c.url+path).openConnection();
        try {
            if(conn instanceof HttpsURLConnection) ((HttpsURLConnection)conn).setSSLSocketFactory(tls);
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(8000); conn.setReadTimeout(8000);
            conn.setRequestMethod("POST"); conn.setDoOutput(true);
            conn.setRequestProperty("Authorization","Bearer "+c.token);
            conn.setRequestProperty("Content-Type","application/json; charset=utf-8");
            conn.setRequestProperty("Accept","application/json");
            byte[] bytes=body.toString().getBytes("UTF-8"); conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream out=conn.getOutputStream(); try {out.write(bytes);} finally {out.close();}
            int code=conn.getResponseCode();
            if(code!=200) throw new IOException("서버 HTTP "+code);
            InputStream in=conn.getInputStream();
            try {
                ByteArrayOutputStream result=new ByteArrayOutputStream(); byte[] buf=new byte[1024]; int n;
                while((n=in.read(buf))!=-1) { if(result.size()+n>8192) throw new IOException("서버 응답이 너무 큽니다."); result.write(buf,0,n); }
                return new JSONObject(new String(result.toByteArray(),"UTF-8"));
            } finally {in.close();}
        } finally {conn.disconnect();}
    }
}

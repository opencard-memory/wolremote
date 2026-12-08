package kr.wol.galaxywin;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Enables TLS 1.2 on API 16–19. Keeps platform certificate/hostname verification. */
final class Tls12Factory extends SSLSocketFactory {
    private final SSLSocketFactory delegate;
    Tls12Factory() throws Exception {
        SSLContext c=SSLContext.getInstance("TLSv1.2"); c.init(null,null,null); delegate=c.getSocketFactory();
    }
    private Socket secure(Socket s) { if(s instanceof SSLSocket) ((SSLSocket)s).setEnabledProtocols(new String[]{"TLSv1.2"}); return s; }
    @Override public String[] getDefaultCipherSuites(){return delegate.getDefaultCipherSuites();}
    @Override public String[] getSupportedCipherSuites(){return delegate.getSupportedCipherSuites();}
    @Override public Socket createSocket() throws IOException{return secure(delegate.createSocket());}
    @Override public Socket createSocket(Socket s,String host,int port,boolean close) throws IOException{return secure(delegate.createSocket(s,host,port,close));}
    @Override public Socket createSocket(String h,int p) throws IOException{return secure(delegate.createSocket(h,p));}
    @Override public Socket createSocket(String h,int p,InetAddress l,int lp) throws IOException{return secure(delegate.createSocket(h,p,l,lp));}
    @Override public Socket createSocket(InetAddress h,int p) throws IOException{return secure(delegate.createSocket(h,p));}
    @Override public Socket createSocket(InetAddress h,int p,InetAddress l,int lp) throws IOException{return secure(delegate.createSocket(h,p,l,lp));}
}

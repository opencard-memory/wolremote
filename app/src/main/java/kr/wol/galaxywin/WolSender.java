package kr.wol.galaxywin;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.io.IOException;

final class WolSender {
    static void requireWifi(Context context) throws IOException {
        ConnectivityManager cm=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo wifi=cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
        NetworkInfo active=cm.getActiveNetworkInfo();
        if(wifi==null || !wifi.isConnected() || active==null || active.getType()!=ConnectivityManager.TYPE_WIFI)
            throw new IOException("KT 공유기의 Wi-Fi 연결을 확인하세요.");
    }
    static void send(Context context,Config config) throws Exception {
        config.validateLan(); requireWifi(context);
        WifiManager wm=(WifiManager)context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        int ip=wm.getConnectionInfo().getIpAddress();
        if(ip==0) throw new IOException("Wi-Fi IP를 받지 못했습니다.");
        byte[] local=new byte[]{(byte)ip,(byte)(ip>>>8),(byte)(ip>>>16),(byte)(ip>>>24)};
        byte[] payload=MagicPacket.build(config.mac);
        InetAddress target=InetAddress.getByAddress(MagicPacket.ipv4(config.broadcast));
        DatagramSocket s=new DatagramSocket(null);
        try {
            s.setBroadcast(true); s.bind(new InetSocketAddress(InetAddress.getByAddress(local),0));
            for(int i=0;i<3;i++) {
                if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
                s.send(new DatagramPacket(payload,payload.length,target,config.port));
                if(i<2) Thread.sleep(120);
            }
        } finally { s.close(); }
    }
}

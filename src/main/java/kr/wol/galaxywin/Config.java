package kr.wol.galaxywin;

import android.content.Context;
import android.content.SharedPreferences;
import java.net.URI;

final class Config {
    final String mac, broadcast, url, token;
    final int port;
    final boolean boot;
    Config(String mac, String broadcast, int port, String url, String token, boolean boot) {
        this.mac=mac.trim(); this.broadcast=broadcast.trim(); this.port=port;
        this.url=url.trim().replaceAll("/+$", ""); this.token=token.trim(); this.boot=boot;
    }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("gateway",Context.MODE_PRIVATE); }
    static Config load(Context c) {
        SharedPreferences p=prefs(c);
        return new Config(p.getString("mac",""),p.getString("broadcast","172.30.1.255"),p.getInt("port",9),p.getString("url",""),p.getString("token",""),p.getBoolean("boot",false));
    }
    void validateLan() {
        MagicPacket.build(mac); MagicPacket.ipv4(broadcast);
        if (port<1 || port>65535) throw new IllegalArgumentException("UDP 포트는 1~65535입니다.");
    }
    void validateRemote() {
        validateLan();
        URI uri;
        try { uri=URI.create(url); } catch (Exception e) { throw new IllegalArgumentException("서버 주소 오류"); }
        if ((!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) || uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null || (uri.getRawPath()!=null && !uri.getRawPath().matches("(/[A-Za-z0-9_-]+)*")))
            throw new IllegalArgumentException("http(s)://도메인[:포트][/경로] 형식으로 입력하세요.");
        if (!token.matches("[A-Za-z0-9_-]{32,128}")) throw new IllegalArgumentException("32~128자의 서버 기기 토큰이 필요합니다.");
    }
    void save(Context c) {
        prefs(c).edit().putString("mac",mac).putString("broadcast",broadcast).putInt("port",port).putString("url",url).putString("token",token).putBoolean("boot",boot).apply();
    }
    static void status(Context c,String value) {
        prefs(c).edit().putString("status",value).putLong("statusTime",System.currentTimeMillis()).apply();
    }
}

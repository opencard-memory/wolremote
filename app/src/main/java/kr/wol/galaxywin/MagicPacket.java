package kr.wol.galaxywin;

import java.util.Arrays;

/** Pure Java: the standard 102-byte Wake-on-LAN payload. */
public final class MagicPacket {
    private MagicPacket() {}
    public static byte[] build(String input) {
        String mac = input.trim();
        if (!mac.matches("(?i)([0-9a-f]{12}|[0-9a-f]{2}(:[0-9a-f]{2}){5}|[0-9a-f]{2}(-[0-9a-f]{2}){5})"))
            throw new IllegalArgumentException("MAC 주소 형식이 잘못되었습니다.");
        mac = mac.replace(":", "").replace("-", "");
        byte[] address = new byte[6];
        for (int i = 0; i < 6; i++) address[i] = (byte) Integer.parseInt(mac.substring(i*2,i*2+2),16);
        if ((address[0] & 1) != 0 || mac.equals("000000000000"))
            throw new IllegalArgumentException("PC의 유선 랜카드 MAC 주소를 입력하세요.");
        byte[] data = new byte[102];
        Arrays.fill(data, 0, 6, (byte)0xff);
        for (int i = 6; i < data.length; i += 6) System.arraycopy(address,0,data,i,6);
        return data;
    }
    public static byte[] ipv4(String text) {
        String[] parts = text.trim().split("\\.",-1);
        if (parts.length != 4) throw new IllegalArgumentException("IPv4 주소를 입력하세요.");
        byte[] bytes = new byte[4];
        for (int i=0;i<4;i++) {
            if (!parts[i].matches("[0-9]{1,3}")) throw new IllegalArgumentException("IPv4 주소 오류");
            int x = Integer.parseInt(parts[i]);
            if (x > 255) throw new IllegalArgumentException("IPv4 주소 오류");
            bytes[i]=(byte)x;
        }
        return bytes;
    }
}

import kr.wol.galaxywin.MagicPacket;
import java.util.Arrays;
public class MagicPacketTest {
    public static void main(String[] args) {
        byte[] mac={(byte)0xAA,(byte)0xBB,(byte)0xCC,(byte)0xDD,(byte)0xEE,(byte)0xFF};
        byte[] data=MagicPacket.build("AA:BB:CC:DD:EE:FF");
        if(data.length!=102)throw new AssertionError("length");
        for(int i=0;i<6;i++)if(data[i]!=(byte)0xff)throw new AssertionError("sync");
        for(int i=6;i<102;i+=6)if(!Arrays.equals(mac,Arrays.copyOfRange(data,i,i+6)))throw new AssertionError("payload");
        if(!Arrays.equals(data,MagicPacket.build("aabbccddeeff"))||!Arrays.equals(data,MagicPacket.build("AA-BB-CC-DD-EE-FF")))throw new AssertionError("formats");
        for(String bad:new String[]{"AABB","GG:00:00:00:00:00","FF:FF:FF:FF:FF:FF","00:00:00:00:00:00"}) {
            try{MagicPacket.build(bad);throw new AssertionError("accepted invalid MAC");}catch(IllegalArgumentException expected){}
        }
        if(!Arrays.equals(MagicPacket.ipv4("172.30.1.255"),new byte[]{(byte)172,30,1,(byte)255}))throw new AssertionError("IPv4");
        try{MagicPacket.ipv4("172.30.1.256");throw new AssertionError("IPv4 invalid");}catch(IllegalArgumentException expected){}
        System.out.println("MagicPacket tests passed (102 bytes, sync, repetitions, validation).");
    }
}

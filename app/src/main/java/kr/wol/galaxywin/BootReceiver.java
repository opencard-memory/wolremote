package kr.wol.galaxywin;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && Config.prefs(c).getBoolean("enabled",false) && Config.load(c).boot) GatewayService.start(c);
    }
}

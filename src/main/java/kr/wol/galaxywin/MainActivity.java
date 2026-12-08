package kr.wol.galaxywin;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;

public class MainActivity extends Activity {
    private EditText mac,broadcast,port,url,token;
    private CheckBox boot;
    private TextView status;
    private Button test;
    private final Handler handler=new Handler();
    private final Runnable refresh=new Runnable(){public void run(){updateStatus();handler.postDelayed(this,1000);}};
    private int dp(int x){return (int)(getResources().getDisplayMetrics().density*x+0.5f);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(18),dp(16),dp(18),dp(22));scroll.addView(layout);setContentView(scroll);
        TextView header=new TextView(this);header.setText("Galaxy Win WoL");header.setTextSize(26);header.setTypeface(null,Typeface.BOLD);header.setTextColor(Color.rgb(150,12,45));layout.addView(header);
        TextView intro=new TextView(this);intro.setText("KT GIGA WiFi Wave 2 · 원격 전원 게이트웨이\nWi-Fi에 연결하고 먼저 로컬 WoL을 테스트하세요.");intro.setPadding(0,dp(8),0,dp(12));layout.addView(intro);
        Config c=Config.load(this);
        mac=field(layout,"PC 유선 LAN MAC 주소",c.mac,"AA:BB:CC:DD:EE:FF",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        broadcast=field(layout,"브로드캐스트 IPv4",c.broadcast,"172.30.1.255",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        port=field(layout,"UDP 포트",String.valueOf(c.port),"9",InputType.TYPE_CLASS_NUMBER);
        url=field(layout,"원격 HTTP/HTTPS 서버 (로컬 테스트는 비워도 됨)",c.url,"http://koreabrawl.duckdns.org/wol/",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        token=field(layout,"기기 인증 토큰",c.token,"서버 DEVICE_TOKEN",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        boot=new CheckBox(this);boot.setText("재부팅 후 원격 대기 자동 시작");boot.setChecked(c.boot);layout.addView(boot);
        button(layout,"설정 저장",new View.OnClickListener(){public void onClick(View v){try{read(false).save(MainActivity.this);toast("저장 완료");}catch(Exception e){toast(e.getMessage());}}});
        test=button(layout,"로컬 WoL 테스트 (매직 패킷 전송)",new View.OnClickListener(){public void onClick(View v){localTest();}});
        button(layout,"원격 대기 시작",new View.OnClickListener(){public void onClick(View v){try{Config c=read(true);c.save(MainActivity.this);Config.prefs(MainActivity.this).edit().putBoolean("enabled",true).commit();GatewayService.start(MainActivity.this);toast("원격 대기 시작");}catch(Exception e){Config.prefs(MainActivity.this).edit().putBoolean("enabled",false).apply();toast(e.getMessage());}}});
        button(layout,"원격 대기 중지",new View.OnClickListener(){public void onClick(View v){Config.prefs(MainActivity.this).edit().putBoolean("enabled",false).commit();stopService(new Intent(MainActivity.this,GatewayService.class));Config.status(MainActivity.this,"서비스 중지");updateStatus();}});
        status=new TextView(this);status.setTextIsSelectable(true);status.setPadding(0,dp(14),0,dp(12));layout.addView(status);
        TextView note=new TextView(this);note.setText("전송 성공은 컴퓨터 부팅을 보장하지 않습니다. 공유기 포트포워딩은 필요하지 않습니다. HTTP 사용 시 인증 토큰이 암호화되지 않습니다. HTTPS 권장. 구형 단말의 배터리와 발열을 주의하세요.");layout.addView(note);
    }
    private EditText field(LinearLayout l,String label,String value,String hint,int type){
        TextView t=new TextView(this);t.setText(label);t.setPadding(0,dp(8),0,0);l.addView(t);
        EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(type);e.setHint(hint);e.setText(value);l.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
    }
    private Button button(LinearLayout l,String title,View.OnClickListener listener){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(listener);l.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
    private Config read(boolean remote){
        int p;try{p=Integer.parseInt(port.getText().toString().trim());}catch(Exception e){throw new IllegalArgumentException("UDP 포트 오류");}
        Config c=new Config(mac.getText().toString(),broadcast.getText().toString(),p,url.getText().toString(),token.getText().toString(),boot.isChecked());c.validateLan();if(remote)c.validateRemote();return c;
    }
    private void localTest(){
        final Config c;try{c=read(false);c.save(this);}catch(Exception e){toast(e.getMessage());return;}
        test.setEnabled(false);
        new Thread(new Runnable(){public void run(){String msg;try{WolSender.send(getApplicationContext(),c);msg="로컬 매직 패킷 3회 전송 완료";}catch(Exception e){msg="전송 실패: "+e.getClass().getSimpleName()+" (Wi-Fi/IP 확인)";}final String m=msg;runOnUiThread(new Runnable(){public void run(){test.setEnabled(true);toast(m);}});}},"local-wol").start();
    }
    private void toast(String msg){Toast.makeText(this,msg==null?"설정을 확인하세요.":msg,Toast.LENGTH_LONG).show();}
    private void updateStatus(){
        if(status==null)return;android.content.SharedPreferences p=Config.prefs(this);long time=p.getLong("statusTime",0);
        status.setText("원격 서비스: "+(GatewayService.running?"실행 중":"중지")+"\n"+p.getString("status","아직 연결하지 않았습니다.")+(time==0?"":"\n"+DateFormat.getDateTimeInstance().format(new Date(time))));
    }
    @Override protected void onResume(){super.onResume();handler.post(refresh);}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}

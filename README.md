# Galaxy Win WoL 1.0

삼성 Galaxy Win (SHV-E500S) / KT GIGA WiFi Wave 2용 Wake-on-LAN 게이트웨이 소스 프로젝트. Java Android 앱과 Python 웹 제어 서버를 함께 제공합니다. 루팅, Termux, Google Play 서비스는 사용하지 않습니다.

## 1. 구성

```text
외부 브라우저 ── HTTPS ── 상시 실행 웹 서버 (VPS 등)
                              ↑ HTTPS 5초 간격 폴링
                    Galaxy Win (집 Wi-Fi에 연결)
                              ↓ UDP 매직 패킷 (3회)
                    KT 공유기 내부 LAN ── 유선 PC
```

- 집의 KT 공유기에는 포트포워딩/DDNS/공인 IP가 필요하지 않습니다. 서버가 외부에 있고 폰이 먼저 HTTPS로 접속합니다. CGNAT 환경에서도 일반적인 외부 HTTPS 연결이 가능하면 동작할 수 있습니다.
- 웹 서버는 켜려는 컴퓨터와 **다른 상시 실행 환경**에 있어야 합니다. 정적 HTML 호스팅만으로는 Python 백엔드를 실행할 수 없습니다. 기존 사이트에는 별도 WoL 서브도메인을 연결하는 것을 권장합니다.
- 명령은 단일 PC만 대상으로 합니다. 웹 서버는 MAC/IP를 지정하지 못하며, 앱 내부에서 저장한 값만 사용합니다.
- 전송 완료란 UDP 소켓 전송 성공으로, 실제 PC 부팅이나 원격 데스크톱 접속 가능 여부를 검증하지 않습니다.

## 2. Android 빌드

| 항목 | 값 |
|---|---|
| 모델 | SHV-E500S (Galaxy Win LTE) |
| minSdk | 16 (Android 4.1) |
| 예상 순정 OS | Android 4.2.2 / API 17 |
| targetSdk | 28 |
| compileSdk | 34 |
| 언어 | Java 8 문법, Android 기본 API만 사용 |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 |
| 빌드 JDK | 17 권장 |

### Android Studio (Windows / Linux)

1. ZIP을 풀고 Android Studio에서 `GalaxyWin-WoL` 폴더 (`settings.gradle`이 있는 위치)를 Open 합니다.
2. SDK Manager에서 Android SDK Platform 34, Build-Tools 34.0.0, Platform-Tools를 설치합니다.
3. Gradle JDK를 17로 설정합니다. Gradle Wrapper 바이너리는 이 프로젝트에 포함하지 않았으므로 Gradle 8.7 배포본을 설치한 후 IDE의 Gradle 설정에서 로컬 Gradle 8.7을 지정하거나 아래 명령을 이용하세요.
4. Gradle Sync 후 메뉴 Build → Generate App Bundles or APKs → Generate APKs (버전에 따라 Build APK(s))를 실행합니다.
5. 결과: `app/build/outputs/apk/debug/app-debug.apk`.

CLI (Android SDK와 Gradle 8.7이 설치된 환경, 프로젝트 루트에서):

```sh
gradle --no-daemon assembleDebug
```

원하는 경우 Gradle이 설치된 환경에서 `gradle wrapper --gradle-version 8.7`을 실행한 후 `./gradlew assembleDebug` (Windows `gradlew.bat assembleDebug`)를 사용할 수 있습니다.

### GitHub Actions (선택)

동봉된 `.github/workflows/build-apk.yml`은 GitHub 저장소에 프로젝트 파일을 올린 뒤 Actions → Build debug APK → Run workflow에서 APK를 생성하도록 구성했습니다. 완료 후 Artifacts의 `GalaxyWin-WoL-debug` ZIP을 받으면 됩니다. 저장소/Actions 환경 설정에 따라 권한이나 설치 조정이 필요할 수 있습니다. 실제 비밀번호, `.env`, 서명키는 업로드하지 마세요.

### 설치

갤럭시 Win에서 설정 → 보안 → 알 수 없는 출처 허용을 일시적으로 켜고, USB로 복사한 APK를 실행합니다. 설치 후 다시 끄세요. 또는 USB 디버깅을 켜고 `adb install -r app/build/outputs/apk/debug/app-debug.apk`를 실행합니다. 디버그 APK는 개인 테스트용입니다. 배포용은 본인 키로 release APK를 서명하세요.

## 3. PC 및 KT 공유기 설정 (원격 서버 없이 먼저 테스트)

1. PC를 KT 공유기와 유선 LAN으로 연결합니다. BIOS/UEFI에서 Wake on LAN 또는 PCIe Wake 활성화, ErP가 WoL을 차단하면 비활성화합니다.
2. Windows 장치 관리자 → 네트워크 어댑터 → 유선 랜카드 속성: 지원되는 경우 Wake on Magic Packet, 절전 해제 허용 및 매직 패킷만 허용을 켭니다. 종료 상태에서 안 되면 빠른 시작 끄기, 랜카드/BIOS의 S5 WoL 지원 여부 확인을 시도합니다.
3. Windows `ipconfig /all`에서 **유선 이더넷 물리적 주소**와 IPv4/서브넷 마스크를 확인합니다. Linux는 `ip link` / `ip -4 addr`와 `ethtool`을 이용합니다.
4. 갤럭시 Win을 KT 공유기의 일반 Wi-Fi에 연결합니다. 게스트 Wi-Fi/AP isolation/VLAN으로 인해 유선 PC에 접근하지 못하는 경우 일반 네트워크로 변경합니다. 모바일 데이터는 꺼두는 것을 권장합니다.
5. 앱에 아래 값을 입력합니다.

| 설정 | 예시 (실제 값으로 변경) |
|---|---|
| PC 유선 LAN MAC | AA:BB:CC:DD:EE:FF (예시, 실제 MAC 아님) |
| 브로드캐스트 IPv4 | 172.30.1.255 (172.30.1.0/24인 경우) |
| UDP 포트 | 9 |
| 원격 HTTPS 서버 | 비워도 로컬 테스트 가능 |
| 기기 인증 토큰 | 비워도 로컬 테스트 가능 |

KT 공유기 관리자 주소가 `172.30.1.254`인 경우에도 실제 서브넷 마스크를 확인하세요. 예를 들어 192.168.0.0/24에서는 192.168.0.255입니다. 브로드캐스트 주소는 IP와 마스크로 계산합니다. `255.255.255.255`는 제한 브로드캐스트로 장비에 따라 차단될 수 있으므로 실제 서브넷 브로드캐스트를 우선 사용합니다.

6. PC를 절전/종료한 뒤 앱의 **로컬 WoL 테스트**를 누릅니다. PC가 켜지는지 직접 확인하세요. 이 과정에 웹 서버는 필요하지 않습니다.
7. 폰 Wi-Fi 고급 설정에서 절전 중 Wi-Fi 유지를 '항상'으로 설정합니다. 앱은 foreground service, CPU partial wake lock, Wi-Fi lock을 사용합니다. 구형 펌웨어가 이를 무시하거나 서비스가 강제 종료되는 경우가 있습니다.

## 4. 원격 웹 제어 서버

외부에서 접근 가능한 VPS/호스팅/Linux 서버에 `server` 폴더를 복사합니다. Python 3.9+ 권장, 별도 pip 설치 필요 없음. 인터넷에 직접 Python 포트 8787을 노출하지 않습니다.

```sh
cd server
python3 generate_secrets.py
./run.sh
```

`generate_secrets.py`는 `.env`에 서로 다른 무작위 비밀번호/토큰을 생성합니다. 기존 `.env`를 덮어쓰지 않습니다. 파일의 값을 로컬 터미널에서 확인하고 타인과 공유하지 마세요.

- `ADMIN_PASSWORD`: 외부 웹 로그인용. 사용자 이름은 `admin`.
- `DEVICE_TOKEN`: 폰 앱에만 입력. 웹 관리자 비밀번호와 다릅니다.

서버는 `127.0.0.1:8787`로만 바인딩합니다. 외부 브라우저나 폰은 HTTPS 리버스 프록시로 접속해야 합니다. `server/Caddyfile.example`에 Caddy 설정 예제를 넣었습니다. 예:

```caddyfile
wol.example.com {
    tls {
        key_type rsa2048
    }
    reverse_proxy 127.0.0.1:8787
}
```

실제 도메인 DNS를 VPS IP에 연결하고 Caddy에 적용합니다. VPS의 HTTPS 443 및 인증서 발급에 필요한 포트/설정을 구성합니다. RSA 인증서는 구형 단말 호환성에 도움이 될 수 있지만 호환을 보장하지 않습니다. VPS 서버 운영/보안 관리 및 Python 프로세스의 상시 실행(systemd 등의 프로세스 관리)은 별도로 구성해야 합니다.

## 5. 원격 앱 설정과 이용

1. APK의 원격 HTTPS 서버 필드에 `https://wol.example.com`처럼 실제 주소를 입력합니다. 포트가 필요하면 `:443` 등의 형식으로 지정합니다. 경로/쿼리/HTTP 주소는 허용하지 않습니다.
2. `.env`의 `DEVICE_TOKEN`을 앱에 입력합니다. 필요하면 재부팅 자동 시작을 체크합니다.
3. **원격 대기 시작**을 누르고 상태가 `서버 연결 정상 · 명령 대기`로 표시되는지 확인합니다.
4. 외부 PC나 스마트폰의 모바일 데이터로 `https://실제도메인`에 접속하고 `admin` / `ADMIN_PASSWORD`로 로그인합니다.
5. **컴퓨터 켜기** 버튼을 누릅니다. 연결이 정상일 때 평소 5초 간격 폴링 후 폰이 명령을 수신하고 UDP 패킷을 3회 전송합니다. 장애 시 폴링 간격은 최대 60초까지 늘어납니다.
6. 브라우저는 10초마다 상태를 새로 불러옵니다. PC가 실제 켜졌는지는 직접 확인하세요. 명령은 120초 뒤 만료되며 미처리 명령은 중복 생성되지 않습니다. 네트워크 단절/응답 손실로 재전송될 가능성은 있습니다.
7. 폰에서 원격 대기 중지를 누르면 서비스가 종료됩니다. 자동 시작 체크 및 서비스 활성화 상태일 때 재부팅 후 시작을 시도합니다. 안드로이드 설정에서 강제 종료한 앱은 사용자가 다시 실행해야 할 수 있습니다.

## 6. Android 4.2.2 TLS 주의사항

Android API 16부터 TLS 1.2 소켓을 지원하지만 API 20 이전에는 기본 활성화가 아닙니다. 이 앱은 TLS 1.2를 명시적으로 활성화하며 시스템 인증서 검증과 호스트명 검증을 유지합니다. 서버의 인증서가 오래된 단말 신뢰 저장소에 없거나, TLS 암호군 및 인증서 체인이 호환되지 않을 수 있습니다. Caddy 예제도 실제 단말에서 검증하지 않았습니다.

- 폰의 날짜/시간, 서버 인증서 도메인, 전체 인증서 체인을 먼저 확인합니다.
- `SSLHandshakeException` 발생 시 단말이 신뢰하는 인증서 체인과 양측이 지원하는 TLS 1.2 암호군을 확인합니다. 필요한 경우 관리자 소유 CA를 안전하게 확인한 뒤 설치하거나 현대적인 별도 게이트웨이를 사용하세요.
- HTTP 우회, 모든 인증서 허용, 호스트명 검사 제거, TLS 1.0 허용은 구현하지 않았습니다.
- Android 4.2.2는 보안 지원 종료 OS입니다. 토큰은 앱 전용 SharedPreferences에 저장되지만 구형 OS 특성상 하드웨어 암호화 저장은 구현하지 않았습니다. 탈취 의심 시 토큰을 교체하세요. 오래된 배터리를 상시 충전할 경우 팽창/과열 여부를 확인하고 손상 배터리는 사용하지 마세요.

## 7. 프로젝트 구조 / API

```text
app/src/main/java/kr/wol/galaxywin/
  MainActivity.java    앱 설정 UI 및 로컬 테스트
  Config.java          저장 및 입력 검증
  MagicPacket.java     102바이트 패킷 생성
  WolSender.java       Wi-Fi UDP 전송
  GatewayService.java  원격 폴링, 잠금 및 백그라운드 실행
  RemoteClient.java    인증 HTTPS 요청
  Tls12Factory.java    TLS 1.2 지원
  BootReceiver.java    부팅 자동 시작
server/
  server.py             웹 UI 및 SQLite 명령 큐
  generate_secrets.py   무작위 비밀값 생성
  run.sh                서버 실행
  Caddyfile.example     HTTPS 프록시 예제
  .env                  실행 시 생성 (ZIP 미포함)
tests/                  패킷 / 웹 서버 테스트
.github/workflows/      APK 자동 빌드 설정
```

| 메서드 | 경로 | 인증 |
|---|---|---|
| GET | `/` | HTTP Basic admin (HTTPS 전용) |
| POST | `/wake` | HTTP Basic + CSRF 토큰 |
| POST | `/api/poll` | Bearer DEVICE_TOKEN, JSON `{}` |
| POST | `/api/ack` | Bearer DEVICE_TOKEN, JSON `{"id":"...","result":"sent"}` 또는 `failed` |

## 8. 테스트 현황

현재 제작 환경에서 Python 서버의 HTTP 통합 테스트(인증, CSRF, 명령 큐, ACK, 잘못된 요청) 2개와 큐 임대/만료 테스트 1개가 통과했습니다. Java 순수 패킷 테스트(102바이트, FF 헤더, MAC 반복, 잘못된 주소 검증)도 통과했습니다.

재실행:

```sh
python3 -m unittest discover -s tests -v
mkdir -p /tmp/wol-tests
javac -encoding UTF-8 -d /tmp/wol-tests app/src/main/java/kr/wol/galaxywin/MagicPacket.java tests/MagicPacketTest.java
java -cp /tmp/wol-tests MagicPacketTest
```

**미검증:** Android SDK/Gradle이 제작 환경에 없어 전체 APK 빌드/서명을 실행하지 않았습니다. 갤럭시 Win, KT 공유기, 실제 PC, VPS HTTPS 리버스 프록시, GitHub Actions 역시 실기기 또는 실제 환경에서 시험하지 못했습니다. 따라서 ZIP은 빌드용 소스 프로젝트이며 즉시 설치할 APK 바이너리가 아닙니다. 단일 PC/단일 폰을 전제로 하며, 실제 전원 상태 모니터링, 원격 종료, 원격 데스크톱 연결은 포함되지 않습니다.

참고 문서:
- https://developer.android.com/reference/javax/net/ssl/SSLSocket
- https://developer.android.com/build/releases/agp-8-5-0-release-notes
- https://www.samsung.com/sec/support/model/SHV-E500SRWSC/
- https://caddyserver.com/docs/caddyfile/directives/tls

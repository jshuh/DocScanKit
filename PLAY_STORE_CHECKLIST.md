# Google Play 출시 및 데이터 보안 체크리스트 (DocScanKit)

## 1. 스토어 등록 정보
- **앱 이름 (30자 이내)**: `신분증 사본 - 주민번호 가리기·앞뒤 A4`
- **간단한 설명 (80자 이내)**: `인터넷 권한 없이 기기 안에서만! 신분증 촬영, 주민번호 자동 가림, A4 1장 배치·용량 압축·팩스 전송까지 한 번에.`
- **핵심 검색어**: 신분증 사본, 주민번호 뒷자리 가리기, 신분증 앞뒤 한장, PDF 용량 줄이기, 모바일 팩스 신분증

### 자세한 설명 (초안)
- **로그인 없음 · 서버 전송 없음 · 인터넷 권한 없음**: 앱 자체가 인터넷 권한을 사용하지 않아 촬영한 신분증이 외부로 나갈 수 없습니다.
- **앞·뒤 한 번에 스캔 & 자동 가림**: 주민등록증·운전면허증(85.6×54mm) 규격 영역과 한국어 OCR을 이중으로 확인해 주민번호 뒷자리를 가립니다.
- **되살릴 수 없는 픽셀 덮어쓰기**: 박스를 얹는 방식이 아니라 픽셀을 직접 덮어써 저장합니다.
- **A4 실제 크기 배치 & 제출처 워터마크**: 앞면·뒷면을 A4 한 장에 실제 크기로 배치하고, 제출처·용도·날짜 워터마크를 넣습니다.
- **목표 용량 맞춤 & 팩스용 흑백**: 300KB 이하 / 1MB 이하 자동 압축 및 팩스 앱 전송용 고대비 흑백 PDF를 지원합니다.
- **구독 함정 없는 1회 결제**: 무료 3회 체험 후 ₩4,900 평생 이용권 한 번 결제(광고 없음).

> ⚠️ **문구 주의**: "법적으로 100% 안전", "자동 가림 100% 보장" 등 단정적 표현은 사용하지 않습니다.

---

## 2. Google Play 데이터 보안(Data Safety) 체크리스트
- **데이터 수집 여부**: **아니오 (수집하지 않음)**
  - 근거: `AndroidManifest.xml`에서 `INTERNET`, `ACCESS_NETWORK_STATE` 권한을 명시적으로 제거했으며, Firebase/Sentry/Adjust 등 분석·크래시 SDK를 포함하지 않습니다.
  - 카메라 촬영(ML Kit Document Scanner), 한국어 OCR, 마스킹, PDF/JPG 압축은 모두 기기 내부에서만 처리됩니다.
- **Play 결제**: Google Play Billing을 통한 인앱 상품(`docscankit_lifetime_unlock`) 구매 정보는 Google Play가 처리합니다.
- **화면 보안**: `FLAG_SECURE` 적용으로 최근 앱 미리보기 및 타 앱 캡처 차단, 내보내기 JPEG/PDF EXIF 메타데이터 제거.

---

## 3. 릴리즈 서명 및 AAB 빌드 방법
1. 업로드 키스토어 생성 (최초 1회):
   ```powershell
   keytool -genkey -v -keystore docscankit-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias docscankit
   ```
2. `F:\___HSY\DocScanKit\keystore.properties` 생성:
   ```properties
   storeFile=docscankit-release.jks
   storePassword=비밀번호
   keyAlias=docscankit
   keyPassword=비밀번호
   ```
3. Play Console 업로드용 AAB 및 릴리즈 APK 빌드:
   ```powershell
   .\gradlew.bat bundleRelease assembleRelease
   ```
4. Play Console → 수익 창출 → 인앱 상품에 **`docscankit_lifetime_unlock`** (`₩4,900`, 일회성 구매) 등록.

---

## 4. 스토어 그래픽 및 `PRIVACY_POLICY.html` 호스팅 안내
- **앱 아이콘**:
  - 프로젝트 내 `res/mipmap-anydpi-v26/ic_launcher.xml` 적응형 벡터 아이콘 적용 완료.
  - Play Console 업로드용 `512 × 512 px` PNG는 Android Studio **Image Asset Studio**에서 `ic_launcher`를 내보내 사용하세요.
- **그래픽 이미지 (Feature Graphic)**: `1024 × 500 px` PNG ("로그인·서버 전송 없음 · 신분증 앞뒤 A4 30초 완성" 배너).
- **휴대폰 스크린샷 (최소 2~4장, `1080 × 1920` 이상)**:
  - `1. 촬영(원터치 프리셋)` → `2. 가림 확인(드래그 편집)` → `3. A4 실제 크기·워터마크·팩스 전송` 화면 캡처.
- **`PRIVACY_POLICY.html` 무료 호스팅 방법**:
  1. GitHub 저장소의 `docs/privacy.html`로 `PRIVACY_POLICY.html`을 업로드한 뒤 **Settings → Pages → Deploy from branch** 활성화, 또는 **Cloudflare Pages**에 `PRIVACY_POLICY.html` 단일 파일 폴더를 드래그 앤 드롭 배포.
  2. 생성된 HTTPS URL(예: `https://<계정>.github.io/docscankit/privacy.html`)을 Play Console → **앱 콘텐츠 → 개인정보처리방침**에 입력.


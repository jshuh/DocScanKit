# DocScanKit Project Rules

## APK 무선 배포 규약 (`빌드해서 올려줘`)
- 사용자가 **`빌드해서 올려줘`** 라고 요청하면, 프로젝트의 디버그 APK를 압축하지 않고(`assembleDebug` 원본 `.apk`) 빌드한 뒤 Tailscale **`http://100.120.133.86:3000/install`** 경로로 무선 설치할 수 있게 배포하고, 완료 즉시 설치/다운로드 링크(**`http://100.120.133.86:3000/install`**)를 안내한다.

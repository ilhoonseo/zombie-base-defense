# Zombie Base Defense

픽셀 아트 스타일의 좀비 아포칼립스 거점 방어 게임 (Android, Kotlin + libGDX).

낮에는 폐허를 돌아다니며 자원을 모으고, 밤에는 몰려오는 좀비 웨이브로부터 거점을 지킵니다.
번 자원으로 벽과 무기를 강화해 하루하루 더 오래 버티는 게임입니다.

## 게임 방법

- **낮 (60초)**: 화면을 드래그하면 가상 조이스틱으로 이동합니다. 맵에 흩어진 상자를 주워 스크랩(자원)을 모으세요. 돌아다니는 좀비는 사거리 안에 들어오면 자동으로 사격합니다. 구급상자는 체력을 회복합니다.
- **밤**: 좀비가 사방에서 거점을 향해 몰려옵니다. 거점 HP가 0이 되거나 플레이어가 쓰러지면 게임 오버입니다. 웨이브를 전부 막으면 새벽이 됩니다.
- **업그레이드**: 새벽마다 스크랩으로 벽 HP, 무기 데미지, 연사 속도, 이동 속도를 강화하거나 거점을 수리할 수 있습니다.
- **저장**: 일차/스크랩/업그레이드/최고 기록이 자동 저장됩니다. 게임 오버 후 재시작하면 업그레이드는 유지됩니다.

> 게임 내 UI 문구는 현재 영어입니다. libGDX 기본 폰트에 한글 글리프가 없어서이며, 한글 폰트 적용은 로드맵에 있습니다.

## APK 받는 법 (GitHub Actions)

1. 이 레포의 **Actions** 탭으로 이동합니다.
2. 가장 최근의 **Build Android APK** 실행을 엽니다. (push 할 때마다 자동으로 빌드됩니다.)
3. 하단 **Artifacts**에서 `zombie-base-defense-debug-apk`를 다운로드합니다.
4. 압축을 풀어 나온 `android-debug.apk`를 안드로이드 폰에 설치합니다. (출처를 알 수 없는 앱 설치 허용이 필요할 수 있습니다.)

## 로컬 빌드

- Android Studio에서 이 폴더를 열고 `android` 모듈을 실행하면 됩니다.
- 커맨드라인: Gradle이 설치돼 있으면 `gradle wrapper`로 wrapper를 한 번 생성한 뒤
  `./gradlew :android:assembleDebug` 를 실행합니다.
  (wrapper jar는 바이너리 파일이라 레포에 포함하지 않았습니다. CI는 Gradle 8.7을 직접 사용합니다.)

## 프로젝트 구조

```
core/     게임 로직 (Kotlin + libGDX)
  src/main/kotlin/com/zombiebase/game/
    ZombieBaseGame.kt  게임 진입점
    GameScreen.kt      낮/밤/업그레이드/게임오버 페이즈와 전투
    PixelArt.kt        코드로 생성하는 픽셀 아트 스프라이트
    SaveData.kt        SharedPreferences 저장
android/  안드로이드 런처와 매니페스트
.github/workflows/build-apk.yml  push 시 debug APK 빌드 + artifact 업로드
```

픽셀 아트 에셋은 외부 이미지 없이 전부 코드(Pixmap)로 생성하므로 라이선스 문제가 없습니다.

## 기술 스택

- Kotlin 2.0.20, libGDX 1.12.1
- Android Gradle Plugin 8.5.2, Gradle 8.7, JDK 17
- compileSdk/targetSdk 34, minSdk 24

## 로드맵

- 한글 폰트 적용
- 생존자 동료 수집/배치, 터렛 건설
- 무기 종류 추가 (샷건, 저격총), 보스 좀비 패턴
- 농장/정수 시설 등 방치형 자원 생산
- 일일 퀘스트와 이벤트 웨이브
- 사운드 효과와 배경음악

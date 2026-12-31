# MyHikingLog

<img src="docs/brand/app-icon-acorn-1024.png" width="96" alt="도토리한알 앱 아이콘">

앱 이름: **도토리한알** (영어 기기: Acorn Log). 팝콘한알(MyMovieLog) 시리즈 두 번째 앱.

나만의 등산 기록 앱.
산 찾기 → 완등 기록 → 100대 명산 도토리 도장판 → 지도·통계로 확인.

| 앱 | 언어 / UI | 폴더 |
| --- | --- | --- |
| Android | Kotlin + Jetpack Compose (minSdk 26, targetSdk 36, AGP 8.13) | [`android/`](android/) |
| iOS | Swift + SwiftUI (Android 이후 이식 예정) | — |

앱 아이콘: 흰 바탕 위 실사 도토리 한 알 (Figma AI 생성, 팝콘한알과 같은 방식). 원본·다른 시안은 `docs/brand/`.

디자인: "도토리 숲" (크림 바탕, 이끼 초록 채움, 도토리 갈색 글자, 제목 글꼴 Jua, 라이트 테마).

## 진행 단계

| 단계 | 내용 | 상태 |
| --- | --- | --- |
| 1 | 기반: 프로젝트, 로그인, 디자인 시스템, 탭(홈·산 찾기·도장판·통계·프로필) | ✅ |
| 2-1 | 산 찾기: 100대 명산 검색, 지역·난이도·높이 필터, 상세 정보 | ✅ |
| 2-2 | 산 찾기: 산림청 산정보 API로 전체 산 검색, 사진 | ✅ |
| 3 | 완등 기록: 날짜·코스·소요 시간·날씨·동행·별점·한줄평 | ✅ |
| 4 | 도장판: 100대 명산 도토리 도장, 그 밖의 산, 읽기 전용 기록 화면 | ✅ |
| 5 | 지도: 도장판 → 다녀온 산 지도, 산 찾기 목록/지도 전환 (필터 결과 핀) | ✅ |
| 6 | 통계(연도별·전체, 계절·지역)와 등산 캘린더 | ✅ |
| 6-1 | 홈: 올해 완등·모은 도토리, 최근 완등 10개, 다음에 오를 산 추천 | ✅ |
| 7-0 | 오프라인 저장: 기기(Room)에 먼저 저장, 연결되면 자동으로 서버와 맞춤 | ✅ |
| 7 | 사진 첨부와 촬영: 기록당 5장, 첫 사진이 대표, 오프라인이면 연결될 때 올림 | ✅ |

## 실행 준비

1. [Supabase](https://supabase.com)에서 프로젝트를 만들고 Authentication에서 이메일 로그인 켜기.
   Google 로그인은 Redirect URL에 `myhiking://login-callback` 추가.
   SQL Editor에서 [`supabase/summit_records.sql`](supabase/summit_records.sql) 실행 (완등 기록 테이블, RLS).
   7-0 이전에 만든 프로젝트는 [`supabase/summit_records_offline_sync.sql`](supabase/summit_records_offline_sync.sql)을 한 번 실행 (`edited_at` 컬럼, 트리거 교체).
   사진용 [`supabase/summit_photos.sql`](supabase/summit_photos.sql)도 한 번 실행 (`photo_ids` 컬럼, 비공개 Storage 버킷 `summit-photos`, 내 폴더만 읽고 쓰는 정책).
   지도용 [`supabase/mountain_coords.sql`](supabase/mountain_coords.sql)도 실행하고, [`supabase/functions/geocode`](supabase/functions/geocode/index.ts)를 JWT 확인 없이 배포
   (`supabase functions deploy geocode --no-verify-jwt`). Edge Functions › Secrets에 `NAVER_MAP_CLIENT_ID`, `NAVER_MAP_CLIENT_SECRET`.
   계정 삭제용 [`supabase/functions/delete-account`](supabase/functions/delete-account/index.ts)도 같은 방식으로 배포 (`supabase functions deploy delete-account --no-verify-jwt`).
2. `android/local.properties.template`을 `android/local.properties`로 복사 후 값 채우기.
   `FOREST_API_KEY`(산 검색·사진): [공공데이터포털 산림청 산정보 서비스](https://www.data.go.kr/data/15058662/openapi.do) 활용신청 후 **일반 인증키(Decoding)**.
   `NAVER_MAP_CLIENT_ID`(지도): [네이버 클라우드 플랫폼](https://www.ncloud.com) › Maps › Application 등록 (Dynamic Map, Geocoding 체크, 패키지 `com.myhiking.log`) › 인증 정보의 Client ID.
3. Android Studio로 `android/` 폴더 열기.
4. 릴리스 빌드 서명(선택): `android/keystore.properties.template`을 `android/keystore.properties`로 복사 후 키 경로·비밀번호 채우기.
   파일이 없으면 릴리스 APK는 서명 없이 만들어짐. 키 파일(`.jks`)은 저장소 밖에 두고 비밀번호와 함께 따로 백업 (잃어버리면 스토어 앱 업데이트 불가).

- 키가 비어 있으면 앱은 뜨지만 로그인 안 됨. `FOREST_API_KEY`가 없으면 100대 명산만 검색, 사진 없음. `NAVER_MAP_CLIENT_ID`가 없으면 지도 자리에 "지도를 불러올 수 없어요".
- 키를 바꾸면 `./gradlew clean` 후 빌드 (BuildConfig에 이전 값이 남음).

## 산 데이터

100대 명산은 앱에 번들, 오프라인으로 읽음.

- 출처: [산림청 국립자연휴양림관리소 숲나들e 숲길 100대명산 정보](https://www.data.go.kr/data/15112801/fileData.do) (공공데이터포털, 이용허락범위 제한 없음)
- 원본 CSV: `data/source/top100_mountains_20250421.csv`
  (내려받은 파일 이름: `산림청 국립자연휴양림관리소_숲나들e 숲길 100대명산 정보_20250421.csv`)
- 앱용 JSON: `android/app/src/main/assets/top100_mountains.json`

포털은 새 버전이 올라오면 예전 파일을 내림 → JSON 재생성용으로 원본도 저장소에 둠.
새 CSV는 `data/source/top100_mountains_<날짜>.csv`로 넣고 변환 스크립트 재실행.

```sh
python3 tools/convert_top100.py \
  data/source/top100_mountains_20250421.csv \
  android/app/src/main/assets/top100_mountains.json
```

- HTML로 된 본문은 텍스트로 풀고, 산행 코스 표는 코스별 경로·소요 시간으로 분리.
- 변환 후 `./gradlew :app:testDebugUnitTest` → `Top100ParserTest`가 100곳 들어갔는지 확인.

공식 난이도는 29곳뿐. 나머지는 추천 코스 시간으로 계산해서 "예상 난이도"로 표시 (3시간 미만 초급, 5시간 미만 중급, 그 이상 상급).

### 산림청 산정보 API (100대 명산 밖의 산)

검색어가 있으면 [산림청 산정보 서비스](https://www.data.go.kr/data/15058662/openapi.do)(국내 산 4,700여 곳, XML)에서 다른 산도 검색.

- 산 목록 `mntInfoOpenAPI2`(`searchWrd`), 사진 `mntInfoImgOpenAPI2`(`mntiListNo`). 사진 파일 경로: `https://www.forest.go.kr/images/data/down/mountain/`.
- 100대 명산과 같은 산(이름 앞부분이 같고 시·도가 겹침)은 API 결과 대신 번들 데이터로 표시. "백운대" 검색 → 북한산.
- 같은 이름 산이 여러 지역에 있음(갈미봉 11곳) → 목록에 시·군까지 표시.
- API 산은 좌표·난이도·코스 없음, 높이 0인 곳도 있음 → 난이도·높이 옵션 선택 시 제외, 5단계 지도 핀 불가(좌표 출처 필요).
- 사진은 250×178 → 상세 화면에 작은 사진 줄로. 100대 명산 사진도 같은 API에서 찾음.
- 결과가 많으면(한 글자 검색 등) 앞 100곳만 받음.

### 텍스트 정리 (CSV, API 공통)

문장은 원문 그대로, 형식만 `data/SourceText.kt`에서 똑같이 정리.

- 문단·목록 줄바꿈 (CSV는 변환 스크립트가 공백 여러 칸을 줄바꿈으로 복원, API는 원래 줄바꿈)
- 마침표 뒤 띄어쓰기, 전각 기호·`ㆍ`·`->` 통일
- CSV 개요 앞 `[제목]`은 상세 화면 이름 아래에 따로 표시
- 코스 이름 띄어쓰기(`기타코스1` → `기타 코스 1`), 코스 경로 `-` → `→`
- `ForestMountainParserTest`는 실제 응답을 저장한 `android/app/src/test/resources/forest/`를 읽음.

## 완등 기록

기기의 Room DB에 먼저 저장하고, WorkManager가 인터넷이 연결되면 Supabase `summit_records` 테이블과 맞춤. 화면은 항상 Room을 읽음.

- 인터넷이 없어도 저장·수정·삭제 가능. 아직 못 보낸 기록 수는 프로필에 표시.
- 동기화: 못 보낸 기록을 먼저 올리고, 마지막으로 받은 `updated_at` 이후 바뀐 기록만 받음.
- 같은 기록을 두 기기에서 고치면 나중에 고친 쪽이 이김. 앱이 고친 시각을 `edited_at`으로 보내고, 서버 트리거가 더 오래된 수정은 무시.
- 삭제는 `deleted_at`만 채움 (다른 기기가 받아 가서 지우도록).
- id(UUID)는 앱에서 만듦.
- 로그아웃하면 이 기기의 기록을 지움. 못 보낸 기록이 있으면 먼저 경고.

### 사진

- 기록당 최대 5장. 카메라로 찍기, 갤러리에서 고르기(Photo Picker, 권한 없음). 첫 사진이 대표 → 홈 최근 완등 카드.
- 고르는 즉시 긴 변 1600px, JPEG 85로 줄여 앱 폴더(`files/summit_photos/<id>.jpg`)에 저장. 카메라 회전(EXIF) 반영, 위치 같은 EXIF는 버려짐. 6000px 사진 → 150~250KB.
- 순서는 기록의 `photo_ids`(배열)로 저장. 편집 화면에서 길게 눌러 끌어서 바꿈 (TalkBack은 앞으로/뒤로 옮기기 동작).
- Storage 경로 `summit-photos/<user_id>/<photo_id>.jpg`. 동기화할 때 사진을 먼저 올리고 기록을 보냄 → 다른 기기가 파일 없는 id를 받지 않음.
- 기록에서 빼거나 기록을 지운 사진은 동기화 끝에 Storage와 기기에서 삭제. 다른 기기 사진은 동기화 때 내려받음 (실패하면 다음 동기화에 다시).
- 편집을 저장하지 않고 나가면 새로 넣은 사진 파일은 지움. 앱이 강제 종료돼 남은 파일은 하루 뒤 동기화 때 정리.
- 사진 상태(`summit_photos` 테이블, 기기 전용): 올렸는지(`uploaded`), 빠졌는지(`removed`).
- 산 이름·높이·시·도는 기록에 같이 저장. API 산은 나중에 id로 다시 찾을 수 없어서.
- 100대 명산은 추천 코스를 칩으로 골라 코스·소요 시간을 채울 수 있음.
- 기록 카드는 코스 없이 한줄평 한 줄만 표시. 카드를 누르면 읽기 전용 기록 화면, 수정은 그 화면의 연필 버튼.
- 산 찾기 화면에서 API 산 상세를 연 채 앱이 종료됐다가 돌아오면 기록 화면에 "기록을 찾을 수 없어요"가 뜸 (검색 결과가 메모리에만 있음).

## 도장판

100대 명산마다 도장 한 칸. 기록이 있으면 숲색 도장, 없으면 점선 칸. 2번 이상 오른 산은 도장 위에 횟수 배지.

- 기록의 `mountain_id`로 100대 명산과 맞춤. 따로 저장하는 데이터는 없음.
- 필터: 전체 / 받은 도장 / 아직. 넓은 화면은 왼쪽 패널(진행률, 다음 목표, 필터) + 오른쪽 도장.
- 100대 명산 밖의 산은 진행률 아래 "그 밖의 산 N곳" 줄 → 목록(최근에 오른 순).
- 도장 → 산 상세 → 내 완등 기록 → 읽기 전용 기록 화면.
- API 산은 앱을 다시 켜면 메모리에 없으므로 산 이름으로 다시 검색해서 상세를 엶. 이름 검색 결과에 같은 id가 없으면 "산 정보를 불러오지 못했어요".

## 지도

네이버 지도 SDK (`MapView`를 Compose에 직접 붙임). 지도 두 곳:

- 산 찾기: 헤더의 목록/지도 전환. 지금 필터(검색어·지역·난이도·높이) 결과 전체를 점 핀으로, 아래 가로 카드와 연동. 넓은 화면은 왼쪽 목록 + 오른쪽 지도.
- 도장판 → 지도 버튼 → 다녀온 산 지도: 100대 명산(다녀온 곳 초록 도토리 핀, 아직은 흰 핀) + 기록이 있는 그 밖의 산.

핀 묶음은 최소로. 화면에서 핀이 실제로 겹칠 때만 하나로 묶고 위에 개수(도장판은 "다녀온 곳/묶인 산"), 지역이 보일 만큼 확대하면 묶지 않음. 이름은 겹치지 않는 곳에만.

좌표:

- 100대 명산은 번들 데이터의 좌표.
- 산림청 API 산은 좌표가 없어서 주소로 찾음 (네이버 Geocoding). Secret을 앱에 넣지 않으려고 Supabase Edge Function `geocode`가 대신 호출하고, 결과는 `mountain_coords`에 저장 (주소가 같으면 다시 안 찾음).
- 주소가 "시·군·면" 수준이라 핀은 정상이 아니라 그 지역 중심쯤. 도장판 지도 카드에 안내 문구.
- 못 찾은 산은 지도에서 빠지고 개수만 안내 ("N곳은 위치를 못 찾았어요").
- 그 밖의 산 기록에는 주소가 없어서, 지도를 열 때 산 이름으로 다시 검색해 주소를 얻음.

## 통계 · 캘린더

기록(`summit_records`)만으로 계산. 따로 저장하는 데이터는 없고, 그 밖의 산도 포함.

- 연도 칩: 기록이 있는 연도 + 전체. 처음엔 올해 (올해 기록이 없으면 가장 최근 연도).
- 완등: 큰 숫자는 오른 산 수(같은 산은 1곳), 아래에 기록 횟수. 작년 기록이 있으면 "작년보다 N곳 더/적어요".
- 오른 높이 합: 기록마다 그 산 높이를 더함 (같은 산 두 번 = 두 번). 높이를 모르는 산은 빠짐. 에베레스트 8,849m 기준 몇 번인지.
- 계절별: 기록 횟수. 3~5월 봄, 6~8월 여름, 9~11월 가을, 12~2월 겨울 (1·2월은 같은 해 겨울).
- 지역별: 산 찾기 지역 칩과 같은 6개 묶음, 오른 산 수. 두 지역에 걸친 산은 각 지역에 1곳씩.
- 넓은 화면은 카드 3장(+ 모은 도토리, 전체 기간) 한 줄 + 그래프 2개 나란히.

등산 캘린더는 홈 위쪽 달력 버튼. 산에 오른 날은 산 모양, 날짜를 누르면 그날 기록 카드 → 읽기 전용 기록 화면. 처음엔 이번 달의 가장 최근 기록 날짜가 선택됨.

## 홈

- 위쪽: "도토리한알" 제목과 등산 캘린더 버튼, 그 아래 인사 문구.
- 카드: 올해 완등(오른 산 수 · 기록 횟수, 누르면 통계), 모은 도토리(누르면 도장판).
- 최근 완등: 가로로 넘기는 카드 최대 10개. "전체 보기"는 완등 기록 목록(예전 홈 목록). 7단계에서 카드 그림 자리에 첫 사진.
- 다음에 오를 산: 아직 안 간 100대 명산 4곳.
  - 가장 최근 기록의 산에서 가까운 2곳 ("청계산에서 6km", 직선 거리). 그 밖의 산이면 주소로 찾은 좌표(5단계)를 쓰고, 받아오는 동안은 계절 산만, 끝내 못 찾으면 가장 최근에 오른 100대 명산 기준.
  - 지금 계절에 맞는 2곳. 선정 이유·개요에 봄 철쭉·진달래·벚꽃 / 여름 계곡·폭포 / 가을 단풍·억새 / 겨울 상고대·눈꽃·설경이 들어간 산. 여름은 추천 코스가 짧은 순.
  - 기록이 없으면 계절 산만, 100곳을 다 오르면 가 본 산도 포함(방금 오른 산만 빼고).
- 넓은 화면(내비게이션 레일을 뺀 폭 680dp 이상)은 왼쪽 최근 완등 + 추천, 오른쪽 요약 패널. 폴드 세로는 폰 배치. 추천은 폭 600dp부터 2열.

## 계정 삭제

프로필 › 로그아웃 아래 "계정 삭제". 확인 창에서 지워질 기록·사진 개수를 보여주고, 되돌릴 수 없다고 한 번 더 알림.

- Edge Function `delete-account`가 호출한 사람을 확인한 뒤 Storage `summit-photos/<user_id>/` 사진을 모두 지우고 계정(auth user)을 삭제. 완등 기록은 `ON DELETE CASCADE`로 같이 지워짐.
- 사진을 다 지운 뒤에만 계정을 지움 → 중간에 실패해도 다시 시도하면 이어서 지움.
- 서버 삭제가 성공해야 기기 데이터(Room, 사진 파일)를 지우고 로그아웃. 실패하면(인터넷 없음 등) 아무것도 지우지 않고 "다시 시도" 안내.
- 아직 못 보낸 기록도 같이 사라짐 (확인 창 문구에 포함).
- 화면을 벗어나도 삭제 요청은 앱 범위에서 끝까지 진행.

## 약관 및 정책

프로필 아래 "약관 및 정책" 목록. 로그인하지 않아도 보임. 항목은 [`PolicySection.kt`](android/app/src/main/java/com/myhiking/log/presentation/profile/PolicySection.kt)의 `policyItems`에 줄을 더하면 늘어남.

- 개인정보처리방침: [`docs/privacy.html`](docs/privacy.html)을 GitHub Pages(`develop` 브랜치 `docs/`)로 공개 → `https://hilee-hi.github.io/MyHikingLog/privacy.html`, 영어는 `#en`. 브라우저로 열림.
- 계정 삭제 안내(Play Console 계정 삭제 URL): [`docs/delete-account.html`](docs/delete-account.html). 앱 없이 메일로 요청하는 방법 포함.
- 오픈소스 라이선스: 목록 → 전문. 라이선스 원문은 `res/raw`, 네이버 지도 SDK 고지는 SDK에 들어 있는 `navermap-sdk/LICENSE`, `NOTICE`를 그대로 읽음. 라이브러리를 추가하면 [`OpenSourceLicenses.kt`](android/app/src/main/java/com/myhiking/log/presentation/profile/license/OpenSourceLicenses.kt)에도 추가.
- 기기 백업(`allowBackup`)과 기기 간 이전(`data_extraction_rules.xml`)은 끔. 기록은 서버에서 다시 받아옴.

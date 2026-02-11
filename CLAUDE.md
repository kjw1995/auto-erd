# Auto ERD Generator - Project Guide

## Overview
데이터베이스 스키마를 분석하여 Mermaid 형식 ERD를 자동 생성하는 Spring Boot 웹 애플리케이션.
DB 직접 연결, SQL 파일 업로드, SQL 텍스트 입력 3가지 방식을 지원하며, SPA 형태의 다크 테마 UI를 제공한다.

## Tech Stack
- **Backend**: Spring Boot 3.4.2, Java 17, Gradle 8.12
- **Frontend**: Thymeleaf + Vanilla JS (SPA), Mermaid.js v11 (dark theme), jsPDF 2.5.2
- **SQL Parser**: JSqlParser 4.9 + regex fallback
- **DB Drivers**: MySQL, PostgreSQL, Oracle, MariaDB, MSSQL
- **API Docs**: SpringDoc OpenAPI 2.8.4 (Swagger UI)
- **Toolchain**: Foojay Toolchain Resolver (자동 JDK 다운로드)

## Build & Run

```bash
# 빌드 (Windows - 시스템 JDK가 8이므로 JAVA_HOME 명시 필수)
cmd /c "cd /d C:\Users\TNC\Desktop\KJW\auto-erd\auto-erd && set JAVA_HOME=C:\Users\TNC\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2 && gradlew.bat build -x test --quiet"

# 실행
cmd /c "cd /d C:\Users\TNC\Desktop\KJW\auto-erd\auto-erd && set JAVA_HOME=C:\Users\TNC\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2 && gradlew.bat bootRun"
```

- **Server Port**: 9091
- **Swagger UI**: http://localhost:9091/swagger-ui.html
- **Web UI**: http://localhost:9091/

## Project Structure

```
src/main/java/com/example/autoerd/
├── AutoErdApplication.java              # Main entry
├── controller/
│   ├── ErdApiController.java            # REST API (/api/erd/**)
│   └── ErdViewController.java           # Thymeleaf view (/)
├── service/
│   ├── SchemaReader.java                # DB 스키마 읽기 인터페이스
│   ├── JdbcSchemaReader.java            # JDBC 기반 스키마 읽기 구현체
│   ├── SchemaReaderFactory.java         # DB 타입별 SchemaReader 팩토리
│   ├── SqlDdlParser.java               # SQL DDL 파싱 (JSqlParser + regex)
│   ├── MermaidErdGenerator.java         # Mermaid ER 다이어그램 코드 생성
│   ├── ErdService.java                  # ERD 생성 비즈니스 로직
│   └── ErdProjectService.java           # 프로젝트 CRUD (인메모리 ConcurrentHashMap)
├── config/
│   ├── SwaggerConfig.java               # OpenAPI 설정
│   └── GlobalExceptionHandler.java      # 전역 예외 처리
├── dto/
│   ├── DatabaseConnectionRequest.java   # DB 연결 요청 DTO
│   ├── ColumnInfo.java                  # 컬럼 정보
│   ├── TableInfo.java                   # 테이블 정보
│   ├── RelationshipInfo.java            # 관계 정보
│   ├── ErdResult.java                   # ERD 결과 (tables, relationships, mermaidCode)
│   └── ErdProject.java                  # 프로젝트 엔티티
└── enums/
    └── DatabaseType.java                # DB 타입 enum (MYSQL, POSTGRESQL, ORACLE, MARIADB, MSSQL)

src/main/resources/
├── application.yml                      # 서버 포트 9091, Thymeleaf 캐시 off
├── templates/index.html                 # SPA 메인 (HTML + 전체 JS 인라인)
└── static/css/style.css                 # 다크 테마 CSS (CSS custom properties)
```

## Key Architecture Decisions

### Backend
- **인메모리 저장소**: `ErdProjectService`는 `ConcurrentHashMap`으로 프로젝트 관리 (영속화 없음, 서버 재시작 시 초기화)
- **SQL 파싱 이중화**: JSqlParser로 1차 시도 → 실패 시 regex fallback으로 CREATE TABLE 파싱
- **JDBC 메타데이터**: `DatabaseMetaData`로 테이블/컬럼/FK 정보 추출
- **Mermaid 코드 생성**: `MermaidErdGenerator`가 erDiagram 형식 코드 생성 (compact 모드: PK/FK만)

### Frontend (index.html - SPA)
- **모든 JS가 index.html 인라인**: 별도 JS 파일 없음, `<script>` 블록에 전체 로직
- **Mermaid 다크 테마**: `mermaid.initialize({ theme: 'dark' })` 사용
- **CSS Transform 기반 Pan/Zoom**: `translate(x, y) scale(s)` 변환, 커서 중심 줌
- **줌 범위**: `ZOOM_MIN = 0.02`, `ZOOM_MAX = 20`
- **미니맵**: SVG → Canvas 축소 렌더링, `getBBox()` 정확한 크기 측정, 뷰포트 최소 크기 10px 보장
- **PDF 다운로드**: SVG → base64 → Image → Canvas → jsPDF pipeline (html2canvas 미사용)
  - jsPDF 동적 로딩: jsdelivr CDN → unpkg fallback → 실패 시 SVG 다운로드
  - PDF용 SVG는 흰 배경 + 라이트 스타일 인라인 적용
- **커스텀 뷰 시스템**: 프로젝트당 최대 10개 뷰, 폴더형 탭 UI
  - `customViews`: `{ projectId: [{ id, name, tables: { tableName: {x,y} } }] }`
  - `activeViewId`: `null`=ERD 뷰, `'v-xxx'`=커스텀 뷰
- **테이블 강조**: 선택 테이블 + 연관 테이블 하이라이트, 나머지 dim 처리
- **워크스페이스**: 드래그 가능한 카드 UI, 관계선 edge-clipping 알고리즘

### CSS (style.css - Dark Theme)
- **CSS Custom Properties**: `:root` 변수로 다크 색상 체계 통일
  - 배경: `--bg-deepest: #080b14` ~ `--bg-hover: #334155`
  - 텍스트: `--text-bright: #f1f5f9` ~ `--text-dim: #64748b`
  - 액센트: `--accent: #6366f1` (인디고 계열)
- **캔버스 배경**: `#0a0e1a` + 블루 도트 그리드 (`radial-gradient`)
- **모달만 라이트**: 입력 폼 가독성을 위해 모달은 `#fff` 유지
- **강조 색상**: 핑크 `#f472b6` (관계선), glow 효과 (선택 엔티티)

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/erd/generate` | DB 연결로 ERD 생성 |
| POST | `/api/erd/generate/files` | SQL 파일로 ERD 생성 (다중 파일) |
| POST | `/api/erd/generate/sql` | SQL 텍스트로 ERD 생성 |
| GET | `/api/erd/projects` | 프로젝트 목록 조회 |
| GET | `/api/erd/projects/{id}` | 프로젝트 상세 조회 |
| DELETE | `/api/erd/projects/{id}` | 프로젝트 삭제 |

## UI Features
1. **사이드바**: 프로젝트 목록, 접기/펼기
2. **ERD 뷰**: Mermaid 렌더링, 무한 팬/줌, 커서 중심 줌
3. **미니맵**: 우하단, 클릭/드래그 네비게이션, 전체 보기 버튼
4. **테이블 목록 패널**: 검색, 클릭 시 해당 테이블로 이동 + 강조
5. **커스텀 뷰 탭**: 폴더형 탭, "+" 추가, 더블클릭 이름 변경, 삭제
6. **PDF 다운로드**: 진행률 표시, 취소 기능, jsPDF 동적 로딩
7. **코드 복사**: Mermaid 코드 클립보드 복사
8. **모달**: DB 연결 / SQL 파일 / SQL 입력 탭

## Conventions
- 한국어 UI 텍스트 (토스트 메시지, 버튼 라벨 등)
- Lombok 사용 (`@Builder`, `@Data`, `@RequiredArgsConstructor` 등)
- REST API는 `ResponseEntity` 래핑
- 프론트엔드 코드는 index.html 단일 파일에 인라인 JS
- CSS는 style.css 단일 파일, CSS custom properties 기반 다크 테마
- CDN 의존성: Mermaid (jsdelivr), jsPDF (jsdelivr + unpkg fallback)

## Known Limitations
- 프로젝트 데이터 인메모리 저장 (서버 재시작 시 초기화)
- 커스텀 뷰 데이터 클라이언트 메모리 저장 (새로고침 시 초기화)
- 대규모 ERD (수백 테이블) 렌더링 시 Mermaid 성능 이슈 가능

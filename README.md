# Bloblo 🤖

> IT 기술 블로그를 자동으로 수집하고, Ollama AI로 요약하여 Slack으로 전송하는 알림 봇

![슬랙 봇:  블로블로](slack0.png)
---

## 📋 프로젝트 개요

Bloblo는 등록된 기술 블로그에서 새 게시글을 주기적으로 크롤링하고,  
[Ollama](https://ollama.com/) 로컬 LLM을 통해 요약한 뒤 Slack 채널에 자동으로 알림을 보내는 Spring Boot 애플리케이션입니다.

### MVP 주요 기능

| 기능 | 설명 |
|------|------|
| 🕷️ 블로그 크롤링 | RSS 피드 및 HTML 페이지 크롤링 지원 |
| 🧠 AI 요약 | Ollama 로컬 LLM을 통한 게시글 자동 요약 |
| 💬 Slack 알림 | 새 게시글 감지 시 지정 Slack 채널에 알림 전송 |
| ⏰ 자동 스케줄링 | 매일 00:00, 07:00, 14:00, 21:00 자동 실행 |
| 🔗 수동 실행 API | REST API를 통한 수동 배치 실행 지원 |

---

## 🛠️ 기술 스택

- **Language**: Kotlin 2.x + JVM 21
- **Framework**: Spring Boot 4.x
- **ORM**: jOOQ 3.19 (Kotlin Code Generator)
- **Database**: PostgreSQL 16
- **Migration**: Flyway
- **AI**: Ollama (Local LLM)
- **Web Scraping**: Jsoup, ROME (RSS)
- **Notification**: Slack API Client
- **Build**: Gradle (Kotlin DSL)
- **Container**: Docker / Docker Compose

---

## 🏗️ Slack Bot Flow

```
[Scheduler / REST API]
        ↓
[BlogCrawlingService]
  ├── RSS 방식 (ROME 라이브러리)
  └── HTML 방식 (Jsoup)
        ↓
[OllamaSummaryService]  →  Ollama LLM 서버 (로컬)
        ↓
[BlogSlackBotService]  →  Slack API
```

---

## 📁 프로젝트 구조

```
src/main/kotlin/com/vgt/bloblo/
├── BlobloApplication.kt
├── FlywayConfig.kt
└── blog/
    ├── config/         # RestClient, Ollama 설정
    ├── constants/     # BlogSourceType Enum (RSS / HTML)
    ├── controller/     # REST API 컨트롤러
    ├── dto/            # 요청/응답 DTO
    ├── property/       # application.yml 바인딩 (Ollama, Slack)
    ├── repository/     # jOOQ 기반 Repository
    ├── scheduler/      # 크롤링 스케줄러
    ├── service/        # 핵심 비즈니스 로직
    └── util/           # 본문 추출 유틸리티
```

---

## ⚙️ 사전 요구사항

- **JDK 21+**
- **Docker & Docker Compose**
- **Ollama** 설치 및 모델 다운로드
  ```bash
  ollama pull <사용할_모델명>   # 예: ollama pull gemini-3-flash-preview:cloud
  ```
- **Slack Bot Token** 및 채널 ID

---

## 🚀 실행 방법

### 1. 환경 변수 설정

`.env` 파일을 프로젝트 루트에 생성합니다.

```env
SLACK_BOT_TOKEN=xoxb-your-slack-bot-token
SLACK_CHANNEL_ID=your-slack-channel-id
```

### 2. Docker Compose로 실행

```bash
# DB 스키마가 존재해야함
docker compose up postgres -d

# Jooq 적용
./gradlew generateJooq

# 전체 실행
docker compose up -d --build app
```

> **주의**: `application.yml`에 Slack 토큰, Slack Channel 등을 설정해야 합니다.
> > ⚠️ DB 스키마 변경이 있을 경우  
> `generateJooq` 실행 전에 Flyway 마이그레이션이 완료되어 있어야 합니다.

---

### 3. ngrok 설치 후 실행 

Slack Bot Endpoint는 HTTPS이어야 하므로, 로컬에서 실행 시 ngrok으로 연동할 수 있습니다. 

[ngrok 다운로드 URL](https://ngrok.com/download/mac-os) 

```bash

- 다운로드 후 백그라운드에서 실행
nohup ngrok http 8888 > ngrok.log 2>&1 &
```

### 4. 슬랙 봇 연동

1. [슬랙 앱 생성](https://api.slack.com/apps)

![슬랙 앱 생성](slack1.png)

2. Outh & Permissions 메뉴
   - OAuth Tokens > Bot User OAuth Token 생성
   - 범위 지정
    ![슬랙 봇 범위 지정](slack2.png)
   
3. Slash Commands 메뉴
   - 구독/구독취소 명령어 연동
   ![슬랙 봇 API 연동](slack3.png)

- [슬랙 봇 생성 참고 URL](https://velog.io/@soyean/Slack-Api-Bots-%EB%A7%8C%EB%93%A4%EA%B8%B0-%EB%A9%94%EC%8B%9C%EC%A7%80-%EC%A0%84%EC%86%A1%ED%95%98%EA%B8%B0)

## 📝 application.yml 설정 예시

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/bloblo
    username: junsupark
    password: bloblo

ollama:
  server-url: http://localhost:11434
  model: gemini-3-flash-preview:cloud

slack:
  bot-token: ${SLACK_BOT_TOKEN}
  channel-id: ${SLACK_CHANNEL_ID}
  chatbot-post-url: https://slack.com/api/chat.postMessage
```

---

## 🗄️ 데이터베이스 스키마

Flyway를 통해 자동으로 마이그레이션됩니다.

```sql
-- 블로그 정보
CREATE TABLE blog (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    url         VARCHAR(255) NOT NULL,         -- HTML 크롤링 URL
    rss_url     VARCHAR(255),                  -- RSS 피드 URL
    source_type VARCHAR(10),                   -- 'RSS' or 'HTML'
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE
);

-- 수집된 게시글
CREATE TABLE post (
    id                    BIGSERIAL PRIMARY KEY,
    blog_id               BIGINT NOT NULL,
    title                 VARCHAR(200),
    content               TEXT,
    summarized_content    TEXT,
    post_url              VARCHAR(500) UNIQUE NOT NULL,
    summarized_duration_ms BIGINT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    summarized_at         TIMESTAMPTZ
);
```

---

## 🔌 API 엔드포인트

| Method | URL                       | 설명                 |
|--------|---------------------------|--------------------|
| `POST` | `/blog/batch/collect`     | 새 게시글 수집 수동 실행     |
| `POST` | `/slack/blog/subscribe`   | IT 기술 블로그 구독       |
| `POST` | `/slack/blog/unsubscribe` | IT 기술 블로그 구독 해지    |
| `POST` | `/slack/blog/interactions` | IT 기술 블로그 구독/해지 응답 |
---

## 📦 Docker 구성

| 서비스 | 포트 | 설명 |
|--------|------|------|
| `bloblo-postgres` | `2345:5432` | PostgreSQL 16 |
| `bloblo-app` | `8888:8888` | Spring Boot 애플리케이션 |

---

## 🖥️ 슬랙 화면 예시 

1. 블로그 구독

![블로그 구독 화면 예시](slack5.png)

2. 블로그 구독 취소


![블로그 구독 취소 화면 예시](slack6.png)


## 💬 Slack 메시지 예시

```
📝 *새 기술 블로그 요약이 도착했어요!*

📌 *제목*
[블로그 게시글 제목]

🧠 *요약*
[Ollama AI가 요약한 내용]

🔗 *원문 보기*
<https://example.com/post/123>
```
- 실제 예시
![슬랙 봇 실제 예시](slack4.png)
---

## 현재 구독한 IT 기술 블로그 


| IT 기술 블로그  | URL                    |
|------------|------------------------|
| `긱뉴스`      | `https://news.hada.io/` | 
| `카카오 기술 블로그` | `https://tech.kakao.com/` |
| `당근 기술 블로그` | `https://medium.com/daangn` |
| `마켓컬리 기술 블로그` | `https://helloworld.kurly.com/` |
| `무신사 기술 블로그` | `https://techblog.musinsa.com/` | 
| `토스 기술 블로그` | `https://toss.tech/` |
| `카카오페이 기술 블로그` | `https://tech.kakaopay.com/` |
| `강남언니 기술 블로그` | `https://blog.gangnamunni.com/` |
| `네이버 기술 블로그` | `https://d2.naver.com/helloworld` |


## 📄 License

This project is for personal/internal use.

made by junsupark
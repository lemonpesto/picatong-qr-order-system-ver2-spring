# Picatong QR Order

**테이블 QR 접속부터 주문 접수, 입금 확인, 조리와 서빙까지 연결하는 주문 관리 웹 애플리케이션입니다.**

고객은 같은 테이블의 장바구니를 함께 사용하고, 관리자는 홀·주방 화면에서 주문을 처리합니다. WebSocket으로 장바구니와 작업 상태를 동기화해 여러 화면에서 진행 상황을 확인할 수 있습니다.

[주요 기능](#주요-기능) · [구조](#구조) · [로컬 실행](#로컬-실행) · [테스트](#테스트) · [API](#api)

## 주요 기능

| 대상 | 기능 |
| --- | --- |
| 고객 | 테이블 QR 로그인, 카테고리별 메뉴 조회, 장바구니 수량 변경·삭제, 주문 내역 조회 |
| 결제 | 고객의 입금 완료 요청, 관리자의 입금 확인 및 주문 취소 |
| 홀 관리자 | 입금 확인 대기 목록, 항목별 서빙 상태 변경, 서빙 완료 처리 |
| 주방 관리자 | 제조 대상 메뉴 조회, 항목별 조리 상태 변경, 조리 완료 처리 |
| 메뉴 관리자 | 메뉴 등록·수정·삭제, 판매 가능 여부 변경 |
| 실시간 동기화 | 같은 테이블의 장바구니, 메뉴 변경, 조리·서빙 체크 상태와 주문 화면 갱신 |

결제는 **계좌 입금 확인 업무**를 지원합니다. PG 결제 승인이나 은행 입금 내역의 자동 조회 기능은 포함하지 않습니다.

기본 주문 흐름은 다음과 같습니다. 관리자 취소 시에는 `CANCELLED` 상태로 전환합니다.

```text
메뉴 선택 → 장바구니 → 주문 생성 → 고객 입금 완료 요청 → 관리자 입금 확인 → 조리 → 서빙
                       PAYMENT_PENDING → PAYMENT_CONFIRM_WAITING → COOKING → SERVING → COMPLETED
```

## 구조

```mermaid
flowchart LR
    Customer[고객 브라우저] --> Web[Spring MVC · Thymeleaf · JSON API]
    Admin[홀·주방 관리자 브라우저] --> Web
    Web --> Service[주문·장바구니·메뉴 서비스]
    Service --> Data[Spring Data JPA · MySQL]
    Service --> Events[WebSocket · STOMP · SockJS]
    Events --> Customer
    Events --> Admin
```

- HTML 화면은 Thymeleaf로 렌더링하고, 장바구니·관리자 상태 변경은 JSON API로 처리합니다.
- QR 키로 인증한 후 Spring Security의 서버 세션으로 고객·관리자 권한을 구분합니다.
- 주문 생성 시 장바구니를 `ORDERING`으로 잠그고, 관리자 입금 확인 시 잠금을 해제하고 비웁니다.
- 트랜잭션 안에서 발생한 WebSocket 알림은 커밋 이후 전송합니다.
- 장바구니 엔티티는 `@Version` 필드를 사용합니다.

| 영역 | 사용 기술 |
| --- | --- |
| 실행 환경 | Java 21, Spring Boot 4.0.2 |
| 웹·인증 | Spring MVC, Spring Security, Bean Validation |
| 데이터 | Spring Data JPA, MySQL |
| 화면 | Thymeleaf, JavaScript, CSS |
| 실시간 통신 | Spring WebSocket, STOMP, SockJS, 내장 simple broker |
| 빌드·테스트 | Gradle Wrapper 9.3.0, JUnit, MockMvc, Mockito, H2 |

```text
src/main/java/lemon/qrordersystem/
├── config/       # 보안·WebSocket 설정
├── controller/   # 고객·관리자 화면 및 API
├── dto/          # 요청·응답과 실시간 메시지
├── entity/       # 테이블·메뉴·장바구니·주문
├── exception/    # 업무 오류와 화면/API 예외 처리
├── repository/   # JPA 데이터 접근
├── security/     # QR 인증과 사용자 정보
└── service/      # 업무 처리와 커밋 후 알림
src/main/resources/
├── static/       # CSS·JavaScript
└── templates/    # 고객·관리자 Thymeleaf 화면
src/test/         # API·상태 전이·주문 흐름 테스트
```

## 로컬 실행

### 1. 코드와 데이터베이스 준비

JDK 21과 실행 중인 MySQL이 필요합니다. Gradle은 저장소의 Wrapper를 사용합니다.

```bash
git clone --branch develop https://github.com/lemonpesto/picatong-qr-order-system-ver2-spring.git
cd picatong-qr-order-system-ver2-spring
```

MySQL에 `picatong` 데이터베이스를 만들고, 애플리케이션 계정에 해당 데이터베이스의 테이블 생성·읽기·쓰기 권한을 부여합니다.

```sql
CREATE DATABASE picatong CHARACTER SET utf8mb4;
```

### 2. 애플리케이션 설정

`src/main/resources/application.properties`를 생성합니다. 이 파일은 Git에서 제외됩니다.

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/picatong?serverTimezone=Asia/Seoul
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update

app.qr.admin-key=${QR_ADMIN_KEY}
app.allowed-origins=http://localhost:8080
```

`ddl-auto=update`는 로컬 실행용 스키마 생성 설정입니다. `app.allowed-origins`에는 브라우저가 접속하는 주소를 지정하며, 여러 주소는 쉼표로 구분합니다.

```bash
export DB_USERNAME='your-db-user'
export DB_PASSWORD='your-local-db-password'
export QR_ADMIN_KEY='replace-with-a-local-admin-key'
./gradlew bootRun
```

기본 접속 주소는 `http://localhost:8080`입니다. 별도의 프런트엔드 빌드 단계는 없습니다.

### 3. 테이블·메뉴 데이터 준비

자동 초기 데이터 로더는 없습니다. 최초 실행으로 스키마가 만들어진 뒤 `picatong` 데이터베이스에 테이블과 카테고리를 등록합니다. 다음 SQL은 빈 로컬 데이터베이스에 한 번 실행하는 예시입니다.

```sql
INSERT INTO table_entity (table_num, access_key, is_active)
VALUES (1, 'local-table-1-key', TRUE);

INSERT INTO category (name, is_manufactured, display_order)
VALUES ('안주', TRUE, 1);
```

관리자 QR로 접속한 뒤 **메뉴 관리**에서 메뉴명·가격·카테고리·판매 여부를 입력해 메뉴를 등록합니다. 카테고리의 `is_manufactured`는 주방 제조 대상 여부입니다.

### 4. QR 진입과 주문 확인

아래 URL을 브라우저로 열거나 QR 코드로 인코딩해 사용합니다. QR 이미지를 생성하는 기능은 프로젝트에 포함되어 있지 않습니다.

| 대상 | 로컬 접속 주소 |
| --- | --- |
| 고객 | `http://localhost:8080/qr/table/1?key=local-table-1-key` |
| 관리자 | `http://localhost:8080/qr/admin?key=<QR_ADMIN_KEY 값>` |

고객은 테이블 번호와 `access_key`, 관리자는 설정한 `QR_ADMIN_KEY`로 로그인합니다. 고객과 관리자 화면을 동시에 확인할 때는 별도 브라우저 프로필이나 시크릿 창으로 세션을 분리합니다.

고객 화면에서 메뉴를 담고 주문한 뒤 입금 완료를 요청합니다. 관리자 홀 화면에서 입금을 확인하고, 주방·서빙 화면에서 처리 상태를 변경합니다.

## 테스트

`develop`의 테스트는 별도 MySQL이나 운영 설정 없이 H2 메모리 데이터베이스에서 실행됩니다.

```bash
./gradlew test
```

테스트는 총 22개이며 다음을 확인합니다.

- 장바구니 조회·추가·수량 설정·삭제와 요청 값 검증
- 미인증·권한 부족·CSRF 누락, 품절과 상태 충돌 응답
- POST 주문 생성과 303 리다이렉트, GET 요청의 주문 미생성
- 입금 확인 상태 전이와 동일 상태 재요청 처리
- 실제 서비스·DB·화면을 연결한 장바구니 → 주문 → 입금 확인 → 조리 → 서빙 완료 흐름

결과 보고서는 `build/reports/tests/test/index.html`에서 확인할 수 있습니다.

```bash
./gradlew bootJar
```

패키징한 애플리케이션은 위와 동일한 DB·QR 설정을 외부에서 제공해 실행합니다.

## API

최신 계약은 [develop의 API 문서](https://github.com/lemonpesto/picatong-qr-order-system-ver2-spring/blob/develop/docs/API.md)에 정리되어 있습니다.

| 메서드 | 경로 | 역할 |
| --- | --- | --- |
| GET | `/api/cart` | 현재 테이블 장바구니 요약 |
| POST | `/api/cart/items` | 메뉴 수량 추가 |
| PATCH | `/api/cart/items/{itemId}` | 절대 수량 설정, 0이면 제거 |
| DELETE | `/api/cart/items/{itemId}` | 장바구니 메뉴 제거 |
| PATCH | `/api/admin/orders/{orderId}` | 주문 상태 변경 |
| PATCH | `/api/admin/orders/{orderId}/items/{orderItemId}` | 조리·서빙 상태 변경 |

변경 요청에는 로그인 세션과 CSRF 토큰이 필요합니다. JSON 본문은 `Content-Type: application/json`을 사용하며 오류는 HTTP 상태 코드와 `code`, `message` 등으로 전달합니다. HTML 폼의 주문 생성은 `POST /orders`이며 결제 화면 `/payments/{orderId}`로 이동합니다.

현재 구조는 **서버 세션 기반 MVC와 REST 지향 JSON API의 조합**입니다. 무상태 인증, 자기 서술적 미디어 타입, HATEOAS까지 구현한 구조는 아닙니다.

## 실행 문제 확인

| 증상 | 확인할 내용 |
| --- | --- |
| 시작 시 DB 연결 실패 | MySQL 실행 여부, `picatong` 생성 여부, DB 계정·권한과 환경 변수 |
| 설정값을 찾지 못함 | `application.properties`, `QR_ADMIN_KEY`, `app.allowed-origins` |
| QR 인증 실패 | 테이블 번호·키의 DB 값 일치 여부, 관리자 키 설정 |
| 메뉴 등록 시 카테고리가 없음 | 초기 카테고리 데이터 등록 여부 |
| 실시간 갱신이 안 됨 | 접속 주소와 allowed origins 일치 여부, `/ws` 연결 상태 |
| API 변경 요청에서 403 발생 | 고객·관리자 권한, CSRF 토큰 전달 여부 |

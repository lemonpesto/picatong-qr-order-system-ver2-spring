# HTTP API 계약

HTML 화면은 기존 Spring MVC와 QR 세션 로그인을 사용합니다. JSON API는 `/api` 아래에 분리합니다.
현재 인증은 서버 세션 기반이므로 엄격한 REST 무상태성까지 충족하지는 않습니다.
HTML 폼의 POST/리다이렉트 흐름은 화면 전용 어댑터입니다.

## 요청과 응답

- JSON 본문에는 `Content-Type: application/json`, 응답 선택에는 `Accept: application/json`을 사용합니다.
- QR 로그인 세션 쿠키와 변경 요청의 CSRF 헤더가 필요합니다. HTML의 `_csrf`, `_csrf_header` 메타 태그에서 얻습니다.
- 조회/변경 성공은 JSON 본문이 있는 `200`입니다. 장바구니 추가는 기존 항목에 수량을 더할 수도 있으므로 항상 생성 응답인 `201`로 간주하지 않습니다.
- HTML 주문 생성: `POST /orders` → `/payments/{orderId}` 결제 화면으로 `303 See Other`. `GET /orders/create`는 더 이상 주문을 생성하지 않습니다.
- 장바구니 추가 POST는 누적 연산이므로 자동 재시도하지 않습니다. 수량/상태 PATCH는 절댓값을 설정합니다.

| 메서드 | 경로 | 본문 / 응답 |
| --- | --- | --- |
| GET | `/api/cart` | 장바구니 요약 |
| POST | `/api/cart/items` | `{ "itemId": 1, "quantity": 2 }` → 요약 |
| PATCH | `/api/cart/items/{itemId}` | `{ "quantity": 3 }` → 요약; 0이면 제거 |
| DELETE | `/api/cart/items/{itemId}` | 요약 |
| PATCH | `/api/admin/orders/{orderId}` | `{ "status": "SERVING" }` → `orderId`, 실제 `status` |
| PATCH | `/api/admin/orders/{orderId}/items/{orderItemId}` | `{ "cooked": true }` 또는 `{ "served": true }`, 둘 다 가능 → 실제 두 상태와 식별자 |

`itemId`는 메뉴 ID이고 `orderItemId`는 주문 항목 ID입니다. 장바구니는 로그인한 고객 테이블에 속합니다.
`totalQuantity`는 항목 수량의 합, `totalAmount`는 현재 메뉴 가격 × 수량의 합이며 KRW 원 단위 정수입니다.
장바구니 추가 수량은 양수, 변경 수량은 0 이상입니다. 필수 값 누락이나 잘못된 값은 400입니다.
관리자 대상 상태는 COOKING(입금 확인), SERVING(조리 완료), COMPLETED(서빙 완료), CANCELLED(취소)입니다.
기존 도메인 전이 규칙을 적용하며 같은 대상 상태의 재요청은 성공하고 추가 변경을 하지 않습니다.

## 오류

`status`, `error`, `code`, `message`, `path`를 포함한 JSON입니다. 컨트롤러 오류에는 `timestamp`도 포함됩니다.
400: 잘못된 입력/업무 요청, 401: 미인증, 403: 권한 또는 CSRF 실패, 404: 대상 없음,
405: 메서드 오류, 409: 품절/상태 충돌, 415: 본문 미디어 타입 오류, 500: 예상하지 못한 오류.
인증 실패 API는 HTML 로그인 화면으로 리다이렉트하지 않습니다.

이 문서는 현재 API의 계약입니다. 미디어 타입/프로파일을 통한 의미 발견과 HATEOAS는 별도 개선 대상이며,
이 변경만으로 REST의 모든 제약을 충족한다고 주장하지 않습니다.

이 개선은 `origin/develop`의 최신 운영 수정(세션별 알림 제외, 관리자 입금 확인 시 장바구니 정리, 토스트·주방 카드 갱신)을 유지합니다.

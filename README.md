# resilient-multidb-transaction-system

Spring Boot 기반 멀티 DB 트랜잭션 분리 포트폴리오 프로젝트입니다.

## 1) 프로젝트 개요
이 프로젝트는 **장애 격리(Fault Isolation)** 를 목표로 합니다.

- `order_db`: 핵심 거래(Order) 데이터 저장
- `point_db`: 부가 기능(포인트) 데이터 저장
- `log_db`: 감사 로그(Audit) 저장

핵심 아이디어는 주문 트랜잭션을 중심으로 두고, 포인트/로그는 분리된 트랜잭션으로 처리하는 것입니다.

## 2) 문제 상황
실무에서는 주문 같은 핵심 거래는 반드시 저장되어야 하지만,
포인트 적립/로그 기록 같은 부가 처리의 실패가 핵심 거래까지 롤백시키는 경우가 자주 발생합니다.

단일 트랜잭션으로 모두 묶으면 아래 문제가 생깁니다.
- point DB 장애 → 주문 실패
- log DB 장애 → 주문 실패
- 특정 부가 기능 장애가 전체 서비스 장애로 확산

## 3) 왜 하나의 트랜잭션으로 묶지 않았는지
핵심 거래와 부가 기능의 중요도가 다르기 때문입니다.

- 주문 저장: 실패하면 안 되는 핵심 트랜잭션
- 포인트/로그: 실패 가능하지만 사후 재처리가 가능한 트랜잭션

따라서 서비스 안정성을 위해 트랜잭션 경계를 분리했습니다.

## 4) Multi-DB 트랜잭션 분리 구조
- `OrderService.createOrder()`
    - `orderTransactionManager` 사용
- `PointService.savePoint()`
    - `pointTransactionManager` 사용
- `AuditLogService.saveLog()`
    - `logTransactionManager` 사용

주문 저장 후 부가 기능 호출 시 예외를 캐치하고 `retry_events`에 적재합니다.

## 5) 장애 시나리오
### 시나리오 A: Point DB 장애
1. 주문 저장 성공 (`order_db`)
2. 포인트 저장 실패 (`point_db`)
3. `retry_events`에 POINT 실패 이벤트 저장 (`order_db`)
4. API는 주문 성공 응답
5. Scheduler가 point DB 복구 후 재처리

### 시나리오 B: Log DB 장애
1. 주문 저장 성공 (`order_db`)
2. 로그 저장 실패 (`log_db`)
3. `retry_events`에 AUDIT_LOG 실패 이벤트 저장 (`order_db`)
4. API는 주문 성공 응답
5. Scheduler가 log DB 복구 후 재처리

## 6) 실행 방법
### 6-1. DB 실행
```bash
docker compose up -d
```

### 6-2. 애플리케이션 실행
```bash
./gradlew bootRun
```

## 7) API 테스트 방법
```bash
curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": 1,
    "productName": "Keyboard",
    "orderAmount": 100000
  }'
```

예상 응답
```json
{
  "orderId": 1,
  "orderNo": "ORD-XXXXXXXX",
  "status": "CREATED"
}
```

## 8) Point DB 장애 테스트 방법
1. Point DB 컨테이너 중지
```bash
docker stop point-db
```
2. 주문 API 호출
3. 주문은 성공해야 함
4. `order_db.retry_events`에 POINT 이벤트 생성 확인
5. Point DB 재기동
```bash
docker start point-db
```
6. 1분 내 Scheduler 재처리 확인

## 9) Retry Scheduler 동작 방식
- 주기: 1분(`@Scheduled(fixedDelay = 60000)`)
- 조회: `retry_events`에서 `PENDING`
- 라우팅:
  - `POINT` → `PointService.savePoint()`
  - `AUDIT_LOG` → `AuditLogService.saveLog()`
- 성공: `SUCCESS`
- 실패: `retryCount + 1`
- `retryCount >= 5`: `FAILED`

## 10) 한계
- payload를 단순 문자열로 저장(스키마 엄격성 낮음)
- 재시도 백오프 전략 미적용
- 대량 재시도 시 배치 처리/락 전략 보강 필요
- 분산 추적(Tracing) 미적용

## 11) 개선 방향
- payload JSON 구조화 + 버전 관리
- 지수 백오프/서킷 브레이커 도입
- 실패 유형별 분리 큐(Dead Letter Queue) 적용
- Prometheus/Grafana 기반 재시도 메트릭 시각화
- Outbox 패턴 + 메시지 브로커(Kafka/RabbitMQ) 확장

## 12) 프로젝트 구조
```text
src/main/java/com/example/resilient
 ├─ ResilientApplication.java
 ├─ config
 │   ├─ OrderDbConfig.java
 │   ├─ PointDbConfig.java
 │   └─ LogDbConfig.java
 ├─ order
 │   ├─ controller
 │   ├─ service
 │   ├─ entity
 │   ├─ repository
 │   └─ dto
 ├─ point
 │   ├─ service
 │   ├─ entity
 │   └─ repository
 ├─ audit
 │   ├─ service
 │   ├─ entity
 │   └─ repository
 └─ retry
     ├─ service
     ├─ entity
     ├─ repository
     └─ scheduler
```

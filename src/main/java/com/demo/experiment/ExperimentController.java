package com.demo.experiment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 비즈니스 이벤트 수신 엔드포인트.
 *
 * 클라이언트(프론트엔드 또는 서버)는 flag 평가 후 사용자 행동 발생 시
 * 이 엔드포인트를 호출해 flag variant와 결과 이벤트를 연결한다.
 *
 * <pre>
 * POST /api/events
 * {
 *   "eventType":   "conversion",      // click | view | purchase | signup | conversion
 *   "flagKey":     "navigation-3d",   // 평가 시 사용한 flag key
 *   "flagVariant": "on",              // 평가 시 수신한 variant
 *   "userId":      "user-42"          // 선택 — 미전달 시 anonymous
 * }
 * </pre>
 *
 * 기록된 메트릭은 Prometheus → Grafana에서
 * "전환율 = 이벤트 수 / 노출(평가) 수" 형태로 실험 결과를 시각화한다.
 */
@RestController
@RequestMapping("/api")
public class ExperimentController {

    private static final Logger log = LoggerFactory.getLogger(ExperimentController.class);

    private final BusinessEventMetrics businessEventMetrics;

    public ExperimentController(BusinessEventMetrics businessEventMetrics) {
        this.businessEventMetrics = businessEventMetrics;
    }

    @PostMapping("/events")
    public ResponseEntity<Void> recordEvent(@RequestBody BusinessEventRequest req) {
        if (req.getEventType() == null || req.getEventType().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (req.getFlagKey() == null || req.getFlagKey().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        String flagVariant = (req.getFlagVariant() != null && !req.getFlagVariant().isBlank())
                ? req.getFlagVariant()
                : "unknown";

        businessEventMetrics.record(req.getEventType(), req.getFlagKey(), flagVariant, req.getUserId());

        log.debug("[ExperimentController] event={} flag={} variant={} user={}",
                req.getEventType(), req.getFlagKey(), flagVariant, req.getUserId());

        return ResponseEntity.ok().build();
    }
}

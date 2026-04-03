package com.demo.experiment;

/**
 * POST /api/events 요청 DTO.
 *
 * 클라이언트는 flag를 평가한 뒤 사용자 행동이 발생하면 이 엔드포인트를 호출해
 * 어떤 flag variant를 받았을 때 어떤 이벤트가 발생했는지 기록한다.
 *
 * 예시:
 *   { "eventType": "conversion", "flagKey": "navigation-3d", "flagVariant": "on", "userId": "user-42" }
 */
public class BusinessEventRequest {

    /** 이벤트 유형: click, view, purchase, signup, conversion 등 */
    private String eventType;

    /** 평가 시 수신한 flag key */
    private String flagKey;

    /** 평가 시 수신한 flag variant (on/off) */
    private String flagVariant;

    /** 사용자 식별자 (미전달 시 anonymous 처리) */
    private String userId;

    public String getEventType()   { return eventType; }
    public String getFlagKey()     { return flagKey; }
    public String getFlagVariant() { return flagVariant; }
    public String getUserId()      { return userId; }

    public void setEventType(String eventType)     { this.eventType = eventType; }
    public void setFlagKey(String flagKey)         { this.flagKey = flagKey; }
    public void setFlagVariant(String flagVariant) { this.flagVariant = flagVariant; }
    public void setUserId(String userId)           { this.userId = userId; }
}

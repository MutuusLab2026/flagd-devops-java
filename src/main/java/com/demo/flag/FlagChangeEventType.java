package com.demo.flag;

public enum FlagChangeEventType {
    ENABLED,   // false → true
    DISABLED,  // true → false
    UNKNOWN    // 이전 값이 캐시에 없는 경우
}

package com.campus.market.common.exception;

import lombok.Getter;

/**
 * AI 调用/响应异常：只携带降级原因码，由 AiServiceImpl 统一转离线降级，不向前端泄露堆栈
 */
@Getter
public class AiCallException extends RuntimeException {

    private final String reason;

    public AiCallException(String reason, String message) {
        super(message);
        this.reason = reason;
    }

    public AiCallException(String reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }
}

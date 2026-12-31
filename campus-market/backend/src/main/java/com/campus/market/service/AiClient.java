package com.campus.market.service;

import com.campus.market.common.exception.AiCallException;

/**
 * 大模型客户端抽象，便于替换模型供应商与单元测试
 */
public interface AiClient {

    /** 调用模型并返回原始文本（JSON 字符串），失败时抛 AiCallException */
    String call(String prompt) throws AiCallException;
}

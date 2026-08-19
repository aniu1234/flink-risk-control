package com.qinyadan.risk.streaming.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.LoginEvent;
import java.io.IOException;
import org.apache.flink.api.common.serialization.DeserializationSchema;
import org.apache.flink.api.common.typeinfo.TypeInformation;

/** 登录事件 Kafka 反序列化器 */
public class LoginEventDeserializer implements DeserializationSchema<LoginEvent> {

    private static final long serialVersionUID = 1L;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public LoginEvent deserialize(byte[] message) throws IOException {
        return objectMapper.readValue(message, LoginEvent.class);
    }

    @Override
    public boolean isEndOfStream(LoginEvent nextElement) {
        return false;
    }

    @Override
    public TypeInformation<LoginEvent> getProducedType() {
        return TypeInformation.of(LoginEvent.class);
    }
}

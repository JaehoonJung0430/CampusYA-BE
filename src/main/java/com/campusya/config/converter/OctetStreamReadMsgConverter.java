package com.campusya.config.converter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter;
import org.springframework.stereotype.Component;

import java.lang.reflect.Type;

@Component
public class OctetStreamReadMsgConverter extends AbstractJackson2HttpMessageConverter {

    public OctetStreamReadMsgConverter(ObjectMapper objectMapper) {
        // "application/octet-stream" 타입을 지원하도록 설정합니다.
        super(objectMapper, MediaType.APPLICATION_OCTET_STREAM);
    }

    // [중요] 이 컨버터는 '읽기(Read)' 전용입니다.
    // '쓰기(Write)'는 다른 컨버터가 담당하도록 false를 반환합니다.
    @Override
    public boolean canWrite(Class<?> clazz, MediaType mediaType) {
        return false;
    }

    @Override
    public boolean canWrite(Type type, Class<?> clazz, MediaType mediaType) {
        return false;
    }

    @Override
    protected boolean canWrite(MediaType mediaType) {
        return false;
    }
}
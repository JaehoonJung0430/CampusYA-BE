package com.campusya.config.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Converter
public class DoubleListToVectorConverter implements AttributeConverter<List<Double>, String> {

    @Override
    public String convertToDatabaseColumn(List<Double> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return null;
        }
        return attribute.toString(); // [0.1, 0.2, ...] 형식으로 저장
    }

    @Override
    public List<Double> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isEmpty()) {
            return null;
        }
        // "[0.1, 0.2]" 문자열 파싱
        String[] parts = dbData.substring(1, dbData.length() - 1).split(",");
        return Arrays.stream(parts)
                .map(String::trim)
                .map(Double::parseDouble)
                .collect(Collectors.toList());
    }
}
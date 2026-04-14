package com.ms.task.management.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Task priority enum. Mirrors TaskStatus pattern — lowercase DB/JSON values,
 * auto-apply JPA converter.
 */
public enum TaskPriority {

    LOW("low"),
    MEDIUM("medium"),
    HIGH("high");

    private final String value;

    TaskPriority(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }

    @JsonCreator
    public static TaskPriority fromValue(String value) {
        for (TaskPriority p : values()) {
            if (p.value.equalsIgnoreCase(value)) return p;
        }
        throw new IllegalArgumentException("Invalid task priority: " + value);
    }

    @Converter(autoApply = true)
    public static class TaskPriorityConverter
            implements AttributeConverter<TaskPriority, String> {

        @Override
        public String convertToDatabaseColumn(TaskPriority attribute) {
            return attribute == null ? null : attribute.value;
        }

        @Override
        public TaskPriority convertToEntityAttribute(String dbData) {
            return dbData == null ? null : TaskPriority.fromValue(dbData);
        }
    }
}

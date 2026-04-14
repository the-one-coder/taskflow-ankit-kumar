package com.ms.task.management.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Task status enum. Values match the DB CHECK constraint literals.
 * Jackson serialises/deserialises using the lowercase string value.
 * The inner Converter auto-applies to all TaskStatus entity fields.
 */
public enum TaskStatus {

    TODO("todo"),
    IN_PROGRESS("in_progress"),
    DONE("done");

    private final String value;

    TaskStatus(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }

    @JsonCreator
    public static TaskStatus fromValue(String value) {
        for (TaskStatus s : values()) {
            if (s.value.equalsIgnoreCase(value)) return s;
        }
        throw new IllegalArgumentException("Invalid task status: " + value);
    }

    /** JPA converter — maps TaskStatus ↔ VARCHAR in the tasks table. */
    @Converter(autoApply = true)
    public static class TaskStatusConverter
            implements AttributeConverter<TaskStatus, String> {

        @Override
        public String convertToDatabaseColumn(TaskStatus attribute) {
            return attribute == null ? null : attribute.value;
        }

        @Override
        public TaskStatus convertToEntityAttribute(String dbData) {
            return dbData == null ? null : TaskStatus.fromValue(dbData);
        }
    }
}

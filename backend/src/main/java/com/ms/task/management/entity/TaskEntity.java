package com.ms.task.management.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "tasks")
public class TaskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    private String description;

    /**
     * No @Enumerated — the TaskStatus.TaskStatusConverter (@Converter autoApply=true)
     * handles conversion between TaskStatus enum and the VARCHAR DB column.
     */
    @Column(nullable = false)
    private TaskStatus status;

    /**
     * No @Enumerated — the TaskPriority.TaskPriorityConverter handles conversion.
     */
    @Column(nullable = false)
    private TaskPriority priority;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "assignee_id")
    private UUID assigneeId;

    /** Set at creation from JWT-resolved userId. Immutable — determines delete permission. */
    @Column(name = "creator_id", nullable = false, updatable = false)
    private UUID creatorId;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * Set by Hibernate via Java's clock mapping.
     */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

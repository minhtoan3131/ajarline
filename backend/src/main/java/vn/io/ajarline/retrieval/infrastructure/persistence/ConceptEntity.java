package vn.io.ajarline.retrieval.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Stores one Concept and owns the set of its expressions.
 *
 * <p>The set is matched by normalized text. A kept expression is changed in place,
 * a new one is added and a missing one is removed. The database never sees two rows
 * with the same normalized text, even for a moment.</p>
 */
@Entity
@Table(name = "retrieval_concept")
public class ConceptEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "key", nullable = false, updatable = false, length = 160)
    private String key;

    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "concept", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ConceptExpressionEntity> expressions = new ArrayList<>();

    /**
     * Required by JPA
     */
    protected ConceptEntity() {

    }

    private ConceptEntity(UUID id, String key, String displayName, String description,
                          boolean active, Instant now) {
        this.id = id;
        this.key = key;
        this.displayName = displayName;
        this.description = description;
        this.active = active;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Creates a Concept with its expressions. The caller gives the source of expression ids.
     *
     * @param expressions the complete set; no two of them have the same normalized text
     */
    public static ConceptEntity create(
            UUID id, String key, String displayName, String description, boolean active,
            List<ConceptExpressionValues> expressions, Instant now, Supplier<UUID> expressionIds) {
        ConceptEntity entity = new ConceptEntity(id, key, displayName, description, active, now);
        for (ConceptExpressionValues values : expressions) {
            entity.expressions.add(
                    ConceptExpressionEntity.create(expressionIds.get(), entity, values, now));
        }
        return entity;
    }

    public boolean hasSameEditableState(String displayName, String description, boolean active,
                                        List<ConceptExpressionValues> expressions) {
        return Objects.equals(this.displayName, displayName)
                && Objects.equals(this.description, description)
                && this.active == active
                && hasSameExpressions(expressions);
    }

    /**
     * Replaces the editable values and the whole expression set.
     *
     * @param expressions the complete set; no two of them have the same normalized text
     */
    public void replaceEditableState(
            String displayName, String description, boolean active,
            List<ConceptExpressionValues> expressions, Instant now, Supplier<UUID> expressionIds) {
        this.displayName = displayName;
        this.description = description;
        this.active = active;
        this.updatedAt = now;

        Map<String, ConceptExpressionEntity> stored = expressionsByNormalizedText();
        Set<String> kept = new HashSet<>();
        for (ConceptExpressionValues values : expressions) {
            ConceptExpressionEntity existing = stored.get(values.normalizedExpression());
            if (existing == null) {
                this.expressions.add(
                        ConceptExpressionEntity.create(expressionIds.get(), this, values, now));
            } else {
                existing.replaceState(values, now);
            }
            kept.add(values.normalizedExpression());
        }
        this.expressions.removeIf(
                expression -> !kept.contains(expression.getNormalizedExpression()));
    }

    private boolean hasSameExpressions(List<ConceptExpressionValues> wanted) {
        if (expressions.size() != wanted.size()) {
            return false;
        }
        Map<String, ConceptExpressionEntity> stored = expressionsByNormalizedText();
        return wanted.stream().allMatch(values -> {
            ConceptExpressionEntity existing = stored.get(values.normalizedExpression());
            return existing != null && existing.hasSameState(values);
        });
    }

    private Map<String, ConceptExpressionEntity> expressionsByNormalizedText() {
        return expressions.stream().collect(Collectors.toMap(
                ConceptExpressionEntity::getNormalizedExpression, Function.identity()));
    }

    public UUID getId() {
        return id;
    }

    public String getKey() {
        return key;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<ConceptExpressionEntity> getExpressions() {
        return Collections.unmodifiableList(expressions);
    }
}

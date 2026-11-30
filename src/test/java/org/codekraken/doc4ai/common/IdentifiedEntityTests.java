package org.codekraken.doc4ai.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.codekraken.doc4ai.notification.domain.Notification;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.settings.domain.AppSetting;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.domain.Workspace;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class IdentifiedEntityTests {

    private static Notification notification(Long id, String message) {
        Notification notification = new Notification(1, NotificationType.DOCUMENT_APPROVED, null, message,
                Instant.EPOCH);
        ReflectionTestUtils.setField(notification, "id", id);
        return notification;
    }

    @Test
    @DisplayName("Entities with the same id are equal even when other fields differ")
    void shouldBeEqual_whenSameId() {
        Notification first = notification(7L, "first");
        Notification second = notification(7L, "different message");

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    @Test
    @DisplayName("Entities with different ids are not equal even when all other fields match")
    void shouldNotBeEqual_whenDifferentId() {
        assertThat(notification(7L, "same")).isNotEqualTo(notification(8L, "same"));
    }

    @Test
    @DisplayName("Unsaved entities are equal only to themselves, and the hash code survives id assignment")
    void shouldUseIdentity_whenIdNotAssigned() {
        Notification unsaved = notification(null, "same");
        int before = unsaved.hashCode();

        assertThat(unsaved).isEqualTo(unsaved).isNotEqualTo(notification(null, "same"));
        ReflectionTestUtils.setField(unsaved, "id", 3L);
        assertThat(unsaved.hashCode()).isEqualTo(before);
    }

    @Test
    @DisplayName("Entities of different types are never equal, and a natural key counts as the id")
    void shouldNotBeEqual_whenDifferentTypes() {
        Workspace workspace = new Workspace("Docs", null, PublishingMode.DIRECT, 1L);
        ReflectionTestUtils.setField(workspace, "id", 1L);

        assertThat(workspace).isNotEqualTo(notification(1L, "x")).isNotEqualTo(null);
        assertThat(new AppSetting("key", "a")).isEqualTo(new AppSetting("key", "b"))
                .isNotEqualTo(new AppSetting("other", "a"));
    }
}

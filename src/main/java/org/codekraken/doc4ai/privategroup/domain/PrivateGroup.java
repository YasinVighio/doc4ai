package org.codekraken.doc4ai.privategroup.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "private_group")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PrivateGroup extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private long ownerId;

    @Setter
    @Column(nullable = false)
    private String name;

    public PrivateGroup(long ownerId, String name) {
        this.ownerId = ownerId;
        this.name = name;
    }
}

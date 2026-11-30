package org.codekraken.doc4ai.user.domain;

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
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String username;

    @Column(name = "username_key", nullable = false)
    private String usernameKey;

    @Setter
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Setter
    private boolean active;

    @Setter
    @Column(name = "super_user")
    private boolean superUser;

    public AppUser(String name, String username, String usernameKey, String passwordHash, boolean superUser) {
        this.name = name;
        this.username = username;
        this.usernameKey = usernameKey;
        this.passwordHash = passwordHash;
        this.active = true;
        this.superUser = superUser;
    }

    /** Replaces the login name; the key is the lower-case form that keeps uniqueness case-insensitive. */
    public void changeUsername(String username, String usernameKey) {
        this.username = username;
        this.usernameKey = usernameKey;
    }
}

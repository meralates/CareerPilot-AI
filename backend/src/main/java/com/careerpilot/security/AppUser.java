package com.careerpilot.security;

import com.careerpilot.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Uygulama kullanıcısı (e-posta tabanlı kimlik). Parola yalnızca BCrypt özeti olarak saklanır. */
@Entity
@Table(name = "app_user")
public class AppUser extends BaseEntity {

    /** Parolası henüz tanımlanmamış (legacy hesap, tek seferlik devir bekliyor) kullanıcı için değer. */
    public static final String UNSET_PASSWORD = "!";

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String fullName() {
        return (firstName + " " + lastName).trim();
    }
}

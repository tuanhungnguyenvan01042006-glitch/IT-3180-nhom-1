package vn.bluemoon.account;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 50, unique = true)
    private String username;
    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;
    @Column(name = "phone_number", length = 15, unique = true)
    private String phoneNumber;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Column(nullable = false, length = 20)
    private String status;

    protected User() {}
    User(String username, String fullName, String phoneNumber, String passwordHash) {
        this.username = username;
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.passwordHash = passwordHash;
        this.status = "PENDING";
    }
    public Long getId() { return id; }
}

package SkillTrack.user;

import SkillTrack.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Maps the "users" table (migration V20261124_0950__create_users_table.sql). */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    // Always stored in lower case (see UserService). Unique ignoring case in the database.
    @Column(name = "email", nullable = false)
    private String email;

    // BCrypt hash only. Never put this in an API response.
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "bio", length = 500)
    private String bio;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    // IANA name, e.g. Africa/Accra. Decides what "today" means for deadlines and streaks.
    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "UTC";

    @Column(name = "daily_study_goal_minutes", nullable = false)
    private Integer dailyStudyGoalMinutes = 60;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private UserRole role = UserRole.USER;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;
}

package SkillTrack.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Everything the dashboard cards need, in one answer. Archived courses are not counted. */
public record DashboardSummaryResponse(
        Goals goals,
        Courses courses,
        Projects projects,
        StudyTime studyTime,
        Streak streak,
        int unreadNotifications
) {

    public record Goals(int total, int active, int completed, int overdue) {
    }

    public record Courses(int total, int inProgress, int completed) {
    }

    public record Projects(int total, int inProgress, int completed, int overdue) {
    }

    /** totalHours is totalSeconds in hours, rounded to 2 decimals. */
    public record StudyTime(int dailyGoalMinutes, long todaySeconds, long last7DaysSeconds,
                            long totalSeconds, BigDecimal totalHours) {
    }

    /** Days in a row with study. lastStudyDate is null when the user has never studied. */
    public record Streak(int current, int longest, LocalDate lastStudyDate) {
    }
}

package SkillTrack.dashboard;

import java.time.LocalDate;

/**
 * One day of the progress chart: what was completed on that day,
 * and the running totals up to and including that day (for a rising line).
 */
public record ProgressPoint(
        LocalDate date,
        int lessonsCompleted,
        int goalsCompleted,
        int projectsCompleted,
        int totalLessonsCompleted,
        int totalGoalsCompleted,
        int totalProjectsCompleted
) {
}

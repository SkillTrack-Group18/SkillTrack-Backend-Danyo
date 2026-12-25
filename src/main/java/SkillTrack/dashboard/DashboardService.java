package SkillTrack.dashboard;

import SkillTrack.common.CurrentUserProvider;
import SkillTrack.common.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Numbers for the dashboard, always for the current user only.
 *
 * It only READS the other modules' data, through the database team's views, so the numbers
 * match theirs. "Today" is the date in the user's own time zone. The chart queries return a
 * point for EVERY day or week, with 0 where nothing happened, so a chart has no gaps.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final RowMapper<StudyTimePoint> STUDY_TIME_POINT = (rs, i) -> new StudyTimePoint(
            rs.getObject("day", LocalDate.class), rs.getLong("total_seconds"), rs.getInt("session_count"));

    private final JdbcTemplate jdbc;
    private final CurrentUserProvider currentUserProvider;

    public DashboardService(JdbcTemplate jdbc, CurrentUserProvider currentUserProvider) {
        this.jdbc = jdbc;
        this.currentUserProvider = currentUserProvider;
    }

    public DashboardSummaryResponse getSummary() {
        return jdbc.query("SELECT * FROM v_dashboard_summary WHERE user_id = ?",
                        (rs, i) -> new DashboardSummaryResponse(
                                new DashboardSummaryResponse.Goals(rs.getInt("goals_total"), rs.getInt("goals_active"),
                                        rs.getInt("goals_completed"), rs.getInt("goals_overdue")),
                                new DashboardSummaryResponse.Courses(rs.getInt("courses_total"),
                                        rs.getInt("courses_in_progress"), rs.getInt("courses_completed")),
                                new DashboardSummaryResponse.Projects(rs.getInt("projects_total"),
                                        rs.getInt("projects_in_progress"), rs.getInt("projects_completed"),
                                        rs.getInt("projects_overdue")),
                                new DashboardSummaryResponse.StudyTime(rs.getInt("daily_study_goal_minutes"),
                                        rs.getLong("study_seconds_today"), rs.getLong("study_seconds_last_7_days"),
                                        rs.getLong("study_seconds_total"), toHours(rs.getLong("study_seconds_total"))),
                                new DashboardSummaryResponse.Streak(rs.getInt("current_streak"),
                                        rs.getInt("longest_streak"), rs.getObject("last_study_date", LocalDate.class)),
                                rs.getInt("unread_notifications")),
                        currentUserProvider.getCurrentUserId())
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** The last N days, oldest first, ending today. */
    public List<StudyTimePoint> getDailyStudyTime(int days) {
        return jdbc.query("""
                WITH me AS (
                    SELECT id, (now() AT TIME ZONE timezone)::date::timestamp AS today FROM users WHERE id = ?
                )
                SELECT d.day::date AS day, COALESCE(s.total_seconds, 0) AS total_seconds,
                       COALESCE(s.session_count, 0) AS session_count
                FROM me
                CROSS JOIN LATERAL generate_series(me.today - make_interval(days => ? - 1), me.today,
                                                   interval '1 day') AS d(day)
                LEFT JOIN v_study_time_daily s ON s.user_id = me.id AND s.study_date = d.day::date
                ORDER BY d.day
                """, STUDY_TIME_POINT, currentUserProvider.getCurrentUserId(), days);
    }

    /** The last N weeks (Monday to Sunday), oldest first, ending with the current week. */
    public List<StudyTimePoint> getWeeklyStudyTime(int weeks) {
        return jdbc.query("""
                WITH me AS (
                    SELECT id, date_trunc('week', now() AT TIME ZONE timezone) AS this_week FROM users WHERE id = ?
                )
                SELECT w.day::date AS day, COALESCE(s.total_seconds, 0) AS total_seconds,
                       COALESCE(s.session_count, 0) AS session_count
                FROM me
                CROSS JOIN LATERAL generate_series(me.this_week - make_interval(weeks => ? - 1), me.this_week,
                                                   interval '1 week') AS w(day)
                LEFT JOIN v_study_time_weekly s ON s.user_id = me.id AND s.week_start = w.day::date
                ORDER BY w.day
                """, STUDY_TIME_POINT, currentUserProvider.getCurrentUserId(), weeks);
    }

    /** Lessons, goals and projects completed per day over the last N days, oldest first. */
    public List<ProgressPoint> getProgress(int days) {
        return jdbc.query("""
                WITH me AS (
                    SELECT id, timezone, (now() AT TIME ZONE timezone)::date::timestamp AS today
                    FROM users WHERE id = ?
                ),
                done AS (
                    SELECT 'LESSON' AS kind, (l.completed_at AT TIME ZONE me.timezone)::date AS day
                    FROM me JOIN courses c ON c.user_id = me.id JOIN lessons l ON l.course_id = c.id
                    WHERE l.completed_at IS NOT NULL
                    UNION ALL
                    SELECT 'GOAL', (g.completed_at AT TIME ZONE me.timezone)::date
                    FROM me JOIN goals g ON g.user_id = me.id WHERE g.completed_at IS NOT NULL
                    UNION ALL
                    SELECT 'PROJECT', (p.completed_at AT TIME ZONE me.timezone)::date
                    FROM me JOIN projects p ON p.user_id = me.id WHERE p.completed_at IS NOT NULL
                )
                SELECT d.day::date AS day,
                       COUNT(*) FILTER (WHERE done.kind = 'LESSON'  AND done.day = d.day::date) AS lessons,
                       COUNT(*) FILTER (WHERE done.kind = 'GOAL'    AND done.day = d.day::date) AS goals,
                       COUNT(*) FILTER (WHERE done.kind = 'PROJECT' AND done.day = d.day::date) AS projects,
                       COUNT(*) FILTER (WHERE done.kind = 'LESSON')  AS total_lessons,
                       COUNT(*) FILTER (WHERE done.kind = 'GOAL')    AS total_goals,
                       COUNT(*) FILTER (WHERE done.kind = 'PROJECT') AS total_projects
                FROM me
                CROSS JOIN LATERAL generate_series(me.today - make_interval(days => ? - 1), me.today,
                                                   interval '1 day') AS d(day)
                LEFT JOIN done ON done.day <= d.day::date
                GROUP BY d.day
                ORDER BY d.day
                """,
                (rs, i) -> new ProgressPoint(rs.getObject("day", LocalDate.class),
                        rs.getInt("lessons"), rs.getInt("goals"), rs.getInt("projects"),
                        rs.getInt("total_lessons"), rs.getInt("total_goals"), rs.getInt("total_projects")),
                currentUserProvider.getCurrentUserId(), days);
    }

    private static BigDecimal toHours(long seconds) {
        return BigDecimal.valueOf(seconds).divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);
    }
}

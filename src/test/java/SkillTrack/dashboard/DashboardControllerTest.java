package SkillTrack.dashboard;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dashboard tests with a real login, against the local PostgreSQL (rolled back after each test).
 * The other modules' rows are inserted with SQL, so this test needs none of their code.
 * Ama lives 14 hours ahead of UTC, so counting days in UTC would give wrong numbers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class DashboardControllerTest {

    private static final ZoneId ZONE = ZoneId.of("Pacific/Kiritimati");

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    private Long ama;
    private String amaToken;
    private LocalDate today;

    @BeforeEach
    void registerAma() throws Exception {
        amaToken = registerAndLogIn("ama@dashboard-test.local");
        ama = jdbc.queryForObject("SELECT id FROM users WHERE email = 'ama@dashboard-test.local'", Long.class);
        today = LocalDate.now(ZONE);
    }

    @Test
    void summary_ofANewUser_isAllZeros() throws Exception {
        getAs(amaToken, "/api/dashboard/summary").andExpect(status().isOk())
                .andExpect(jsonPath("$.goals.total").value(0))
                .andExpect(jsonPath("$.studyTime.totalHours").value(0.0))
                .andExpect(jsonPath("$.studyTime.dailyGoalMinutes").value(60))
                .andExpect(jsonPath("$.streak.current").value(0))
                .andExpect(jsonPath("$.streak.lastStudyDate").value(nullValue()));
    }

    @Test
    void summary_countsGoalsCoursesProjectsAndStudyTime() throws Exception {
        goal("IN_PROGRESS", today.minusDays(1), null);
        goal("COMPLETED", null, today);
        lesson(course("ACTIVE"), today);
        lesson(course("ACTIVE"), null);
        lesson(course("ARCHIVED"), today);
        project("IN_PROGRESS", null);
        project("COMPLETED", today);
        session(today, 30);
        session(today.minusDays(1), 60);
        session(today.minusDays(10), 10);

        getAs(amaToken, "/api/dashboard/summary").andExpect(status().isOk())
                .andExpect(jsonPath("$.goals.total").value(2))
                .andExpect(jsonPath("$.goals.active").value(1))
                .andExpect(jsonPath("$.goals.completed").value(1))
                .andExpect(jsonPath("$.goals.overdue").value(1))
                .andExpect(jsonPath("$.courses.total").value(2))
                .andExpect(jsonPath("$.courses.inProgress").value(1))
                .andExpect(jsonPath("$.courses.completed").value(1))
                .andExpect(jsonPath("$.projects.total").value(2))
                .andExpect(jsonPath("$.projects.inProgress").value(1))
                .andExpect(jsonPath("$.projects.completed").value(1))
                .andExpect(jsonPath("$.studyTime.todaySeconds").value(1800))
                .andExpect(jsonPath("$.studyTime.last7DaysSeconds").value(5400))
                .andExpect(jsonPath("$.studyTime.totalSeconds").value(6000))
                .andExpect(jsonPath("$.studyTime.totalHours").value(1.67))
                .andExpect(jsonPath("$.streak.current").value(2))
                .andExpect(jsonPath("$.streak.longest").value(2))
                .andExpect(jsonPath("$.streak.lastStudyDate").value(today.toString()));
    }

    @Test
    void dailyStudyTime_hasEveryDay_alsoTheEmptyOnes() throws Exception {
        session(today, 30);
        session(today, 15);
        session(today.minusDays(2), 60);
        session(today.minusDays(3), 99);   // just outside

        getAs(amaToken, "/api/dashboard/study-time/daily?days=3").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].date").value(today.minusDays(2).toString()))
                .andExpect(jsonPath("$[0].studySeconds").value(3600))
                .andExpect(jsonPath("$[1].studySeconds").value(0))
                .andExpect(jsonPath("$[2].date").value(today.toString()))
                .andExpect(jsonPath("$[2].studySeconds").value(2700))
                .andExpect(jsonPath("$[2].sessions").value(2));
    }

    @Test
    void weeklyStudyTime_startsOnMonday() throws Exception {
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        session(monday, 30);
        session(monday.minusDays(1), 60);   // Sunday: belongs to last week
        session(monday.minusDays(7), 20);

        getAs(amaToken, "/api/dashboard/study-time/weekly?weeks=3").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].studySeconds").value(0))
                .andExpect(jsonPath("$[1].date").value(monday.minusDays(7).toString()))
                .andExpect(jsonPath("$[1].studySeconds").value(4800))
                .andExpect(jsonPath("$[2].date").value(monday.toString()))
                .andExpect(jsonPath("$[2].studySeconds").value(1800));
    }

    @Test
    void progress_givesEachDayAndTheRunningTotal() throws Exception {
        long course = course("ACTIVE");
        lesson(course, today.minusDays(5));   // before the chart starts: only in the totals
        lesson(course, today.minusDays(1));
        lesson(course, today);
        lesson(course, null);
        goal("COMPLETED", null, today);
        project("COMPLETED", today.minusDays(1));

        getAs(amaToken, "/api/dashboard/progress?days=3").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].lessonsCompleted").value(0))
                .andExpect(jsonPath("$[0].totalLessonsCompleted").value(1))
                .andExpect(jsonPath("$[1].lessonsCompleted").value(1))
                .andExpect(jsonPath("$[1].projectsCompleted").value(1))
                .andExpect(jsonPath("$[1].totalGoalsCompleted").value(0))
                .andExpect(jsonPath("$[2].date").value(today.toString()))
                .andExpect(jsonPath("$[2].goalsCompleted").value(1))
                .andExpect(jsonPath("$[2].totalLessonsCompleted").value(3))
                .andExpect(jsonPath("$[2].totalGoalsCompleted").value(1))
                .andExpect(jsonPath("$[2].totalProjectsCompleted").value(1));
    }

    @Test
    void anotherUser_seesNothingOfAmasData() throws Exception {
        goal("COMPLETED", null, today);
        lesson(course("ACTIVE"), today);
        session(today, 30);
        String kofi = registerAndLogIn("kofi@dashboard-test.local");

        getAs(kofi, "/api/dashboard/summary")
                .andExpect(jsonPath("$.goals.total").value(0))
                .andExpect(jsonPath("$.courses.total").value(0))
                .andExpect(jsonPath("$.studyTime.totalSeconds").value(0));
        getAs(kofi, "/api/dashboard/study-time/daily").andExpect(jsonPath("$", hasSize(30)))
                .andExpect(jsonPath("$[*].studySeconds", everyItem(is(0))));
        getAs(kofi, "/api/dashboard/study-time/weekly").andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[*].studySeconds", everyItem(is(0))));
        getAs(kofi, "/api/dashboard/progress")
                .andExpect(jsonPath("$[*].totalLessonsCompleted", everyItem(is(0))))
                .andExpect(jsonPath("$[*].totalGoalsCompleted", everyItem(is(0))));
    }

    @Test
    void parametersOutsideTheLimits_return400() throws Exception {
        getAs(amaToken, "/api/dashboard/study-time/daily?days=0").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.days").value("days must be at least 1"));
        getAs(amaToken, "/api/dashboard/study-time/weekly?weeks=53").andExpect(status().isBadRequest());
        getAs(amaToken, "/api/dashboard/progress?days=abc").andExpect(status().isBadRequest());
    }

    @Test
    void withoutAToken_returns401() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary")).andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private ResultActions getAs(String token, String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", token));
    }

    private String registerAndLogIn(String email) throws Exception {
        String account = "{ \"fullName\": \"Test\", \"email\": \"" + email
                + "\", \"password\": \"a long password\", \"timezone\": \"" + ZONE + "\" }";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(account))
                .andExpect(status().isCreated());
        String json = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"email\": \"" + email + "\", \"password\": \"a long password\" }"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.accessToken");
    }

    /** 01:00 on that day where Ama lives. In UTC that is still the day before. */
    private static OffsetDateTime at(LocalDate day) {
        return day == null ? null : day.atTime(1, 0).atZone(ZONE).toOffsetDateTime();
    }

    private void session(LocalDate day, int minutes) {
        jdbc.update("INSERT INTO study_sessions (user_id, subject, started_at, ended_at) VALUES (?, 'Java', ?, ?)",
                ama, at(day), at(day).plusMinutes(minutes));
    }

    private void goal(String status, LocalDate deadline, LocalDate completedOn) {
        jdbc.update("INSERT INTO goals (user_id, title, status, deadline, completed_at) VALUES (?, 'Goal', ?, ?, ?)",
                ama, status, deadline, at(completedOn));
    }

    private void project(String status, LocalDate completedOn) {
        jdbc.update("INSERT INTO projects (user_id, title, status, completed_at) VALUES (?, 'Project', ?, ?)",
                ama, status, at(completedOn));
    }

    private long course(String status) {
        return jdbc.queryForObject("INSERT INTO courses (user_id, title, status) VALUES (?, 'Course', ?) RETURNING id",
                Long.class, ama, status);
    }

    private void lesson(long courseId, LocalDate completedOn) {
        jdbc.update("INSERT INTO lessons (course_id, title, completed, completed_at) VALUES (?, 'Lesson', ?, ?)",
                courseId, completedOn != null, at(completedOn));
    }
}

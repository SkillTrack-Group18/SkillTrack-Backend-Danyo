package SkillTrack.dashboard;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only numbers for the current user's dashboard.
 *
 *   GET /api/dashboard/summary                     cards: goals, courses, projects, study time, streak
 *   GET /api/dashboard/study-time/daily?days=30    study time per day    (1-365 days)
 *   GET /api/dashboard/study-time/weekly?weeks=8   study time per week   (1-52 weeks)
 *   GET /api/dashboard/progress?days=30            completed lessons, goals and projects over time
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse getSummary() {
        return dashboardService.getSummary();
    }

    @GetMapping("/study-time/daily")
    public List<StudyTimePoint> getDailyStudyTime(
            @RequestParam(defaultValue = "30")
            @Min(value = 1, message = "days must be at least 1")
            @Max(value = 365, message = "days must be at most 365") int days) {
        return dashboardService.getDailyStudyTime(days);
    }

    @GetMapping("/study-time/weekly")
    public List<StudyTimePoint> getWeeklyStudyTime(
            @RequestParam(defaultValue = "8")
            @Min(value = 1, message = "weeks must be at least 1")
            @Max(value = 52, message = "weeks must be at most 52") int weeks) {
        return dashboardService.getWeeklyStudyTime(weeks);
    }

    @GetMapping("/progress")
    public List<ProgressPoint> getProgress(
            @RequestParam(defaultValue = "30")
            @Min(value = 1, message = "days must be at least 1")
            @Max(value = 365, message = "days must be at most 365") int days) {
        return dashboardService.getProgress(days);
    }
}

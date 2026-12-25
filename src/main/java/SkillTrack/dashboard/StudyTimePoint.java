package SkillTrack.dashboard;

import java.time.LocalDate;

/** One bar of a study time chart. date is the day, or the Monday when the chart is per week. */
public record StudyTimePoint(LocalDate date, long studySeconds, int sessions) {
}

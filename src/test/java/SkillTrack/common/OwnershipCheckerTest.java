package SkillTrack.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Plain unit test: no Spring, no database. */
class OwnershipCheckerTest {

    private final OwnershipChecker checker = new OwnershipChecker(() -> 1L);

    @Test
    void myOwnData_isAllowed() {
        assertThatCode(() -> checker.requireMine(1L, "Goal 7")).doesNotThrowAnyException();
    }

    @Test
    void someoneElsesData_looksLikeMissingData() {
        assertThatThrownBy(() -> checker.requireMine(2L, "Goal 7"))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Goal 7 not found");
        assertThatThrownBy(() -> checker.requireMine(null, "Goal 7"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}

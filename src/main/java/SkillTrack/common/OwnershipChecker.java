package SkillTrack.common;

import org.springframework.stereotype.Component;

/**
 * Shared rule: users can only reach their own data.
 *
 * Best is to load by id AND user id, e.g. findByIdAndUserId(id, userId), as the courses module does.
 * When something is already loaded, call requireMine(...) before using it:
 *   ownershipChecker.requireMine(goal.getUserId(), "Goal " + id);
 */
@Component
public class OwnershipChecker {

    private final CurrentUserProvider currentUserProvider;

    public OwnershipChecker(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    /** Someone else's data looks exactly like missing data: 404. */
    public void requireMine(Long ownerId, String what) {
        if (!currentUserProvider.getCurrentUserId().equals(ownerId)) {
            throw new ResourceNotFoundException(what + " not found");
        }
    }
}

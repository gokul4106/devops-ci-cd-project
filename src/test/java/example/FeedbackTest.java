package example;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackTest {
    @Test void acceptsValidFeedback() {
        assertDoesNotThrow(() -> new Feedback("Asha", "asha@example.com", "Helpful", 5));
    }
    @Test void rejectsMissingName() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback("", "a@example.com", "Hi", 3));
    }
    @Test void rejectsInvalidEmail() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback("Asha", "invalid", "Hi", 3));
    }
    @Test void rejectsInvalidRating() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback("Asha", "a@example.com", "Hi", 6));
    }
    @Test void rejectsEmptyMessage() {
        assertThrows(IllegalArgumentException.class, () -> new Feedback("Asha", "a@example.com", "", 3));
    }
}

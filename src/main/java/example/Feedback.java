package example;

public record Feedback(String name, String email, String message, int rating) {
    public Feedback {
        if (name == null || name.isBlank() || name.length() > 100)
            throw new IllegalArgumentException("Enter a name of up to 100 characters.");
        if (email == null || email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Enter a valid email.");
        if (message == null || message.isBlank() || message.length() > 2000)
            throw new IllegalArgumentException("Enter a message of up to 2000 characters.");
        if (rating < 1 || rating > 5)
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
    }
}

package example;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.CopyOnWriteArrayList;

@WebServlet("/submit")
public class FeedbackServlet extends HttpServlet {
    private final CopyOnWriteArrayList<Feedback> records = new CopyOnWriteArrayList<>();
    @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        resp.setContentType("text/plain;charset=UTF-8");
        try {
            Feedback feedback = new Feedback(req.getParameter("name"), req.getParameter("email"),
                req.getParameter("message"), Integer.parseInt(req.getParameter("rating")));
            records.add(feedback);
            resp.getWriter().println("Thank you! Your feedback was submitted.");
        } catch (IllegalArgumentException ex) {
            resp.setStatus(400);
            resp.getWriter().println("Invalid feedback. Please return to the form and check your entries.");
        }
    }
}

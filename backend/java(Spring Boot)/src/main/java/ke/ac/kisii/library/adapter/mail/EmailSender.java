package ke.ac.kisii.library.adapter.mail;

public interface EmailSender {

    /** False when the provider is known to be down; the API then answers 503 instead of queueing. */
    default boolean isAvailable() {
        return true;
    }

    void send(String toEmail, String subject, String body);
}
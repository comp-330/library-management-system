package ke.ac.kisii.library.adapter.sms;

public interface SmsSender {

    /** False when the provider is known to be down; the API then answers 503 instead of queueing. */
    default boolean isAvailable() {
        return true;
    }

    void send(String phone, String body);
}
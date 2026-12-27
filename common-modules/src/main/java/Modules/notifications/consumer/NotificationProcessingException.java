package Modules.notifications.consumer;

public class NotificationProcessingException extends RuntimeException {

    private final String outcome;

    public NotificationProcessingException(String outcome) {
        super(outcome);
        this.outcome = outcome;
    }

    public String getOutcome() {
        return outcome;
    }
}

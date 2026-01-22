package bakhaow.economy.events;

public class EconomyTransactionEvent {
    private final String from;
    private final String to;
    private final double amount;
    private boolean cancelled = false;

    public EconomyTransactionEvent(String from, String to, double amount) {
        this.from = from;
        this.to = to;
        this.amount = amount;
    }

    public String getFrom() { return from; }
    public String getTo() { return to; }
    public double getAmount() { return amount; }

    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}


package bakhaow.economy.commands;

public class CommandContext {

    private final Object sender;
    private final String[] args;
    private final String label;

    public CommandContext(Object sender, String label, String[] args) {
        this.sender = sender;
        this.label = label;
        this.args = args == null ? new String[0] : args;
    }

    public Object getSender() {
        return sender;
    }

    public String[] getArgs() {
        return args;
    }

    public String getLabel() {
        return label;
    }

    public boolean isPlayer() {
        if (sender == null) return false;
        return sender.getClass().getSimpleName().toLowerCase().contains("player");
    }

    public String getPlayerName() {
        return sender == null ? "Console" : sender.toString();
    }

    public void sendMessage(String message) {
        // TODO: replace with Hytale API message send when available
        System.out.println(message);
    }

    public boolean hasPermission(String permission) {
        // TODO: hook into permissions API
        return true;
    }
}


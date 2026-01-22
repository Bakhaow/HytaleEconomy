package bakhaow.economy.service;

import bakhaow.economy.model.Account;
import bakhaow.vault.api.StorageProvider;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import com.google.gson.Gson;

public class EconomyService {

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();
    private final StorageProvider storage;
    private static final double DEFAULT_START = 1000.0;
    private final List<Consumer<bakhaow.economy.events.EconomyTransactionEvent>> transactionListeners = new CopyOnWriteArrayList<>();

    public EconomyService() {
        this.storage = null;
    }

    public EconomyService(StorageProvider storage) {
        this.storage = storage;
        // optional eager load could be implemented here
    }

    // Async API backed by Vault storage when available
    public CompletableFuture<Double> getBalanceAsync(String player) {
        if (storage == null) {
            return CompletableFuture.completedFuture(getBalance(player));
        }
        return storage.load("accounts", player)
                .thenApply(data -> {
                    if (data == null) return DEFAULT_START;
                    Object v = data.get("balance");
                    if (v instanceof Number) return ((Number) v).doubleValue();
                    try { return Double.parseDouble(String.valueOf(v)); } catch (Throwable t) { return DEFAULT_START; }
                });
    }

    public CompletableFuture<Void> setBalanceAsync(String player, double amount) {
        if (storage == null) {
            setBalance(player, amount);
            return CompletableFuture.completedFuture(null);
        }
        Map<String, Object> data = Map.of("player", player, "balance", amount);
        return storage.save("accounts", player, data);
    }

    /**
     * Check whether an account exists for the given player.
     * Returns a completed future with true if present, false otherwise.
     */
    public CompletableFuture<Boolean> accountExistsAsync(String player) {
        if (storage == null) {
            return CompletableFuture.completedFuture(accounts.containsKey(player));
        }
        return storage.load("accounts", player).thenApply(data -> data != null);
    }

    // Backwards-compatible synchronous API (blocks on storage when present)
    public double getBalance(String player) {
        if (storage == null) {
            Account a = accounts.get(player);
            return a == null ? 0.0 : a.getBalance();
        }
        try {
            return getBalanceAsync(player).join();
        } catch (Throwable t) {
            return 0.0;
        }
    }

    public void setBalance(String player, double amount) {
        if (storage == null) {
            accounts.compute(player, (k, v) -> {
                if (v == null) return new Account(player, amount);
                v.setBalance(amount);
                return v;
            });
            return;
        }
        try {
            setBalanceAsync(player, amount).join();
        } catch (Throwable ignored) {}
        // refresh cache asynchronously
        try { rebuildCacheAsync(); } catch (Throwable ignored) {}
    }

    public boolean transfer(String from, String to, double amount) {
        if (amount <= 0) return false;
        // fire transaction event (listeners can cancel)
        bakhaow.economy.events.EconomyTransactionEvent evt = new bakhaow.economy.events.EconomyTransactionEvent(from, to, amount);
        for (Consumer<bakhaow.economy.events.EconomyTransactionEvent> l : transactionListeners) {
            try { l.accept(evt); } catch (Throwable ignored) {}
            if (evt.isCancelled()) return false;
        }

        // Use blocking operations for simplicity (could be made transactional/async)
        double fromBal = getBalance(from);
        if (fromBal < amount) return false;
        // subtract then add
        setBalance(from, fromBal - amount);
        double toBal = getBalance(to);
        setBalance(to, toBal + amount);
        // refresh cache asynchronously
        try { rebuildCacheAsync(); } catch (Throwable ignored) {}
        return true;
    }

    public CompletableFuture<Boolean> transferAsync(String from, String to, double amount) {
        return CompletableFuture.supplyAsync(() -> transfer(from, to, amount));
    }

    public void addTransactionListener(Consumer<bakhaow.economy.events.EconomyTransactionEvent> listener) {
        if (listener != null) transactionListeners.add(listener);
    }

    public CompletableFuture<Boolean> transferTransactionalAsync(String from, String to, double amount) {
        if (amount <= 0) return CompletableFuture.completedFuture(false);
        if (from == null || to == null) return CompletableFuture.completedFuture(false);
        if (from.equalsIgnoreCase(to)) return CompletableFuture.completedFuture(false);

        if (!(storage instanceof bakhaow.vault.api.TransactionalStorage)) {
            // fallback to in-memory transactional behavior
            return transferAsync(from, to, amount);
        }

        bakhaow.vault.api.TransactionalStorage txStorage = (bakhaow.vault.api.TransactionalStorage) storage;

        return txStorage.executeTransaction(conn -> {
            Gson gson = new Gson();
            // Select for update from-player
            String selectSql = "SELECT data FROM storage WHERE collection = ? AND item_key = ? FOR UPDATE";
            double fromBal = DEFAULT_START;
            try (PreparedStatement sel = conn.prepareStatement(selectSql)) {
                sel.setString(1, "accounts");
                sel.setString(2, from);
                try (ResultSet rs = sel.executeQuery()) {
                    if (rs.next()) {
                        String json = rs.getString(1);
                        if (json != null) {
                            try {
                                Map m = gson.fromJson(json, Map.class);
                                Object v = m.get("balance");
                                if (v instanceof Number) fromBal = ((Number) v).doubleValue();
                                else if (v != null) fromBal = Double.parseDouble(String.valueOf(v));
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            }
            if (fromBal < amount) return false;

            // Select for update to-player
            double toBal = DEFAULT_START;
            try (PreparedStatement sel2 = conn.prepareStatement(selectSql)) {
                sel2.setString(1, "accounts");
                sel2.setString(2, to);
                try (ResultSet rs = sel2.executeQuery()) {
                    if (rs.next()) {
                        String json = rs.getString(1);
                        if (json != null) {
                            try {
                                Map m = gson.fromJson(json, Map.class);
                                Object v = m.get("balance");
                                if (v instanceof Number) toBal = ((Number) v).doubleValue();
                                else if (v != null) toBal = Double.parseDouble(String.valueOf(v));
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            }

            // Update from
            String mergeSql = "MERGE INTO storage (collection, item_key, data) KEY (collection, item_key) VALUES (?, ?, ?)";
            try (PreparedStatement up = conn.prepareStatement(mergeSql)) {
                Map<String, Object> mFrom = Map.of("player", from, "balance", fromBal - amount);
                up.setString(1, "accounts");
                up.setString(2, from);
                up.setString(3, gson.toJson(mFrom));
                up.executeUpdate();
            }

            // Update to
            try (PreparedStatement up2 = conn.prepareStatement(mergeSql)) {
                Map<String, Object> mTo = Map.of("player", to, "balance", toBal + amount);
                up2.setString(1, "accounts");
                up2.setString(2, to);
                up2.setString(3, gson.toJson(mTo));
                up2.executeUpdate();
            }

            return true;
        }).thenApply(success -> {
            if (success) {
                try { rebuildCacheAsync(); } catch (Throwable ignored) {}
                bakhaow.economy.events.EconomyTransactionEvent evt = new bakhaow.economy.events.EconomyTransactionEvent(from, to, amount);
                for (Consumer<bakhaow.economy.events.EconomyTransactionEvent> l : transactionListeners) {
                    try { l.accept(evt); } catch (Throwable ignored) {}
                }
            }
            return success;
        });
    }

    public CompletableFuture<List<Account>> loadAllAccountsAsync() {
        if (storage == null) {
            List<Account> out = new ArrayList<>(accounts.values());
            return CompletableFuture.completedFuture(out);
        }
        return storage.loadAll("accounts").thenApply(list -> {
            List<Account> out = new ArrayList<>();
            if (list == null) return out;
            for (Map<String, Object> m : list) {
                try {
                    String player = m.get("player") != null ? m.get("player").toString() : null;
                    double bal = 0.0;
                    Object v = m.get("balance");
                    if (v instanceof Number) bal = ((Number) v).doubleValue();
                    else if (v != null) bal = Double.parseDouble(String.valueOf(v));
                    if (player != null) out.add(new Account(player, bal));
                } catch (Throwable ignored) {}
            }
            return out;
        });
    }

    public void shutdown() {
        // Placeholder for persistence flush if required
    }

    // Caching support for baltop
    private volatile List<Account> cachedSorted = new ArrayList<>();

    public CompletableFuture<Void> rebuildCacheAsync() {
        return loadAllAccountsAsync().thenAccept(list -> {
            list.sort((a, b) -> Double.compare(b.getBalance(), a.getBalance()));
            cachedSorted = new ArrayList<>(list);
        });
    }

    /**
     * Compatibility synchronous-style rebuild that returns a CompletableFuture.
     */
    public CompletableFuture<Void> rebuildCache() {
        return rebuildCacheAsync();
    }

    public List<Account> getCachedPage(int page, int pageSize) {
        if (pageSize <= 0) pageSize = 10;
        List<Account> snapshot = cachedSorted == null ? new ArrayList<>() : new ArrayList<>(cachedSorted);
        int total = snapshot.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) total / pageSize));
        int p = Math.min(Math.max(1, page), totalPages);
        int from = (p - 1) * pageSize;
        int to = Math.min(from + pageSize, total);
        if (from >= total) return new ArrayList<>();
        return snapshot.subList(from, to);
    }

    public int getCachedTotalPages(int pageSize) {
        if (pageSize <= 0) pageSize = 10;
        int total = cachedSorted == null ? 0 : cachedSorted.size();
        return Math.max(1, (int) Math.ceil((double) total / pageSize));
    }

}


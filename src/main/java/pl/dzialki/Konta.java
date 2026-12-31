package pl.dzialki;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/** Gotowka serwerowej przez Vault. */
public final class Konta {
    private final DzialkiPlugin plugin;

    public Konta(DzialkiPlugin plugin) {
        this.plugin = plugin;
    }

    /** Ekonomia z Vaulta przez refleksje, wiec build nie wymaga VaultAPI. */
    private Vault vault() {
        try {
            var vaultPlugin = Bukkit.getPluginManager().getPlugin("Vault");
            if (vaultPlugin == null) return null;
            Class<?> typ = Class.forName("net.milkbowl.vault.economy.Economy", true,
                    vaultPlugin.getClass().getClassLoader());
            var rejestracja = Bukkit.getServicesManager().getRegistration(typ);
            return rejestracja == null ? null : new Vault(typ, rejestracja.getProvider());
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private record Vault(Class<?> typ, Object ekonomia) {
        private Object wywolaj(String metoda, Class<?>[] typy, Object... args) {
            try {
                return typ.getMethod(metoda, typy).invoke(ekonomia, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: " + metoda, e);
            }
        }

        double saldo(OfflinePlayer g) {
            return ((Number) wywolaj("getBalance", new Class<?>[]{OfflinePlayer.class}, g)).doubleValue();
        }

        /** metoda: depositPlayer lub withdrawPlayer. */
        boolean transakcja(String metoda, OfflinePlayer g, double ile) {
            Object wynik = wywolaj(metoda, new Class<?>[]{OfflinePlayer.class, double.class}, g, ile);
            try {
                return (boolean) wynik.getClass().getMethod("transactionSuccess").invoke(wynik);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Blad Vault: transactionSuccess", e);
            }
        }
    }

    public boolean dziala() {
        return vault() != null;
    }

    public boolean dodaj(UUID id, long ile) {
        Vault v = vault();
        return v != null && v.transakcja("depositPlayer", Bukkit.getOfflinePlayer(id), ile);
    }

    public boolean pobierz(UUID id, long ile) {
        Vault v = vault();
        if (v == null) return false;
        OfflinePlayer g = Bukkit.getOfflinePlayer(id);
        return v.saldo(g) >= ile && v.transakcja("withdrawPlayer", g, ile);
    }
}

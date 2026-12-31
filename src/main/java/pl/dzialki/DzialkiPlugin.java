package pl.dzialki;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class DzialkiPlugin extends JavaPlugin {
    private final List<Dzialka> dzialki = new ArrayList<>();
    private Konta konta;
    private File plik;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        konta = new Konta(this);
        plik = new File(getDataFolder(), "dzialki.yml");
        wczytaj();
        getServer().getPluginManager().registerEvents(new Ochrona(this), this);
    }

    private void wczytaj() {
        ConfigurationSection s = YamlConfiguration.loadConfiguration(plik).getConfigurationSection("dzialki");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(id);
            Dzialka d = new Dzialka(id, c.getString("swiat", "world"), c.getInt("x"), c.getInt("z"),
                    c.getInt("r"), UUID.fromString(c.getString("wlasciciel", "")));
            c.getStringList("dodani").forEach(u -> d.dodani.add(UUID.fromString(u)));
            d.gildia = c.getString("gildia", null);
            dzialki.add(d);
        }
    }

    private void zapisz() {
        YamlConfiguration y = new YamlConfiguration();
        for (Dzialka d : dzialki) {
            String s = "dzialki." + d.id + ".";
            y.set(s + "swiat", d.swiat);
            y.set(s + "x", d.x);
            y.set(s + "z", d.z);
            y.set(s + "r", d.r);
            y.set(s + "wlasciciel", d.wlasciciel.toString());
            y.set(s + "dodani", d.dodani.stream().map(UUID::toString).toList());
            y.set(s + "gildia", d.gildia);
        }
        try {
            File tmp = new File(plik.getPath() + ".tmp");
            y.save(tmp);
            Files.move(tmp.toPath(), plik.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Nie mozna zapisac dzialki.yml", e);
        }
    }

    Dzialka na(Location l) {
        String swiat = l.getWorld().getName();
        for (Dzialka d : dzialki) {
            if (d.zawiera(swiat, l.getBlockX(), l.getBlockZ())) return d;
        }
        return null;
    }

    // ---------- Gildie (przez refleksje, plugin jest opcjonalny) ----------

    private String zGildii(String metoda, Class<?> typ, Object arg) {
        Plugin g = Bukkit.getPluginManager().getPlugin("Gildie");
        if (g == null) return null;
        try {
            return (String) g.getClass().getMethod(metoda, typ).invoke(g, arg);
        } catch (ReflectiveOperationException e) {
            getLogger().warning("Za stara wersja pluginu Gildie (potrzebna 1.1.0)");
            return null;
        }
    }

    /** TAG przypisanej gildii; null, gdy brak, rozwiazana albo wlasciciel juz w niej nie jest. */
    String tag(Dzialka d) {
        if (d.gildia == null || !d.gildia.equals(zGildii("idGildii", UUID.class, d.wlasciciel))) return null;
        return zGildii("tagGildii", String.class, d.gildia);
    }

    boolean wolno(Player p, Location l) {
        Dzialka d = na(l);
        if (d == null || p.hasPermission("dzialki.admin")) return true;
        UUID id = p.getUniqueId();
        if (d.wlasciciel.equals(id) || d.dodani.contains(id)) return true;
        return tag(d) != null && d.gildia.equals(zGildii("idGildii", UUID.class, id));
    }

    static void napisz(CommandSender s, String t) {
        s.sendMessage(Component.text(t, NamedTextColor.GOLD));
    }

    String opis(Dzialka d) {
        OfflinePlayer w = Bukkit.getOfflinePlayer(d.wlasciciel);
        String tag = tag(d);
        return "Działka gracza " + w.getName() + (tag == null ? "" : " [" + tag + "]");
    }

    @Override
    public boolean onCommand(CommandSender nadawca, Command komenda, String label, String[] args) {
        if (!(nadawca instanceof Player p)) {
            napisz(nadawca, "Tylko dla graczy.");
            return true;
        }
        String co = args.length == 0 ? "pomoc" : args[0].toLowerCase();
        String arg = args.length > 1 ? args[1] : "";
        if (co.equals("stworz")) {
            stworz(p);
            return true;
        }
        if (co.equals("lista")) {
            dzialki.stream().filter(d -> d.wlasciciel.equals(p.getUniqueId()))
                    .forEach(d -> napisz(p, d.swiat + " x=" + d.x + " z=" + d.z));
            return true;
        }
        if (co.equals("pomoc")) {
            napisz(p, "/dzialka stworz | info | lista | granice | usun");
            napisz(p, "/dzialka dodaj|wyrzuc <gracz> | gildia przypisz|odpisz");
            return true;
        }
        Dzialka d = na(p.getLocation());
        if (d == null) {
            napisz(p, "Nie stoisz na działce.");
            return true;
        }
        if (co.equals("info")) {
            napisz(p, opis(d));
            napisz(p, "Dodani: " + String.join(", ", d.dodani.stream()
                    .map(u -> String.valueOf(Bukkit.getOfflinePlayer(u).getName())).toList()));
            return true;
        }
        if (co.equals("granice")) {
            granice(p, d);
            return true;
        }
        if (!d.wlasciciel.equals(p.getUniqueId()) && !p.hasPermission("dzialki.admin")) {
            napisz(p, "To nie jest twoja działka.");
            return true;
        }
        switch (co) {
            case "dodaj", "wyrzuc" -> {
                OfflinePlayer cel = Bukkit.getOfflinePlayerIfCached(arg);
                if (cel == null) napisz(p, "Nie znaleziono gracza.");
                else {
                    if (co.equals("dodaj")) d.dodani.add(cel.getUniqueId());
                    else d.dodani.remove(cel.getUniqueId());
                    zapisz();
                    napisz(p, (co.equals("dodaj") ? "Dodano " : "Usunięto ") + arg + ".");
                }
            }
            case "gildia" -> {
                if (arg.equalsIgnoreCase("odpisz")) {
                    d.gildia = null;
                    zapisz();
                    napisz(p, "Działka odpisana od gildii.");
                } else if (arg.equalsIgnoreCase("przypisz")) {
                    // zawsze gildia wlasciciela, nawet gdy komende wpisuje admin
                    String id = zGildii("idGildii", UUID.class, d.wlasciciel);
                    if (id == null) napisz(p, "Właściciel działki nie ma gildii.");
                    else {
                        d.gildia = id;
                        zapisz();
                        napisz(p, "Działka przypisana do gildii [" + tag(d) + "].");
                    }
                } else {
                    napisz(p, "/dzialka gildia przypisz|odpisz");
                }
            }
            case "usun" -> {
                if (!arg.equalsIgnoreCase("potwierdz")) napisz(p, "Wpisz /dzialka usun potwierdz (bez zwrotu kasy).");
                else {
                    dzialki.remove(d);
                    zapisz();
                    napisz(p, "Działka usunięta.");
                }
            }
            default -> napisz(p, "/dzialka pomoc");
        }
        return true;
    }

    private void stworz(Player p) {
        Location l = p.getLocation();
        String swiat = l.getWorld().getName();
        int r = Math.max(1, getConfig().getInt("promien", 15));
        if (!getConfig().getStringList("swiaty").contains(swiat)) {
            napisz(p, "W tym świecie nie można zakładać działek.");
            return;
        }
        if (dzialki.stream().filter(d -> d.wlasciciel.equals(p.getUniqueId())).count()
                >= getConfig().getInt("limit-na-gracza", 3)) {
            napisz(p, "Masz już maksymalną liczbę działek.");
            return;
        }
        if (dzialki.stream().anyMatch(d -> d.koliduje(swiat, l.getBlockX(), l.getBlockZ(), r))) {
            napisz(p, "Za blisko innej działki.");
            return;
        }
        long cena = getConfig().getLong("cena", 10000);
        if (cena > 0 && !konta.pobierz(p.getUniqueId(), cena)) {
            napisz(p, "Potrzebujesz " + cena + "$.");
            return;
        }
        Dzialka d = new Dzialka(UUID.randomUUID().toString(), swiat, l.getBlockX(), l.getBlockZ(), r, p.getUniqueId());
        dzialki.add(d);
        zapisz();
        napisz(p, "Założono działkę " + (2 * r + 1) + "x" + (2 * r + 1) + "!");
        granice(p, d);
    }

    /** Pokazuje granice czasteczkami (tylko temu graczowi). */
    private void granice(Player p, Dzialka d) {
        double y = p.getLocation().getY() + 1;
        for (int i = -d.r; i <= d.r + 1; i++) {
            double[][] punkty = {{d.x + i, d.z - d.r}, {d.x + i, d.z + d.r + 1},
                    {d.x - d.r, d.z + i}, {d.x + d.r + 1, d.z + i}};
            for (double[] pkt : punkty) p.spawnParticle(Particle.HAPPY_VILLAGER, pkt[0], y, pkt[1], 3);
        }
    }
}

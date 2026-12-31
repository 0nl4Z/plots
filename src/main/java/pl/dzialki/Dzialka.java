package pl.dzialki;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Kwadrat od (x-r, z-r) do (x+r, z+r) na calej wysokosci. */
public final class Dzialka {
    final String id;
    final String swiat;
    final int x, z, r;
    final UUID wlasciciel;
    final Set<UUID> dodani = new LinkedHashSet<>();
    String gildia; // staly id gildii albo null

    Dzialka(String id, String swiat, int x, int z, int r, UUID wlasciciel) {
        this.id = id;
        this.swiat = swiat;
        this.x = x;
        this.z = z;
        this.r = r;
        this.wlasciciel = wlasciciel;
    }

    boolean zawiera(String s, int bx, int bz) {
        return swiat.equals(s) && Math.abs(bx - x) <= r && Math.abs(bz - z) <= r;
    }

    boolean koliduje(String s, int ox, int oz, int or) {
        return swiat.equals(s) && Math.abs(ox - x) <= r + or && Math.abs(oz - z) <= r + or;
    }
}

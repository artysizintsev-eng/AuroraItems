
package ru.aurora.items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import ru.aurora.items.ApiCompat;
import ru.aurora.items.AuroraItems;
import ru.aurora.items.Extras;
import ru.aurora.items.WorkshopOptions;

final class ParticleRings {
    private final AuroraItems plugin;
    private final Sink sink;
    private final Map<UUID, Animation> active = new HashMap<UUID, Animation>();

    ParticleRings(AuroraItems plugin) {
        this(plugin, ParticleRings::draw);
    }

    ParticleRings(AuroraItems plugin, Sink sink) {
        this.plugin = plugin;
        this.sink = sink;
    }

    String limitReason(Player p, int count) {
        if (count == 0) {
            return null;
        }
        if (this.active.size() + count > 32) {
            return "\u0423\u0436\u0435 \u0437\u0430\u043f\u0443\u0449\u0435\u043d\u043e \u0441\u043b\u0438\u0448\u043a\u043e\u043c \u043c\u043d\u043e\u0433\u043e \u043a\u043e\u043b\u0435\u0446 (\u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c 32)";
        }
        if (this.active.values().stream().filter(a -> a.owner.equals(p.getUniqueId())).count() + (long)count > 4L) {
            return "\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 4 \u043e\u0434\u043d\u043e\u0432\u0440\u0435\u043c\u0435\u043d\u043d\u044b\u0445 \u043a\u043e\u043b\u0435\u0446 \u043d\u0430 \u0438\u0433\u0440\u043e\u043a\u0430";
        }
        return null;
    }

    boolean start(Player p, Spec spec) {
        if (!p.isOnline() || p.isDead() || this.limitReason(p, 1) != null) {
            return false;
        }
        Animation animation = new Animation(p, spec);
        animation.runTaskTimer((Plugin)this.plugin, 1L, 2L);
        this.active.put(animation.id, animation);
        return true;
    }

    int activeCount() {
        return this.active.size();
    }

    void cancelOwner(UUID owner) {
        for (Animation animation : new ArrayList<Animation>(this.active.values())) {
            if (!animation.owner.equals(owner)) continue;
            animation.stop();
        }
    }

    void close() {
        for (Animation animation : new ArrayList<Animation>(this.active.values())) {
            animation.stop();
        }
    }

    static Location point(Location center, double radius, int index, int points) {
        double angle = Math.PI * 2 * (double)index / (double)points;
        return center.clone().add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
    }

    private static void draw(Spec spec, Location center, double radius) {
        World world = center.getWorld();
        Particle.DustOptions data = spec.rgb == null ? null : new Particle.DustOptions(Color.fromRGB((int)spec.rgb), 1.0f);
        for (int i = 0; i < spec.points; ++i) {
            Location location = ParticleRings.point(center, radius, i, spec.points);
            if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) continue;
            world.spawnParticle(spec.particle, location, 1, 0.0, 0.0, 0.0, 0.0, (Object)data);
        }
    }

    @FunctionalInterface
    static interface Sink {
        public void draw(Spec var1, Location var2, double var3);
    }

    private final class Animation
    extends BukkitRunnable {
        final UUID id = UUID.randomUUID();
        final UUID owner;
        final Player player;
        final Location center;
        final Spec spec;
        int frame;

        Animation(Player player, Spec spec) {
            this.player = player;
            this.owner = player.getUniqueId();
            this.spec = spec;
            this.center = player.getLocation().clone().add(0.0, spec.height, 0.0);
        }

        void stop() {
            ParticleRings.this.active.remove(this.id);
            this.cancel();
        }

        public void run() {
            if (!this.player.isOnline() || this.player.isDead() || !this.player.getWorld().equals((Object)this.center.getWorld())) {
                this.stop();
                return;
            }
            try {
                ParticleRings.this.sink.draw(this.spec, this.center.clone(), this.spec.radiusAt(++this.frame));
            }
            catch (Exception ex) {
                ParticleRings.this.plugin.getLogger().warning("\u041a\u043e\u043b\u044c\u0446\u043e \u0447\u0430\u0441\u0442\u0438\u0446 \u043e\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u043e: " + ex.getMessage());
                this.stop();
                return;
            }
            if (this.frame >= this.spec.frames()) {
                this.stop();
            }
        }
    }

    record Spec(Particle particle, double radius, double seconds, int points, double height, Integer rgb) {
        static Spec parse(String value) {
            Particle particle;
            String[] v = value.trim().split("\\s+");
            if (v.length < 5 || v.length > 6) {
                throw WorkshopOptions.error("\u041a\u043e\u043b\u044c\u0446\u043e: FLAME 5 1 48 0.2; \u0434\u043b\u044f DUST \u0434\u043e\u0431\u0430\u0432\u044c\u0442\u0435 #55FFFF");
            }
            try {
                particle = ApiCompat.particle(v[0].toUpperCase(Locale.ROOT));
            }
            catch (Exception ex) {
                throw WorkshopOptions.error("\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0435 \u0447\u0430\u0441\u0442\u0438\u0446\u044b \u043a\u043e\u043b\u044c\u0446\u0430: " + v[0]);
            }
            double radius = Extras.decimal(v[1], 0.5, 64.0);
            double seconds = Extras.decimal(v[2], 0.1, 10.0);
            double height = Extras.decimal(v[4], -2.0, 5.0);
            int points = Extras.integer(v[3], 8, 96);
            Integer rgb = null;
            if (particle == Particle.DUST) {
                if (v.length != 6 || !v[5].matches("#[0-9a-fA-F]{6}")) {
                    throw WorkshopOptions.error("DUST \u0442\u0440\u0435\u0431\u0443\u0435\u0442 \u0446\u0432\u0435\u0442 #RRGGBB");
                }
                rgb = Integer.parseInt(v[5].substring(1), 16);
            } else if (particle.getDataType() != Void.class || v.length != 5) {
                throw WorkshopOptions.error("\u042d\u0442\u0438 \u0447\u0430\u0441\u0442\u0438\u0446\u044b \u0442\u0440\u0435\u0431\u0443\u044e\u0442 \u043d\u0435\u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u0435\u043c\u044b\u0445 \u0434\u0430\u043d\u043d\u044b\u0445; \u0432\u044b\u0431\u0435\u0440\u0438\u0442\u0435 FLAME, END_ROD \u0438\u043b\u0438 DUST");
            }
            Spec spec = new Spec(particle, radius, seconds, points, height, rgb);
            if (spec.frames() * points > 4096) {
                throw WorkshopOptions.error("\u041d\u0435 \u0431\u043e\u043b\u0435\u0435 4096 \u0447\u0430\u0441\u0442\u0438\u0446 \u043d\u0430 \u043a\u043e\u043b\u044c\u0446\u043e: \u0443\u043c\u0435\u043d\u044c\u0448\u0438\u0442\u0435 \u0432\u0440\u0435\u043c\u044f \u0438\u043b\u0438 \u0447\u0438\u0441\u043b\u043e \u0442\u043e\u0447\u0435\u043a");
            }
            return spec;
        }

        int frames() {
            return Math.max(1, (int)Math.ceil(this.seconds * 10.0));
        }

        double radiusAt(int frame) {
            return this.radius * (double)Math.min(this.frames(), Math.max(0, frame)) / (double)this.frames();
        }
    }
}


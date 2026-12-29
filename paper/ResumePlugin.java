package net.rynix.relay;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Container;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * Canlı güncellemede oyuncuyu kaldığı duruma getirir. RestartRelay, bir sunucu güncellenirken oyuncuyu proxy'ye
 * çekmeden hemen önce bu sunucuya imzalı bir {@code hold} mesajı yollar. Buradan sonrası:
 * <ol>
 * <li>{@code hold}: oyuncu "devam edecek" diye işaretlenir, o an açık olan sandık / menü not edilir.</li>
 * <li>Çıkış: çıkış mesajı gizlenir, konum ve not edilenler diske yazılır (sunucu birazdan kapanacak).</li>
 * <li>Giriş (sunucu yeniden açılınca): giriş mesajı gizlenir, sandık / menü yeniden açılır, istenirse konum
 * geri konur.</li>
 * </ol>
 * Konum, bakış, envanter, can, uçuş gibi şeyleri oyun kendi oyuncu verisinde saklar; burada tekrar edilmez.
 */
public final class ResumePlugin extends JavaPlugin implements Listener, PluginMessageListener {

    private static final String CHANNEL = "restartrelay:hold";

    /** Oyuncunun o an açık tuttuğu şey: komutla açılmış menü, bir blok (sandık vb.) ya da ender sandığı. */
    private record Open(String command, Location block, boolean ender) {
    }

    /** Dönüşte uygulanacak kayıt. */
    private record Snapshot(long time, String world, double x, double y, double z, float yaw, float pitch, String command,
            String blockWorld, int bx, int by, int bz, boolean hasBlock, boolean ender) {
    }

    private final Map<UUID, Long> marked = new ConcurrentHashMap<>();
    private final Map<UUID, Open> held = new ConcurrentHashMap<>();
    private final Map<UUID, Open> open = new ConcurrentHashMap<>();
    /** Son yazılan parametresiz komut ve zamanı: hemen ardından bir menü açılırsa o menünün kökü sayılır. */
    private final Map<UUID, Object[]> lastCommand = new ConcurrentHashMap<>();
    private final Map<UUID, Snapshot> snapshots = new ConcurrentHashMap<>();
    private byte[] secret;
    private long ttlMs;
    private boolean hideMessages;
    private boolean reopenMenus;
    private boolean forceLocation;
    private Set<String> allowed = Set.of();
    private boolean warnedSecret;
    private org.bukkit.plugin.Plugin authMe;
    private java.lang.reflect.Method authenticated;
    private Object authApi;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        authMe = Bukkit.getPluginManager().getPlugin("AuthMe");
        if (authMe != null) {
            try {
                Class<?> api = Class.forName("fr.xephi.authme.api.v3.AuthMeApi", true, authMe.getClass().getClassLoader());
                authApi = api.getMethod("getInstance").invoke(null);
                authenticated = api.getMethod("isAuthenticated", Player.class);
                getLogger().info("AuthMe detected. Waiting for authentication before restoring views.");
            } catch (ReflectiveOperationException | LinkageError ex) {
                getLogger().log(Level.WARNING, "AuthMe API unavailable, view and location recovery disabled", ex);
            }
        }
        ttlMs = Math.max(1, getConfig().getInt("expiry-minutes", 30)) * 60_000L;
        hideMessages = getConfig().getBoolean("hide-messages", true);
        reopenMenus = getConfig().getBoolean("restore-views", true);
        forceLocation = getConfig().getBoolean("force-location", false);
        Set<String> b = new HashSet<>();
        for (String s : getConfig().getStringList("allowed-menus")) {
            b.add(s.toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
        }
        allowed = b;
        secret = readSecret();
        if (secret == null) {
            getLogger().warning("Missing forwarding secret. Session recovery disabled.");
        }
        load();
        Bukkit.getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        Bukkit.getPluginManager().registerEvents(this, this);
        if (!snapshots.isEmpty()) {
            getLogger().info(snapshots.size() + " sessions loaded.");
        }
    }

    private byte[] readSecret() {
        String own = getConfig().getString("secret", "");
        if (own != null && !own.isBlank()) {
            return own.getBytes(StandardCharsets.UTF_8);
        }
        try {
            File f = new File("config/paper-global.yml");
            if (f.isFile()) {
                String s = YamlConfiguration.loadConfiguration(f).getString("proxies.velocity.secret", "");
                if (s != null && !s.isBlank()) {
                    return s.getBytes(StandardCharsets.UTF_8);
                }
            }
        } catch (RuntimeException e) {
            getLogger().log(Level.WARNING, "Cannot read paper-global.yml", e);
        }
        return null;
    }

    // ------------------------------------------------------------------ proxy'den "beklet"

    @Override
    public void onPluginMessageReceived(String channel, Player p, byte[] data) {
        if (!CHANNEL.equals(channel) || data.length > 2048) {
            return;
        }
        JsonObject o;
        try {
            JsonElement el = JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
            if (!el.isJsonObject()) {
                return;
            }
            o = el.getAsJsonObject();
        } catch (RuntimeException e) {
            return;
        }
        if (!o.has("t") || !o.get("t").isJsonPrimitive() || !"hold".equals(o.get("t").getAsString())) {
            return;
        }
        // Aynı kanaldan client da yazabilir; yalnızca proxy'nin imzaladığı mesaj kabul edilir.
        if (!verify(p.getUniqueId(), o)) {
            return;
        }
        marked.put(p.getUniqueId(), System.currentTimeMillis() + 15_000);
        Open now = open.get(p.getUniqueId());
        if (now != null) {
            held.put(p.getUniqueId(), now);
        } else {
            held.remove(p.getUniqueId());
        }
        // Oyuncu kendi envanterindeyken bağlantı koparsa oyun, imleçteki ve 2x2 üretim alanındaki eşyayı yere atar.
        // Ekranı bağlantı kopmadan kapatmak onu envantere geri koyar.
        p.closeInventory();
        p.sendPluginMessage(this, CHANNEL, data);
    }

    private boolean verify(UUID id, JsonObject o) {
        if (secret == null) {
            if (!warnedSecret) {
                warnedSecret = true;
                getLogger().warning("Cannot verify request without secret.");
            }
            return false;
        }
        try {
            long exp = o.get("exp").getAsLong();
            long now = System.currentTimeMillis();
            if (exp < now || exp > now + 60_000L) {
                return false;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] want = mac.doFinal(("restartrelay:v1|" + id + "|" + exp).getBytes(StandardCharsets.UTF_8));
            byte[] got = HexFormat.of().parseHex(o.get("sig").getAsString());
            return MessageDigest.isEqual(want, got);
        } catch (java.security.GeneralSecurityException | RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ açık menüyü izle

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage().trim();
        lastCommand.remove(e.getPlayer().getUniqueId());
        if (!msg.matches("/[a-zA-Z0-9_-]+") || !allowed.contains(msg.substring(1).toLowerCase(Locale.ROOT)) || msg.length() < 2 || msg.indexOf(' ') >= 0) {
            return; // parametreli komut yeniden çalıştırılmaz (bir işlem yapıyor olabilir)
        }
        lastCommand.put(e.getPlayer().getUniqueId(), new Object[] { msg.substring(1), System.currentTimeMillis() });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) {
            return;
        }
        UUID id = p.getUniqueId();
        if (e.getInventory().getType() == InventoryType.ENDER_CHEST && e.getInventory().equals(p.getEnderChest())) {
            open.put(id, new Open(null, null, true));
            return;
        }
        Location at = e.getInventory().getLocation();
        if (getConfig().getBoolean("restore-containers", false) && at != null && Bukkit.isOwnedByCurrentRegion(at) && e.getInventory().getHolder() != null && !(e.getInventory().getHolder() instanceof Player)) {
            open.put(id, new Open(at.getBlock().getType().name(), at, false));
            return;
        }
        Object[] last = lastCommand.remove(id);
        if (last != null && System.currentTimeMillis() - (long) last[1] < 400) {
            open.put(id, new Open((String) last[0], null, false));
            return;
        }
        // Menü içinde gezinme: yeni sayfa açılır; kök komut aynı kalır (onClose OPEN_NEW'da silmez).
        Open before = open.get(id);
        if (before == null || before.block() != null || before.command() == null) {
            open.remove(id);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (e.getReason() == InventoryCloseEvent.Reason.OPEN_NEW) {
            return;
        }
        open.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ çıkış / giriş

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        open.remove(id);
        lastCommand.remove(id);
        Long until = marked.remove(id);
        Open o = held.remove(id);
        if (until == null || until < System.currentTimeMillis()) {
            return;
        }
        if (hideMessages) {
            e.quitMessage(null);
        }
        Location l = p.getLocation();
        Location b = o != null ? o.block() : null;
        snapshots.put(id, new Snapshot(System.currentTimeMillis(), l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch(),
                o != null ? o.command() : null, b != null && b.getWorld() != null ? b.getWorld().getName() : null,
                b != null ? b.getBlockX() : 0, b != null ? b.getBlockY() : 0, b != null ? b.getBlockZ() : 0, b != null && b.getWorld() != null,
                o != null && o.ender()));
        save(id);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Snapshot s = snapshots.remove(p.getUniqueId());
        if (s == null) {
            return;
        }
        save(p.getUniqueId());
        if (System.currentTimeMillis() - s.time() > ttlMs) {
            return;
        }
        if (hideMessages) {
            e.joinMessage(null);
        }
        // Diğer eklentilerin giriş işleri ve client'ın dünyayı yüklemesi bitsin diye biraz sonra.
        p.getScheduler().runDelayed(this, t -> restore(p, s, 0), null, 8L);
    }

    private boolean authenticated(Player p) {
        if (authMe == null) return true;
        if (!authMe.isEnabled() || authenticated == null || authApi == null) return false;
        try {
            return Boolean.TRUE.equals(authenticated.invoke(authApi, p));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }

    private void restore(Player p, Snapshot s, int attempts) {
        if (!p.isOnline() || p.isDead() || System.currentTimeMillis() - s.time() > ttlMs) return;
        if (!authenticated(p)) {
            if (attempts < 120 && authApi != null && authMe.isEnabled())
                p.getScheduler().runDelayed(this, t -> restore(p, s, attempts + 1), null, 20L);
            return;
        }
        if (forceLocation) {
            World w = Bukkit.getWorld(s.world());
            Location now = p.getLocation();
            if (w != null && (!w.equals(now.getWorld()) || now.distanceSquared(new Location(w, s.x(), s.y(), s.z())) > 4)) {
                p.teleportAsync(new Location(w, s.x(), s.y(), s.z(), s.yaw(), s.pitch())).thenAccept(ok -> {
                    if (ok) p.getScheduler().runDelayed(this, t -> reopen(p, s), null, 2L);
                });
                return;
            }
        }
        reopen(p, s);
    }

    private void reopen(Player p, Snapshot s) {
        if (!reopenMenus || !p.isOnline() || p.isDead() || !authenticated(p) || p.getOpenInventory().getType() != InventoryType.CRAFTING) {
            return;
        }
        try {
            if (s.ender()) {
                p.openInventory(p.getEnderChest());
            } else if (s.hasBlock()) {
                World w = Bukkit.getWorld(s.blockWorld());
                // Oyuncu hâlâ o bloğun yanındaysa (aynı bölgede) açılır.
                if (w != null && w.equals(p.getWorld()) && p.getLocation().distanceSquared(new Location(w, s.bx() + 0.5, s.by() + 0.5, s.bz() + 0.5)) < 25 && Bukkit.isOwnedByCurrentRegion(new Location(w, s.bx(), s.by(), s.bz())) && w.isChunkLoaded(s.bx() >> 4, s.bz() >> 4) && w.getBlockAt(s.bx(), s.by(), s.bz()).getType().name().equals(s.command()) && getConfig().getBoolean("restore-containers", false)
                        && w.getBlockAt(s.bx(), s.by(), s.bz()).getState() instanceof Container c) {
                    if (!c.isLocked()) p.openInventory(c.getInventory());
                }
            } else if (s.command() != null && s.command().matches("[a-zA-Z0-9_-]+") && allowed.contains(s.command().toLowerCase(Locale.ROOT))) {
                p.performCommand(s.command());
            }
        } catch (RuntimeException ex) {
            getLogger().log(Level.WARNING, p.getName() + " could not restore view", ex);
        }
    }

    // ------------------------------------------------------------------ kayıt dosyası

    private Path directory() {
        return getDataFolder().toPath().resolve("sessions");
    }

    private void save(UUID id) {
        try {
            Path file = directory().resolve(id + ".json");
            Snapshot s = snapshots.get(id);
            if (s == null) {
                Files.deleteIfExists(file);
                return;
            }
                JsonObject o = new JsonObject();
                o.addProperty("time", s.time());
                o.addProperty("world", s.world());
                o.addProperty("x", s.x());
                o.addProperty("y", s.y());
                o.addProperty("z", s.z());
                o.addProperty("yaw", s.yaw());
                o.addProperty("pitch", s.pitch());
                if (s.command() != null) {
                    o.addProperty("command", s.command());
                }
                if (s.hasBlock()) {
                    o.addProperty("blockWorld", s.blockWorld());
                    o.addProperty("bx", s.bx());
                    o.addProperty("by", s.by());
                    o.addProperty("bz", s.bz());
                }
                if (s.ender()) {
                    o.addProperty("ender", true);
                }
            Files.createDirectories(directory());
            Path tmp = file.resolveSibling(id + ".tmp");
            Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
            try { Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) {
            getLogger().log(Level.WARNING, "Session write failed", e);
        }
    }

    private void load() {
        if (!Files.isDirectory(directory())) return;
        try (var files = Files.newDirectoryStream(directory(), "*.json")) {
            long now = System.currentTimeMillis();
            for (Path file : files) {
              try {
                UUID key = UUID.fromString(file.getFileName().toString().replace(".json", ""));
                JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                long time = o.get("time").getAsLong();
                if (now - time > ttlMs || time > now) {
                    Files.deleteIfExists(file);
                    continue;
                }
                boolean hasBlock = o.has("blockWorld");
                snapshots.put(key, new Snapshot(time, o.get("world").getAsString(), o.get("x").getAsDouble(),
                        o.get("y").getAsDouble(), o.get("z").getAsDouble(), o.get("yaw").getAsFloat(), o.get("pitch").getAsFloat(),
                        o.has("command") ? o.get("command").getAsString() : null, hasBlock ? o.get("blockWorld").getAsString() : null,
                        hasBlock ? o.get("bx").getAsInt() : 0, hasBlock ? o.get("by").getAsInt() : 0, hasBlock ? o.get("bz").getAsInt() : 0,
                        hasBlock, o.has("ender") && o.get("ender").getAsBoolean()));
              } catch (IOException | RuntimeException ex) {
                getLogger().log(Level.WARNING, "Skipping invalid session " + file.getFileName(), ex);
              }
            }
        } catch (IOException | RuntimeException e) {
            getLogger().log(Level.WARNING, "Session read failed", e);
        }
    }
}
